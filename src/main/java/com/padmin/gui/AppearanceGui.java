package com.padmin.gui;

import com.padmin.PlayerAdminPlugin;
import com.padmin.Settings;
import com.padmin.util.Lang;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** 个性化设置：语言、显示名、网页强调色、游戏内边框。 */
public class AppearanceGui extends Menu {

    private static final Pattern HEX = Pattern.compile("#[0-9a-fA-F]{6}");
    private static final List<String> GUI_COLORS = List.of("blue", "green", "purple", "gold", "red");

    public AppearanceGui(PlayerAdminPlugin plugin, Player viewer, Menu parent) {
        super(plugin, viewer, parent, 27, "&8个性化设置");
    }

    @Override
    protected void render() {
        fillBorder();
        Settings s = plugin.getSettings();
        set(4, Items.make(Material.BRUSH, "&b&l个性化设置", List.of(
                "&7这里的设置会写入 config.yml",
                "&7改完立即生效，不需要重启"
        )));

        set(10, Items.make(Material.BOOK, "&b语言 / Language", List.of(
                "&7当前: &f" + Lang.nativeName(s.language),
                "&7支持 中文 / English / Français / Русский",
                "&7Español / العربية",
                "&e点击切换下一种语言"
        )));

        set(12, Items.make(Material.NAME_TAG, "&e显示名", List.of(
                com.padmin.util.Text.color("&7当前: &f") + s.displayName,
                "&7用于网页标题和游戏内主菜单",
                "&e点击输入（最多 32 字符）"
        )));

        set(14, Items.make(Material.PAINTING, "&6游戏内边框", List.of(
                "&7当前: &f" + s.guiAccent,
                "&7blue / green / purple / gold / red",
                "&e点击切换"
        )));

        set(16, Items.make(Material.ENDER_EYE, "&d网页强调色", List.of(
                "&7当前: &f" + s.webAccent,
                "&7用于网页按钮和导航高亮",
                "&e点击输入 #RRGGBB"
        )));

        set(22, backButton());
    }

    @Override
    public void onClick(InventoryClickEvent event) {
        if (!viewer.hasPermission("padmin.use")) {
            noPermission("padmin.use");
            return;
        }
        Settings s = plugin.getSettings();
        switch (event.getRawSlot()) {
            case 10 -> {
                String next = Lang.next(s.language);
                save("appearance.language", next);
                viewer.sendMessage(com.padmin.util.Text.c(plugin.getSettings().prefix
                        + "&a语言已切换: &f" + Lang.nativeName(next)));
                reopenSelf();
            }
            case 12 -> plugin.getChatInput().request(viewer, "&e请输入显示名（最多 32 字符）", input -> {
                String value = input == null ? "" : input.trim();
                if (value.isEmpty() || value.length() > 32) {
                    viewer.sendMessage(com.padmin.util.Text.c(plugin.getSettings().prefix + "&c显示名需为 1-32 个字符"));
                    return;
                }
                save("appearance.display-name", value);
                viewer.sendMessage(com.padmin.util.Text.c(plugin.getSettings().prefix + "&a显示名已保存"));
            });
            case 14 -> {
                String current = s.guiAccent == null ? "blue" : s.guiAccent.toLowerCase(java.util.Locale.ROOT);
                int i = GUI_COLORS.indexOf(current);
                String next = GUI_COLORS.get((i + 1) % GUI_COLORS.size());
                save("appearance.gui-accent", next);
                viewer.sendMessage(com.padmin.util.Text.c(plugin.getSettings().prefix + "&a边框颜色已切换: &f" + next));
                refresh();
            }
            case 16 -> plugin.getChatInput().request(viewer, "&e请输入网页强调色，例如 #8b5cf6", input -> {
                String value = input == null ? "" : input.trim();
                if (!HEX.matcher(value).matches()) {
                    viewer.sendMessage(com.padmin.util.Text.c(plugin.getSettings().prefix + "&c格式必须是 #RRGGBB"));
                    return;
                }
                save("appearance.web-accent", value.toLowerCase(java.util.Locale.ROOT));
                viewer.sendMessage(com.padmin.util.Text.c(plugin.getSettings().prefix + "&a网页强调色已保存"));
            });
            case 22 -> back();
            default -> {
            }
        }
    }

    private void save(String path, String value) {
        plugin.getConfig().set(path, value);
        plugin.saveConfig();
        plugin.reloadPlugin();
        refresh();
    }

    private void reopenSelf() {
        viewer.closeInventory();
        SchedOpen.open(plugin, viewer, parent);
    }

    /** 小工具：延迟重开当前页面，让标题和语言立即刷新。 */
    private static final class SchedOpen {
        private static void open(PlayerAdminPlugin plugin, Player viewer, Menu parent) {
            com.padmin.util.Sched.player(viewer, () ->
                    new AppearanceGui(plugin, viewer, parent).open());
        }
    }
}
