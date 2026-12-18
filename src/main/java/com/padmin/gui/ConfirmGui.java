package com.padmin.gui;

import com.padmin.PlayerAdminPlugin;
import com.padmin.util.Sched;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;

/** 二次确认界面（危险操作） */
public class ConfirmGui extends Menu {

    private final List<String> warnings;
    private final Runnable onConfirm;

    public ConfirmGui(PlayerAdminPlugin plugin, Player viewer, Menu parent, String title,
                      List<String> warnings, Runnable onConfirm) {
        super(plugin, viewer, parent, 27, title);
        this.warnings = warnings;
        this.onConfirm = onConfirm;
    }

    @Override
    protected void render() {
        fillBorder();
        set(4, Items.make(Material.BARRIER, "&c&l危险操作", warnings));
        set(11, Items.make(Material.LIME_WOOL, "&a&l确认执行", List.of("&7点击后立即生效", "&c不可撤销")));
        set(15, Items.make(Material.RED_WOOL, "&c&l取消", List.of("&7返回上一级")));
    }

    @Override
    public void onClick(InventoryClickEvent event) {
        int slot = event.getRawSlot();
        if (slot == 11) {
            viewer.closeInventory();
            Sched.player(viewer, onConfirm);
        } else if (slot == 15) {
            back();
        }
    }
}
