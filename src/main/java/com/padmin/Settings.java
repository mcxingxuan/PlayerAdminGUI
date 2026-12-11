package com.padmin;

import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.List;

/** 读取并缓存 config.yml 中的配置项 */
public final class Settings {

    public final String prefix;
    /** 界面语言：zh_cn / en_us / fr_fr / ru_ru / es_es / ar_sa */
    public final String language;
    /** 自定义显示名：网页标题和游戏内主菜单标题 */
    public final String displayName;
    /** 网页强调色（#RRGGBB） */
    public final String webAccent;
    /** 游戏内边框强调色：blue / green / purple / gold / red */
    public final String guiAccent;
    public final int maxEvents;
    public final int autosaveMinutes;

    public final boolean logChat;
    public final boolean logCommands;
    public final boolean logBlocks;
    public final boolean logDeaths;
    public final boolean logAdvancements;
    public final boolean logWorld;

    public final boolean wipeVanilla;
    /** 插件目录里是否允许按“完整玩家名”匹配文件；false = 只认 UUID。 */
    public final boolean wipeNameMatch;
    /** 删除前是否备份到 plugins/PlayerAdminGUI/wipe-backup。 */
    public final boolean wipeBackup;
    public final boolean wipeWhitelist;
    public final boolean wipeUnban;
    public final boolean wipeAuthme;
    /** AuthMe 玩家 /unregister 验证成功后，是否联动执行同一套删档。 */
    public final boolean wipeOnUnregister;
    public final List<String> loginCommands;

    public final boolean simpleBotAuto;
    /** 是否同时扫描服务端根目录中名称含 bot 的文件夹（含 EasyBot 等独立 BOT）。 */
    public final boolean simpleBotScanRoot;
    public final List<String> simpleBotFolders;
    public final List<String> simpleBotFiles;

    public final List<String> extraFiles;
    public final List<String> extraYamlKeys;
    public final List<String> extraCommands;

    public final boolean playtimeEnabled;
    public final int playtimeLimitMinutes;
    public final int playtimeRestMinutes;
    public final int playtimeCheckSeconds;
    public final String playtimeKickMessage;

    /** EasyBot 绑定数据在独立主程序里；根目录扫描只做安全清理，数据库精确删行需单独开启。 */
    public final List<String> easyBotUnbindCommands;
    /** 自动识别 EasyBot 安装目录、版本和 SQLite/LiteDB 类型。 */
    public final boolean easyBotAutoDetect;
    /** 识别到 EasyBot 后，是否自动删除 Player 表中该玩家的行（外键级联清绑定）。 */
    public final boolean easyBotAutoDelete;
    /** 可选：EasyBot 数据目录；留空自动扫描服务器根目录 / plugins。 */
    public final String easyBotPath;

    /** 是否精确清理 BOT 的 SQLite 数据库中的玩家行（实验性，默认关闭）。 */
    public final boolean botDbEnabled;
    public final List<String> botDbFiles;
    public final String botDbTable;
    public final String botDbPlayerColumn;
    public final String botDbUuidColumn;

    public final boolean debug;

    public final boolean clientDownloadEnabled;

    public final boolean apiEnabled;
    public final String apiBind;
    public final int apiPort;
    public final String apiToken;

    public final boolean bungeeEnabled;
    public final String bungeeServerName;
    public final boolean bungeeSyncBan;
    public final boolean bungeeSyncKick;
    public final boolean bungeeSyncWipe;

    public final boolean updateEnabled;
    public final long updateIntervalMinutes;
    public final boolean updateNotifyOps;
    public final List<String> updateSources;

