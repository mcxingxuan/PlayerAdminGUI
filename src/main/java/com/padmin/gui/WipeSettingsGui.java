package com.padmin.gui;

import com.padmin.PlayerAdminPlugin;
import com.padmin.Settings;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * 删档设置：直接改 config.yml 并立即重载，不需要管理员手改文件。
 */
public class WipeSettingsGui extends Menu {

    public WipeSettingsGui(PlayerAdminPlugin plugin, Player viewer, Menu parent) {
        super(plugin, viewer, parent, 27, "&8删档设置");
    }

    @Override
    protected void render() {
        fillBorder();
        Settings s = plugin.getSettings();
        set(4, Items.make(Material.BOOK, "&b&l删档设置", List.of(
                "&7这里的开关会直接写入 config.yml",
                "&7改完立即生效，不需要重启"
        )));

        set(10, toggle("原版游戏数据", s.wipeVanilla,
                "&7背包 / 经验 / 坐标 / 进度 / 统计",
                "&7关闭后只删本插件档案，游戏数据不动"));

        set(12, toggle("精准模式（只认 UUID）", !s.wipeNameMatch,
                "&a开启：只删选中玩家 UUID 的文件",
                "&7不会按名字碰其他玩家；建议保持开启"));

        set(14, toggle("删除前备份", s.wipeBackup,
                "&7删除前复制到 wipe-backup/<时间>/",
                "&7备份失败的文件会跳过，不会强删"));

        set(18, toggle("自动扫描服务端根目录 BOT", s.simpleBotScanRoot,
                "&7自动查找根目录名称含 bot 的文件夹（含 EasyBot 等）",
                "&7只删该玩家同名数据文件与 YAML 节点",
                "&7数据库文件（.db/.sqlite 等）会跳过，不会删坏绑定库"));

        set(19, toggle("玩家 /unregister 联动删档", s.wipeOnUnregister,
                "&7AuthMe 玩家自助注销、密码验证成功后",
                "&7自动执行同一套删档；密码错误不会触发",
                "&7关闭后只注销账号，不清理游戏数据"));

        set(20, toggle("自动扫描 BOT（插件目录）", s.simpleBotAuto,
                "&7扫描 plugins 下 simplebot.folders 指定的目录",
                "&7默认 SimpleBot / SimpleBots；只删该玩家同名文件与 YAML 节点",
                "&7关闭后删档完全不碰任何 BOT 数据"));

        set(21, toggle("BOT 数据库精确清理", s.botDbEnabled,
                "&7只删 SQLite 表中该玩家的绑定行，不删数据库文件",
                "&7表名/列名留空会自动识别唯一的绑定表",
                "&7识别失败会在删档结果里列出候选表",
                "&7仅支持 SQLite；LiteDB 等其他数据库不适用"));

        String cmd = s.easyBotUnbindCommands.isEmpty()
                ? "&7未配置（只安全扫描、不解绑）"
                : "&f" + String.join(" ; ", s.easyBotUnbindCommands);
        set(16, Items.make(Material.NAME_TAG, "&eEasyBot 解绑命令（可选）",
                List.of("&7当前: " + cmd,
                        "&7只有你的 EasyBot 版本提供控制台命令才填",
                        "&7支持 {player} {uuid}；输入 &f- &7清空",
                        "&7留空 = 只安全扫描、不解绑")));

        set(23, Items.make(Material.WRITABLE_BOOK, "&e数据库表 / 列（可选）",
                List.of("&7表: &f" + orAuto(s.botDbTable),
                        "&7玩家列: &f" + orAuto(s.botDbPlayerColumn),
                        "&7UUID 列: &f" + orAuto(s.botDbUuidColumn),
                        "&7留空 = 自动识别唯一绑定表",
                        "&e点击输入：表名|玩家列|UUID列")));

        set(24, toggle("EasyBot 自动识别并删库", s.easyBotAutoDelete,
                "&7自动识别 EasyBot 版本和 SQLite 主库",
                "&7只删 Player 表中该玩家行，外键级联清绑定",
                "&7删除前备份；LiteDB 自动跳过，不硬改"));

        set(25, Items.make(Material.NAME_TAG, "&eEasyBot 数据目录（可选）",
                List.of("&7当前: &f" + shortPath(s.easyBotPath),
                        "&7留空 = 自动扫描服务器根目录和 plugins",
                        "&7Docker 数据在根目录外时，在这里填挂载路径",
                        "&e点击输入路径；输入 &f- &7恢复自动扫描")));

        set(22, backButton());
    }

    private String orAuto(String value) {
        return value == null || value.isBlank() ? "自动识别" : value;
    }

