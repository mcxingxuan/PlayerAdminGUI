package com.padmin.gui;

import com.padmin.PlayerAdminPlugin;
import com.padmin.data.EventRecord;
import com.padmin.data.PlayerProfileData;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** 主菜单 */
public class MainMenu extends Menu {

    public MainMenu(PlayerAdminPlugin plugin, Player viewer) {
        super(plugin, viewer, null, 54, "&8&l" + plugin.getSettings().displayName, false);
    }

    @Override
    protected void render() {
        fillBorder();

        Runtime rt = Runtime.getRuntime();
        long usedMb = (rt.totalMemory() - rt.freeMemory()) / 1048576L;
        long maxMb = rt.maxMemory() / 1048576L;
        double tps = 20.0;
        try {
            Object result = Bukkit.getServer().getClass().getMethod("getTPS").invoke(Bukkit.getServer());
            if (result instanceof double[] values && values.length > 0) {
                tps = values[0];
            }
        } catch (Throwable ignored) {
        }
        String tpsColor = tps >= 19.5 ? "&a" : tps >= 15 ? "&e" : "&c";
        int banCount = plugin.getPunish().entries().size();
        int whitelistCount = Bukkit.getWhitelistedPlayers().size();

        set(4, Items.make(Material.BEACON, "&b&l服务器概况", List.of(
                "&7在线人数: &f" + Bukkit.getOnlinePlayers().size() + " &7/ &f" + Bukkit.getMaxPlayers(),
                "&7TPS: " + tpsColor + String.format("%.1f", tps),
                "&7内存: &f" + usedMb + " MB &7/ &f" + maxMb + " MB",
                "&7已记录玩家: &f" + plugin.getStore().size() + " &7人",
                "&7封禁中: &f" + banCount + " &7人   &7白名单: &f" + whitelistCount + " &7人"
        )));

        set(19, Items.make(Material.PLAYER_HEAD, "&a在线玩家", List.of(
                "&7当前在线: &f" + Bukkit.getOnlinePlayers().size() + " 人",
                "&7查看在线玩家并管理"
        )));

        set(20, Items.make(Material.BOOK, "&e全部玩家", List.of(
                "&7共 &f" + plugin.getStore().size() + " &7份玩家档案",
                "&7含离线玩家，按最近活跃排序"
        )));

        set(21, Items.make(Material.IRON_BARS, "&c封禁管理", List.of(
                "&7当前封禁: &f" + banCount + " 人",
                "&7查看 / 解禁 / 追加封禁"
        )));

        set(22, Items.make(Material.WHITE_WOOL, "&f白名单", List.of(
                "&7当前白名单: &f" + whitelistCount + " 人",
                "&7添加 / 移出白名单"
        )));

        set(23, Items.make(Material.WRITTEN_BOOK, "&d玩家动态", List.of(
                "&7查看全服最近的玩家行为",
                "&7登录、聊天、破坏、死亡、成就…"
        )));

        set(24, Items.make(Material.COMPASS, "&b搜索玩家", List.of(
                "&7输入玩家名快速定位档案"
        )));

        set(40, Items.make(Material.COMPARATOR, "&6删档设置", List.of(
                "&7原版数据 / 精准 UUID / 删除前备份",
                "&7EasyBot 解绑命令",
                "&7修改后直接同步 config.yml"
        )));

        set(41, Items.make(Material.BRUSH, "&b个性化设置", List.of(
                "&7语言 / 显示名 / 网页强调色 / 边框",
                "&7支持中文、English、Français、Русский",
                "&7Español、العربية"
        )));

        set(45, Items.make(Material.BARRIER, "&c关闭", List.of("&7关闭界面")));

        set(49, Items.make(Material.PAPER, "&7使用说明", List.of(
                "&7左键打开对应功能",
                "&7Shift+左键：部分按钮可自定义输入",
                "&7删除数据不可恢复，请谨慎操作",
                "&8/padmin 也可用指令操作"
        )));

        set(53, Items.make(Material.REDSTONE, "&c重载配置", List.of(
                "&7重新读取 config.yml",
                "&7不影响已收集的数据"
        )));
    }

    @Override
    public void onClick(InventoryClickEvent event) {
        int slot = event.getRawSlot();
        switch (slot) {
            case 19 -> new PlayerListGui(plugin, viewer, this, true, 0).open();
            case 20 -> new PlayerListGui(plugin, viewer, this, false, 0).open();
            case 21 -> new BanListGui(plugin, viewer, this, 0).open();
            case 22 -> new WhitelistGui(plugin, viewer, this, 0).open();
            case 23 -> openGlobalLog();
            case 24 -> plugin.getChatInput().request(viewer, "&e请输入要搜索的玩家名", input -> {
                PlayerProfileData data = plugin.getStore().getByName(input);
                Player online = Bukkit.getPlayerExact(input);
                if (data != null) {
                    new PlayerDetailGui(plugin, viewer, MainMenu.this, data.uuid,
                            data.displayName()).open();
                } else if (online != null) {
                    new PlayerDetailGui(plugin, viewer, MainMenu.this, online.getUniqueId(),
                            online.getName()).open();
                } else {
                    viewer.sendMessage(com.padmin.util.Text.c(plugin.getSettings().prefix
                            + "&c没有找到玩家 &f" + input + "&c 的档案"));
                }
            });
            case 40 -> {
                if (!viewer.hasPermission("padmin.wipe")) {
                    noPermission("padmin.wipe");
                    return;
                }
                new WipeSettingsGui(plugin, viewer, this).open();
            }
            case 41 -> new AppearanceGui(plugin, viewer, this).open();
            case 45 -> viewer.closeInventory();
            case 53 -> {
                if (!viewer.hasPermission("padmin.reload")) {
                    noPermission("padmin.reload");
                    return;
                }
                plugin.reloadPlugin();
                viewer.sendMessage(com.padmin.util.Text.c(plugin.getSettings().prefix + "&a配置已重载"));
                refresh();
            }
            default -> {
            }
        }
    }

    private void openGlobalLog() {
        List<EventRecord> all = new ArrayList<>();
        for (PlayerProfileData p : plugin.getStore().all()) {
            all.addAll(p.events);
        }
        all.sort(Comparator.comparingLong((EventRecord r) -> r.time).reversed());
        List<String> lines = new ArrayList<>();
        int limit = Math.min(all.size(), 900);
        for (int i = 0; i < limit; i++) {
            EventRecord r = all.get(i);
            lines.add("&7[" + timeText(r) + "] &f" + r.type + " &7» &f" + r.detail);
        }
        if (lines.isEmpty()) {
            lines.add("&7暂无记录");
        }
        new LogGui(plugin, viewer, this, "&8全服玩家动态", lines).open();
    }

    private String timeText(EventRecord r) {
        return new java.text.SimpleDateFormat("MM-dd HH:mm").format(new java.util.Date(r.time));
    }
}
