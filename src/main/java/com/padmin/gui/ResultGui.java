package com.padmin.gui;

import com.padmin.PlayerAdminPlugin;
import com.padmin.util.Text;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;

/** 结果列表（删除数据步骤、批量操作结果） */
public class ResultGui extends Menu {

    private static final int PER_PAGE = 45;

    private final List<String> lines;
    private final int page;
    private final String menuTitle;

    public ResultGui(PlayerAdminPlugin plugin, Player viewer, Menu parent, String title, List<String> lines) {
        this(plugin, viewer, parent, title, lines, 0);
    }

    private ResultGui(PlayerAdminPlugin plugin, Player viewer, Menu parent, String title, List<String> lines, int page) {
        super(plugin, viewer, parent, 54, title);
        this.menuTitle = title;
        this.lines = lines;
        this.page = Math.max(0, page);
    }

    @Override
    protected void render() {
        fillBorder();
        int start = page * PER_PAGE;
        for (int i = 0; i < PER_PAGE; i++) {
            int idx = start + i;
            if (idx >= lines.size()) {
                break;
            }
            String line = lines.get(idx);
            Material icon = Material.GRAY_DYE;
            if (line.contains("&a✔")) {
                icon = Material.LIME_DYE;
            } else if (line.contains("&c✘")) {
                icon = Material.RED_DYE;
            } else if (line.contains("&e·")) {
                icon = Material.YELLOW_DYE;
            }
            set(i, Items.make(icon, "&f" + Text.cut(Text.strip(line), 32), List.of(line)));
        }
        if (lines.isEmpty()) {
            set(22, Items.make(Material.BARRIER, "&7无结果", List.of("&7没有产生任何步骤")));
        }
        set(45, page > 0 ? navPrev() : Items.make(Material.GRAY_STAINED_GLASS_PANE, "&r", List.of()));
        set(49, Items.make(Material.BOOK, "&e第 " + (page + 1) + " 页", List.of("&7共 &f" + lines.size() + " &7项")));
        set(53, (start + PER_PAGE) < lines.size() ? navNext()
                : Items.make(Material.GRAY_STAINED_GLASS_PANE, "&r", List.of()));
        set(48, backButton());
    }

    @Override
    public void onClick(InventoryClickEvent event) {
        int slot = event.getRawSlot();
        if (slot == 45 && page > 0) {
            new ResultGui(plugin, viewer, parent, menuTitle, lines, page - 1).open();
        } else if (slot == 53 && (page + 1) * PER_PAGE < lines.size()) {
            new ResultGui(plugin, viewer, parent, menuTitle, lines, page + 1).open();
        } else if (slot == 48) {
            back();
        }
    }
}