    private String shortPath(String value) {
        if (value == null || value.isBlank()) {
            return "自动扫描";
        }
        return value.length() > 32 ? "…" + value.substring(value.length() - 31) : value;
    }

    private org.bukkit.inventory.ItemStack toggle(String name, boolean on, String... lore) {
        List<String> lines = new ArrayList<>();
        lines.add(on ? "&a当前: 已开启" : "&c当前: 已关闭");
        for (String line : lore) {
            lines.add(line);
        }
        lines.add("&e点击切换");
        return Items.make(on ? Material.LIME_DYE : Material.GRAY_DYE,
                (on ? "&a" : "&7") + name, lines);
    }

    @Override
    public void onClick(InventoryClickEvent event) {
        if (!viewer.hasPermission("padmin.wipe")) {
            noPermission("padmin.wipe");
            return;
        }
        int slot = event.getRawSlot();
        Settings s = plugin.getSettings();
        switch (slot) {
            case 10 -> saveBool("wipe.vanilla-files", !s.wipeVanilla);
            case 12 -> saveBool("wipe.name-match", !s.wipeNameMatch);
            case 14 -> saveBool("wipe.backup", !s.wipeBackup);
            case 18 -> saveBool("wipe.simplebot.scan-root", !s.simpleBotScanRoot);
            case 19 -> saveBool("wipe.on-player-unregister", !s.wipeOnUnregister);
            case 20 -> saveBool("wipe.simplebot.auto", !s.simpleBotAuto);
            case 21 -> saveBool("wipe.bot-database.enabled", !s.botDbEnabled);
            case 24 -> saveBool("wipe.easybot.auto-delete", !s.easyBotAutoDelete);
            case 25 -> plugin.getChatInput().request(viewer,
                    "&e输入 EasyBot 数据目录（相对服务器根目录或绝对路径；输入 - 恢复自动扫描）", input -> {
                        String value = input == null ? "" : input.trim();
                        if ("-".equals(value)) {
                            value = "";
                        }
                        plugin.getConfig().set("wipe.easybot.path", value);
                        plugin.saveConfig();
                        plugin.reloadPlugin();
                        viewer.sendMessage(com.padmin.util.Text.c(plugin.getSettings().prefix
                                + (value.isEmpty() ? "&a已恢复 EasyBot 自动扫描" : "&a已保存 EasyBot 数据目录")));
                        refresh();
                    });
            case 16 -> plugin.getChatInput().request(viewer,
                    "&e输入 EasyBot 解绑命令（支持 {player} {uuid}；输入 - 清空）", input -> {
                        String value = input == null ? "" : input.trim();
                        List<String> commands = new ArrayList<>();
                        if (!value.isEmpty() && !"-".equals(value)) {
                            commands.add(value);
                        }
                        plugin.getConfig().set("wipe.easybot.unbind-commands", commands);
                        plugin.saveConfig();
                        plugin.reloadPlugin();
                        viewer.sendMessage(com.padmin.util.Text.c(plugin.getSettings().prefix
                                + (commands.isEmpty() ? "&a已清空 EasyBot 解绑命令" : "&a已保存 EasyBot 解绑命令")));
                        refresh();
                    });
            case 23 -> plugin.getChatInput().request(viewer,
                    "&e输入 表名|玩家列|UUID列（留空 = 自动识别；输入 - 清空）", input -> {
                        String value = input == null ? "" : input.trim();
                        String[] parts = "-".equals(value) ? new String[0] : value.split("\\|", -1);
                        String table = parts.length > 0 ? parts[0].trim() : "";
                        String player = parts.length > 1 ? parts[1].trim() : "";
                        String uuid = parts.length > 2 ? parts[2].trim() : "";
                        plugin.getConfig().set("wipe.bot-database.table", table);
                        plugin.getConfig().set("wipe.bot-database.player-column", player);
                        plugin.getConfig().set("wipe.bot-database.uuid-column", uuid);
                        plugin.saveConfig();
                        plugin.reloadPlugin();
                        viewer.sendMessage(com.padmin.util.Text.c(plugin.getSettings().prefix
                                + "&a已保存 BOT 数据库表 / 列；留空项会自动识别"));
                        refresh();
                    });
            case 22 -> back();
            default -> {
            }
        }
    }

    private void saveBool(String path, boolean value) {
        plugin.getConfig().set(path, value);
        plugin.saveConfig();
        plugin.reloadPlugin();
        viewer.sendMessage(com.padmin.util.Text.c(plugin.getSettings().prefix + "&a已保存到 config.yml 并立即生效"));
        refresh();
    }
}
