package com.padmin.gui;

import com.padmin.PlayerAdminPlugin;
import com.padmin.data.PlayerProfileData;
import com.padmin.manager.PunishManager;
import com.padmin.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** 玩家列表（在线 / 全部） */
public class PlayerListGui extends Menu {

    private static final int PER_PAGE = 45;

    private final boolean onlineOnly;
    private final List<PlayerProfileData> entries;
    private final int page;
    private final Set<UUID> bannedIds;
    private final Set<String> bannedNames;

    public PlayerListGui(PlayerAdminPlugin plugin, Player viewer, Menu parent, boolean onlineOnly, int page) {
        super(plugin, viewer, parent, 54, onlineOnly ? "&8在线玩家" : "&8全部玩家");
        this.onlineOnly = onlineOnly;
        this.page = Math.max(0, page);
        this.entries = build(onlineOnly);
        this.bannedIds = new HashSet<>();
        this.bannedNames = new HashSet<>();
        for (PunishManager.BanInfo info : plugin.getPunish().entries()) {
            if (info.uuid != null) {
                bannedIds.add(info.uuid);
            }
            if (info.name != null && !info.name.isEmpty()) {
                bannedNames.add(info.name.toLowerCase());
            }
        }
    }

    private List<PlayerProfileData> build(boolean onlyOnline) {
        List<PlayerProfileData> list = new ArrayList<>();
        if (onlyOnline) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                list.add(plugin.getStore().getOrCreate(p.getUniqueId(), p.getName()));
            }
            list.sort(Comparator.comparing(PlayerProfileData::displayName, String.CASE_INSENSITIVE_ORDER));
            return list;
        }
        list.addAll(plugin.getStore().sortedByRecent());
        for (Player p : Bukkit.getOnlinePlayers()) {
            boolean exists = false;
            for (PlayerProfileData d : list) {
                if (d.uuid.equals(p.getUniqueId())) {
                    exists = true;
                    break;
                }
            }
            if (!exists) {
                list.add(0, plugin.getStore().getOrCreate(p.getUniqueId(), p.getName()));
            }
        }
        return list;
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
            PlayerProfileData data = entries.get(idx);
            Player online = Bukkit.getPlayer(data.uuid);
            boolean isOnline = online != null;
            boolean banned = bannedIds.contains(data.uuid)
                    || (data.name != null && bannedNames.contains(data.name.toLowerCase()));

            List<String> lore = new ArrayList<>();
            lore.add(isOnline ? "&a● 在线" : "&7○ 离线");
            lore.add("&7累计在线: &f" + Text.duration(plugin.getTracker().livePlaytime(data.uuid)));
            lore.add("&7最后在线: &f" + (isOnline ? "现在"
                    : Text.ago(data.lastQuit > 0 ? data.lastQuit : data.lastJoin)));
            if (banned) {
                lore.add("&c✖ 已封禁");
            }
            if (data.joins > 0) {
                lore.add("&7进服次数: &f" + data.joins);
            }
            lore.add("");
            lore.add("&e▶ 点击查看详情");

            set(i, Items.head(Bukkit.getOfflinePlayer(data.uuid),
                    com.padmin.util.Text.color(isOnline ? "&a" : "&7") + data.displayName(), lore));
        }

        set(45, page > 0 ? navPrev() : Items.make(Material.GRAY_STAINED_GLASS_PANE, "&r", List.of()));
        set(49, Items.make(Material.PAPER, "&e第 " + (page + 1) + " 页",
                List.of("&7" + (onlineOnly ? "在线" : "全部") + "玩家: &f" + entries.size() + " &7人")));
        set(53, (start + PER_PAGE) < entries.size() ? navNext()
                : Items.make(Material.GRAY_STAINED_GLASS_PANE, "&r", List.of()));
        set(48, backButton());
    }

    @Override
    public void onClick(InventoryClickEvent event) {
        int slot = event.getRawSlot();
        if (slot >= 0 && slot < PER_PAGE) {
            int idx = page * PER_PAGE + slot;
            if (idx < entries.size()) {
                PlayerProfileData data = entries.get(idx);
                new PlayerDetailGui(plugin, viewer, this, data.uuid, data.displayName()).open();
            }
            return;
        }
        if (slot == 45 && page > 0) {
            new PlayerListGui(plugin, viewer, parent, onlineOnly, page - 1).open();
        } else if (slot == 53 && (page + 1) * PER_PAGE < entries.size()) {
            new PlayerListGui(plugin, viewer, parent, onlineOnly, page + 1).open();
        } else if (slot == 48) {
            back();
        }
    }
}
