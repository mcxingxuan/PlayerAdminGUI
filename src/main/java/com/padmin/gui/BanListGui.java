package com.padmin.gui;

import com.padmin.PlayerAdminPlugin;
import com.padmin.manager.PunishManager;
import com.padmin.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** 封禁列表 */
public class BanListGui extends Menu {

    private static final int PER_PAGE = 45;

    private final List<PunishManager.BanInfo> entries;
    private final int page;

    public BanListGui(PlayerAdminPlugin plugin, Player viewer, Menu parent, int page) {
        super(plugin, viewer, parent, 54, "&8封禁管理");
        this.page = Math.max(0, page);
        this.entries = plugin.getPunish().entries();
    }

    @Override
    protected void render() {
        fillBorder();
        int start = page * PER_PAGE;
        for (int i = 0; i < PER_PAGE; i++) {
            int idx = start + i;
            if (idx >= entries.size()) {
                break;
            }
            PunishManager.BanInfo info = entries.get(idx);
            List<String> lore = new ArrayList<>();
            lore.add("&7原因: &f" + (info.reason == null || info.reason.isEmpty() ? "无" : info.reason));
            lore.add("&7到期: " + info.expireText());
            lore.add("&7封禁时间: &f" + Text.date(info.created == null ? 0 : info.created.getTime()));
            lore.add("");
            lore.add("&e左键查看详情 &7/ &cShift+左键解禁");

            if (info.uuid != null) {
                set(i, Items.head(Bukkit.getOfflinePlayer(info.uuid), com.padmin.util.Text.color("&c") + info.displayName(), lore));
            } else {
                set(i, Items.make(Material.PLAYER_HEAD, com.padmin.util.Text.color("&c") + info.displayName(), lore));
            }
        }
        if (entries.isEmpty()) {
            set(22, Items.make(Material.LIME_WOOL, "&a当前没有被封禁的玩家", List.of("&7服务器很干净")));
        }
        set(45, page > 0 ? navPrev() : Items.make(Material.GRAY_STAINED_GLASS_PANE, "&r", List.of()));
        set(49, Items.make(Material.IRON_BARS, "&c共 " + entries.size() + " 人被封禁",
                List.of("&7第 " + (page + 1) + " 页")));
        set(53, (start + PER_PAGE) < entries.size() ? navNext()
                : Items.make(Material.GRAY_STAINED_GLASS_PANE, "&r", List.of()));
        set(48, backButton());
    }

    @Override
    public void onClick(InventoryClickEvent event) {
        int slot = event.getRawSlot();
        if (slot >= 0 && slot < PER_PAGE) {
            int idx = page * PER_PAGE + slot;
            if (idx >= entries.size()) {
                return;
            }
            PunishManager.BanInfo info = entries.get(idx);
            if (!viewer.hasPermission("padmin.manage")) {
                noPermission("padmin.manage");
                return;
            }
            OfflinePlayer target = resolve(info);
            if (event.isShiftClick()) {
                boolean ok = plugin.getPunish().unban(target, info.name);
                plugin.getStore().log(target.getUniqueId(), info.displayName(), "解禁", "管理员解除封禁");
                viewer.sendMessage(Text.c(plugin.getSettings().prefix
                        + (ok ? "&a已解除 &f" + info.displayName() + " &a的封禁" : "&c解禁失败")));
                new BanListGui(plugin, viewer, parent, page).open();
            } else {
                new PlayerDetailGui(plugin, viewer, this, target.getUniqueId(), info.displayName()).open();
            }
            return;
        }
        if (slot == 45 && page > 0) {
            new BanListGui(plugin, viewer, parent, page - 1).open();
        } else if (slot == 53 && (page + 1) * PER_PAGE < entries.size()) {
            new BanListGui(plugin, viewer, parent, page + 1).open();
        } else if (slot == 48) {
            back();
        }
    }

    @SuppressWarnings("deprecation")
    private OfflinePlayer resolve(PunishManager.BanInfo info) {
        if (info.uuid != null) {
            return Bukkit.getOfflinePlayer(info.uuid);
        }
        UUID uuid = Bukkit.getOfflinePlayer(info.name).getUniqueId();
        return Bukkit.getOfflinePlayer(uuid);
    }
}
