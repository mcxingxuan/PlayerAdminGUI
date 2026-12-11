package com.padmin.gui;

import com.padmin.PlayerAdminPlugin;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;

/** 选择封禁时长 */
public class BanGui extends Menu {

    private final OfflinePlayer target;

    public BanGui(PlayerAdminPlugin plugin, Player viewer, Menu parent, OfflinePlayer target) {
        super(plugin, viewer, parent, 27, "&8封禁玩家");
        this.target = target;
    }

    private String targetName() {
        String name = target.getName();
        return name == null || name.isEmpty() ? target.getUniqueId().toString().substring(0, 8) : name;
    }

    @Override
    protected void render() {
        fillBorder();
        set(4, Items.head(target, "&c封禁 " + targetName(), List.of(
                "&7选择封禁时长",
                "&7封禁后会立即踢出该玩家")));

        set(10, Items.make(Material.CLOCK, "&4&l永久封禁", List.of("&7永不解封")));
        set(11, Items.make(Material.CLOCK, "&c封禁 1 天", List.of("&7到期后自动解封")));
        set(12, Items.make(Material.CLOCK, "&c封禁 3 天", List.of("&7到期后自动解封")));
        set(13, Items.make(Material.CLOCK, "&c封禁 7 天", List.of("&7到期后自动解封")));
        set(14, Items.make(Material.CLOCK, "&c封禁 30 天", List.of("&7到期后自动解封")));
        set(15, Items.make(Material.PAPER, "&e自定义天数", List.of("&7在聊天栏输入天数")));
        set(22, backButton());
    }

    @Override
    public void onClick(InventoryClickEvent event) {
        int slot = event.getRawSlot();
        int days;
        switch (slot) {
            case 10 -> days = 0;
            case 11 -> days = 1;
            case 12 -> days = 3;
            case 13 -> days = 7;
            case 14 -> days = 30;
            case 15 -> {
                plugin.getChatInput().request(viewer, "&e请输入封禁天数（0 = 永久）", input -> {
                    int value;
                    try {
                        value = Integer.parseInt(input.trim());
                    } catch (NumberFormatException e) {
                        viewer.sendMessage(com.padmin.util.Text.c(plugin.getSettings().prefix + "&c请输入数字，例如 7"));
                        return;
                    }
                    if (value < 0) {
                        viewer.sendMessage(com.padmin.util.Text.c(plugin.getSettings().prefix + "&c天数不能为负数"));
                        return;
                    }
                    new BanReasonGui(plugin, viewer, BanGui.this, target, value).open();
                });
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
        new BanReasonGui(plugin, viewer, this, target, days).open();
    }
}
