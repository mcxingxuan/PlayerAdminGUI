package com.padmin.gui;

import com.padmin.PlayerAdminPlugin;
import com.padmin.util.Text;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.Date;
import java.util.List;

/** 选择封禁原因并执行封禁 */
public class BanReasonGui extends Menu {

    private final OfflinePlayer target;
    private final int days;

    public BanReasonGui(PlayerAdminPlugin plugin, Player viewer, Menu parent, OfflinePlayer target, int days) {
        super(plugin, viewer, parent, 27, "&8封禁原因");
        this.target = target;
        this.days = days;
    }

    private String targetName() {
        String name = target.getName();
        if (name == null || name.isEmpty()) {
            name = plugin.getStore().nameOf(target.getUniqueId());
        }
        return name == null || name.isEmpty() ? target.getUniqueId().toString().substring(0, 8) : name;
    }

    private String durationText() {
        return days <= 0 ? "&c永久" : "&e" + days + " 天";
    }

    @Override
    protected void render() {
        fillBorder();
        set(4, Items.head(target, "&c封禁 " + targetName(), List.of(
                "&7时长: " + durationText(),
                "&7选择封禁原因")));

        set(10, Items.make(Material.DIAMOND_SWORD, "&c使用外挂/作弊", List.of("&7原因写为: 使用外挂/作弊")));
        set(11, Items.make(Material.TNT, "&c恶意破坏", List.of("&7原因写为: 恶意破坏服务器")));
        set(12, Items.make(Material.BOOK, "&c辱骂他人", List.of("&7原因写为: 辱骂他人")));
        set(13, Items.make(Material.CHEST, "&c刷物品/复制", List.of("&7原因写为: 刷物品/复制BUG")));
        set(14, Items.make(Material.PAPER, "&c广告/拉人", List.of("&7原因写为: 广告/拉人")));
        set(15, Items.make(Material.NAME_TAG, "&e自定义原因", List.of("&7在聊天栏输入原因")));
        set(22, backButton());
    }

    @Override
    public void onClick(InventoryClickEvent event) {
        int slot = event.getRawSlot();
        String reason;
        switch (slot) {
            case 10 -> reason = "使用外挂/作弊";
            case 11 -> reason = "恶意破坏服务器";
            case 12 -> reason = "辱骂他人";
            case 13 -> reason = "刷物品/复制BUG";
            case 14 -> reason = "广告/拉人";
            case 15 -> {
                plugin.getChatInput().request(viewer, "&e请输入封禁原因", input -> execute(input));
                return;
            }
            case 22 -> {
                back();
                return;
            }
            default -> {
                return;
            }
        }
        execute(reason);
    }

    private void execute(String reason) {
        Date expires = days <= 0 ? null : new Date(System.currentTimeMillis() + days * 86_400_000L);
        boolean ok = plugin.getPunish().ban(target, targetName(), reason, expires, true);
        if (ok) {
            plugin.getStore().log(target.getUniqueId(), targetName(), "封禁",
                    reason + (days <= 0 ? " (永久)" : " (" + days + "天)"));
            viewer.sendMessage(Text.c(plugin.getSettings().prefix + "&a已封禁 &f" + targetName()
                    + " &7(" + reason + " / " + (days <= 0 ? "永久" : days + "天") + ")"));
        } else {
            viewer.sendMessage(Text.c(plugin.getSettings().prefix + "&c封禁失败，请查看控制台日志"));
        }
        viewer.closeInventory();
    }
}