    private Settings(FileConfiguration c) {
        this.prefix = c.getString("settings.prefix", "&8[&6玩家管理&8] &r");
        this.language = com.padmin.util.Lang.normalize(c.getString("appearance.language", "zh_cn"));
        this.displayName = c.getString("appearance.display-name", "PlayerAdminGUI");
        this.webAccent = c.getString("appearance.web-accent", "#8b5cf6");
        this.guiAccent = c.getString("appearance.gui-accent", "blue");
        this.maxEvents = Math.max(10, c.getInt("settings.max-events-per-player", 120));
        this.autosaveMinutes = Math.max(1, c.getInt("settings.autosave-minutes", 3));

        this.logChat = c.getBoolean("log.chat", true);
        this.logCommands = c.getBoolean("log.commands", true);
        this.logBlocks = c.getBoolean("log.blocks", true);
        this.logDeaths = c.getBoolean("log.deaths", true);
        this.logAdvancements = c.getBoolean("log.advancements", true);
        this.logWorld = c.getBoolean("log.world-change", true);

        this.wipeVanilla = c.getBoolean("wipe.vanilla-files", true);
        this.wipeNameMatch = c.getBoolean("wipe.name-match", false);
        this.wipeBackup = c.getBoolean("wipe.backup", true);
        this.wipeWhitelist = c.getBoolean("wipe.whitelist", true);
        this.wipeUnban = c.getBoolean("wipe.unban", true);
        this.wipeAuthme = c.getBoolean("wipe.authme", true);
        this.wipeOnUnregister = c.getBoolean("wipe.on-player-unregister", true);
        this.loginCommands = list(c, "wipe.login-commands");

        this.simpleBotAuto = c.getBoolean("wipe.simplebot.auto", true);
        this.simpleBotScanRoot = c.getBoolean("wipe.simplebot.scan-root", true);
        this.simpleBotFolders = list(c, "wipe.simplebot.folders");
        this.simpleBotFiles = list(c, "wipe.simplebot.files");

        this.extraFiles = list(c, "wipe.extra-files");
        this.extraYamlKeys = list(c, "wipe.extra-yaml-keys");
        this.extraCommands = list(c, "wipe.extra-commands");

        this.easyBotUnbindCommands = list(c, "wipe.easybot.unbind-commands");
        this.easyBotAutoDetect = c.getBoolean("wipe.easybot.auto-detect", true);
        this.easyBotAutoDelete = c.getBoolean("wipe.easybot.auto-delete", true);
        this.easyBotPath = c.getString("wipe.easybot.path", "");
        this.botDbEnabled = c.getBoolean("wipe.bot-database.enabled", false);
        this.botDbFiles = list(c, "wipe.bot-database.files");
        this.botDbTable = c.getString("wipe.bot-database.table", "");
        this.botDbPlayerColumn = c.getString("wipe.bot-database.player-column", "");
        this.botDbUuidColumn = c.getString("wipe.bot-database.uuid-column", "");

        this.playtimeEnabled = c.getBoolean("playtime.enabled", false);
        this.playtimeLimitMinutes = Math.max(0, c.getInt("playtime.limit-minutes", 0));
        this.playtimeRestMinutes = Math.max(1, c.getInt("playtime.rest-minutes", 10));
        this.playtimeCheckSeconds = Math.max(5, c.getInt("playtime.check-seconds", 30));
        this.playtimeKickMessage = c.getString("playtime.kick-message",
                "&e本次游戏时间已到上限，请休息 {rest} 分钟后再回来。");

        this.debug = c.getBoolean("settings.debug", false);
        this.clientDownloadEnabled = c.getBoolean("client-download.enabled", true);
        this.apiEnabled = c.getBoolean("api.enabled", true);
        this.apiBind = c.getString("api.bind", "0.0.0.0");
        this.apiPort = Math.max(1, Math.min(65535, c.getInt("api.port", 8720)));
        this.apiToken = c.getString("api.token", "");

        this.bungeeEnabled = c.getBoolean("bungeecord.enabled", false);
        this.bungeeServerName = c.getString("bungeecord.server-name", "");
        this.bungeeSyncBan = c.getBoolean("bungeecord.sync-ban", true);
        this.bungeeSyncKick = c.getBoolean("bungeecord.sync-kick", true);
        this.bungeeSyncWipe = c.getBoolean("bungeecord.sync-wipe", false);

        this.updateEnabled = c.getBoolean("update.enabled", true);
        this.updateIntervalMinutes = Math.max(5L, c.getLong("update.interval-minutes", 360L));
        this.updateNotifyOps = c.getBoolean("update.notify-ops", true);
        this.updateSources = list(c, "update.sources");
    }

    private static List<String> list(FileConfiguration c, String path) {
        List<String> raw = c.getStringList(path);
        List<String> out = new ArrayList<>();
        for (String s : raw) {
            if (s != null && !s.isBlank()) {
                out.add(s.trim());
            }
        }
        return out;
    }

    public static Settings load(FileConfiguration c) {
        return new Settings(c);
    }
}
