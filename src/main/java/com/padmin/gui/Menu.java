package com.padmin.gui;

import com.padmin.PlayerAdminPlugin;
import com.padmin.util.Sched;
import com.padmin.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** 所有 GUI 的基类 */
public abstract class Menu implements InventoryHolder {

    protected final PlayerAdminPlugin plugin;
    protected final Player viewer;
    protected final Menu parent;
    private final int size;
    private final String title;
    private final boolean translateTitle;
    protected Inventory inventory;

    protected Menu(PlayerAdminPlugin plugin, Player viewer, Menu parent, int size, String title) {
        this(plugin, viewer, parent, size, title, true);
    }

    protected Menu(PlayerAdminPlugin plugin, Player viewer, Menu parent, int size, String title, boolean translateTitle) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.parent = parent;
        this.size = size;
        this.title = title;
        this.translateTitle = translateTitle;
    }

    public void open() {
        this.inventory = Bukkit.createInventory(this, size, translateTitle ? Text.color(title) : Text.colorRaw(title));
        render();
        viewer.openInventory(inventory);
    }

    public void reopen() {
        Sched.player(viewer, this::open);
    }

    public void back() {
        if (parent != null) {
            Sched.player(viewer, () -> parent.open());
        } else {
            Sched.player(viewer, () -> viewer.closeInventory());
        }
    }

    public void refresh() {
        if (inventory == null) {
            return;
        }
        inventory.clear();
        render();
        viewer.updateInventory();
    }

    protected abstract void render();

    public abstract void onClick(InventoryClickEvent event);

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    protected int size() {
        return size;
    }

    protected void set(int slot, ItemStack item) {
        if (inventory != null && slot >= 0 && slot < size) {
            inventory.setItem(slot, item);
        }
    }

    protected void fillBorder() {
        ItemStack pane = Items.make(accentPane(), "&r", List.of());
        int rows = size / 9;
        for (int col = 0; col < 9; col++) {
            set(col, pane);
            set((rows - 1) * 9 + col, pane);
        }
        for (int row = 1; row < rows - 1; row++) {
            set(row * 9, pane);
            set(row * 9 + 8, pane);
        }
    }

    private Material accentPane() {
        String color = plugin.getSettings().guiAccent == null ? "blue" : plugin.getSettings().guiAccent.toLowerCase(java.util.Locale.ROOT);
        return switch (color) {
            case "green" -> Material.LIME_STAINED_GLASS_PANE;
            case "purple" -> Material.MAGENTA_STAINED_GLASS_PANE;
            case "gold" -> Material.YELLOW_STAINED_GLASS_PANE;
            case "red" -> Material.RED_STAINED_GLASS_PANE;
            default -> Material.LIGHT_BLUE_STAINED_GLASS_PANE;
        };
    }

    protected ItemStack navPrev() {
        return Items.make(Material.ARROW, "&e上一页", List.of("&7点击翻页"));
    }

    protected ItemStack navNext() {
        return Items.make(Material.ARROW, "&e下一页", List.of("&7点击翻页"));
    }

    protected ItemStack backButton() {
        return Items.make(Material.OAK_DOOR, "&7返回", List.of("&7回到上一级"));
    }

    protected void noPermission(String permission) {
        viewer.sendMessage(Text.c(plugin.getSettings().prefix + "&c你没有权限执行该操作 (" + permission + ")"));
        viewer.playSound(viewer.getLocation(), "entity.villager.no", 1f, 1f);
    }
}
