package com.padmin.gui;

import com.padmin.PlayerAdminPlugin;
import com.padmin.util.Text;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;

/** 行为记录列表界面 */
public class LogGui extends Menu {

    private static final int PER_PAGE = 45;

    private final List<String> lines;
    private final int page;
    private final String menuTitle;

    public LogGui(PlayerAdminPlugin plugin, Player viewer, Menu parent, String title, List<String> lines) {
        this(plugin, viewer, parent, title, lines, 0);
    }

    private LogGui(PlayerAdminPlugin plugin, Player viewer, Menu parent, String title, List<String> lines, int page) {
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
            set(i, Items.make(Material.PAPER, "&f" + Text.cut(Text.strip(line), 28),
                    List.of(line, "&8#" + (idx + 1))));
        }
        if (lines.isEmpty()) {
            set(22, Items.make(Material.BARRIER, "&7暂无记录", List.of("&7该玩家还没有产生任何记录")));
        }

        set(45, page > 0 ? navPrev() : Items.make(Material.GRAY_STAINED_GLASS_PANE, "&r", List.of()));
        set(49, Items.make(Material.BOOK, "&e第 " + (page + 1) + " 页",
                List.of("&7共 &f" + lines.size() + " &7条记录")));
        set(53, (start + PER_PAGE) < lines.size() ? navNext()
                : Items.make(Material.GRAY_STAINED_GLASS_PANE, "&r", List.of()));
        set(48, backButton());
    }

    @Override
    public void onClick(InventoryClickEvent event) {
        int slot = event.getRawSlot();
        if (slot == 45 && page > 0) {
            new LogGui(plugin, viewer, parent, menuTitle, lines, page - 1).open();
        } else if (slot == 53 && (page + 1) * PER_PAGE < lines.size()) {
            new LogGui(plugin, viewer, parent, menuTitle, lines, page + 1).open();
        } else if (slot == 48) {
            back();
        }
    }
}
