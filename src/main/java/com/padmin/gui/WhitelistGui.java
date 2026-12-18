package com.padmin.gui;

import com.padmin.PlayerAdminPlugin;
import com.padmin.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.ArrayList;
import java.util.List;

/** 白名单管理 */
public class WhitelistGui extends Menu {

    private static final int PER_PAGE = 45;

    private final List<OfflinePlayer> entries;
    private final int page;

    public WhitelistGui(PlayerAdminPlugin plugin, Player viewer, Menu parent, int page) {
        super(plugin, viewer, parent, 54, "&8白名单管理");
        this.page = Math.max(0, page);
        this.entries = new ArrayList<>(Bukkit.getWhitelistedPlayers());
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
            OfflinePlayer player = entries.get(idx);
            String name = player.getName() == null ? player.getUniqueId().toString().substring(0, 8) : player.getName();
            boolean online = player.isOnline();
            set(i, Items.head(player, (online ? "&a" : "&f") + name, List.of(
                    online ? "&a● 在线" : "&7○ 离线",
                    "&e点击移出白名单")));
        }
        if (entries.isEmpty()) {
            set(22, Items.make(Material.WHITE_WOOL, "&7白名单为空", List.of("&7点击下方按钮添加玩家")));
        }
        set(45, page > 0 ? navPrev() : Items.make(Material.GRAY_STAINED_GLASS_PANE, "&r", List.of()));
        set(47, Items.make(Material.LIME_WOOL, "&a添加玩家", List.of("&7在聊天栏输入玩家名")));
        set(49, Items.make(Material.WHITE_WOOL, "&f共 " + entries.size() + " 人",
                List.of("&7第 " + (page + 1) + " 页")));
        set(53, (start + PER_PAGE) < entries.size() ? navNext()
                : Items.make(Material.GRAY_STAINED_GLASS_PANE, "&r", List.of()));
        set(48, backButton());
    }

    @Override
    public void onClick(InventoryClickEvent event) {
        int slot = event.getRawSlot();
        if (!viewer.hasPermission("padmin.manage")) {
            noPermission("padmin.manage");
            return;
        }
        if (slot >= 0 && slot < PER_PAGE) {
            int idx = page * PER_PAGE + slot;
            if (idx >= entries.size()) {
                return;
            }
            OfflinePlayer player = entries.get(idx);
            player.setWhitelisted(false);
            String name = player.getName() == null ? player.getUniqueId().toString() : player.getName();
            plugin.getStore().log(player.getUniqueId(), name, "白名单", "移出白名单");
            viewer.sendMessage(Text.c(plugin.getSettings().prefix + "&a已移出白名单: &f" + name));
            new WhitelistGui(plugin, viewer, parent, page).open();
            return;
        }
        if (slot == 47) {
            plugin.getChatInput().request(viewer, "&e请输入要加入白名单的玩家名", input -> {
                Player online = Bukkit.getPlayerExact(input);
                OfflinePlayer target = online != null ? online : Bukkit.getOfflinePlayer(input);
                target.setWhitelisted(true);
                String name = target.getName() == null ? input : target.getName();
                plugin.getStore().log(target.getUniqueId(), name, "白名单", "加入白名单");
                viewer.sendMessage(Text.c(plugin.getSettings().prefix + "&a已加入白名单: &f" + name));
                new WhitelistGui(plugin, viewer, parent, 0).open();
            });
        } else if (slot == 45 && page > 0) {
            new WhitelistGui(plugin, viewer, parent, page - 1).open();
        } else if (slot == 53 && (page + 1) * PER_PAGE < entries.size()) {
            new WhitelistGui(plugin, viewer, parent, page + 1).open();
        } else if (slot == 48) {
            back();
        }
    }
}
