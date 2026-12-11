package com.padmin.manager;

import com.padmin.PlayerAdminPlugin;
import com.padmin.Settings;
import com.padmin.util.Sched;
import org.bukkit.BanList;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 彻底删除某个玩家的所有数据：
 * 1. 原版 playerdata（背包/经验/末影箱/生命/位置）、advancements（进度）、stats（统计）及备份
 * 2. 主记分板记录、白名单（whitelist.json 同步）、封禁列表（含原版 ban）
 * 3. 登录插件（AuthMe API / authme unregister 命令）
 * 4. SimpleBot 等插件目录中与玩家同名的数据文件、以及配置里的该玩家节点
 * 5. 本插件自己的玩家档案
 */
public class DataWipeManager {

    /** 正在删档的玩家 UUID：期间拒绝登录，避免旧数据在删完前又被加载/写回。 */
    private static final Set<UUID> WIPING = ConcurrentHashMap.newKeySet();

    private final PlayerAdminPlugin plugin;

    public DataWipeManager(PlayerAdminPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean isWiping(UUID uuid) {
        return uuid != null && WIPING.contains(uuid);
    }

    public void wipe(OfflinePlayer target, Consumer<List<String>> done) {
        wipe(target, null, true, done);
    }

    public void wipe(OfflinePlayer target, Player viewer, Consumer<List<String>> done) {
        wipe(target, viewer, true, done);
    }

    public void wipe(OfflinePlayer target, Player viewer, boolean broadcast, Consumer<List<String>> done) {
        wipeInternal(target, viewer, broadcast, "&c你的数据正在被管理员清除", done);
    }

    /** 玩家在 AuthMe 里 /unregister 成功后触发，踢出提示与管理员删档区分。 */
    public void wipeForUnregister(OfflinePlayer target, Consumer<List<String>> done) {
        wipeInternal(target, null, true, "&c账号已注销，正在清理你的玩家数据", done);
    }

    private void wipeInternal(OfflinePlayer target, Player viewer, boolean broadcast,
                              String kickMessage, Consumer<List<String>> done) {
        Settings s = plugin.getSettings();
        List<String> steps = new ArrayList<>();
        UUID uuid = target.getUniqueId();
        String name = target.getName();
        if (name == null || name.isEmpty()) {
            name = plugin.getStore().nameOf(uuid);
        }
        if (name == null || name.isEmpty()) {
            name = nameFromUserCache(uuid);
        }
        final String playerName = name == null ? "" : name;
        // 精准模式：只使用选中的这个玩家 UUID，不推测其他 UUID
        List<UUID> ids = candidateUuids(uuid, playerName);
        WIPING.addAll(ids);
        Thread guard = new Thread(() -> {
            try {
                Thread.sleep(20_000L);
            } catch (InterruptedException ignored) {
            }
            WIPING.removeAll(ids);
        }, "padmin-wipe-guard");
        guard.setDaemon(true);
        guard.start();
        List<File> worldDirs = collectWorldDirs();
        steps.add("&7· 匹配到的玩家 UUID: " + ids);
        plugin.getLogger().info("开始删档: " + playerName + " UUID候选=" + ids);

        // ---------- 同步部分 ----------
        Player online = target.getPlayer();
        boolean wasOnline = online != null;
        if (online != null) {
            try {
                online.saveData();
                steps.add("&a✔ 已先保存在线玩家当前数据");
            } catch (Throwable t) {
                steps.add("&7· 在线数据预保存失败，继续按退出写盘处理: " + t.getMessage());
            }
            Sched.kick(online, com.padmin.util.Text.strip(kickMessage));
            steps.add("&a✔ 已强制踢出在线玩家");
        } else {
            steps.add("&7· 玩家不在线，跳过踢出");
        }

        if (s.wipeWhitelist) {
            boolean wasWhitelisted = false;
            boolean fileRemoved = false;
            try {
                wasWhitelisted = target.isWhitelisted();
                if (wasWhitelisted) {
                    target.setWhitelisted(false);
                }
            } catch (Throwable t) {
                steps.add("&c✘ 白名单 API 移除失败: " + t.getMessage());
            }
            try {
                // 兜底直接同步 whitelist.json，避免 API 与文件不同步
                for (UUID id : ids) {
                    fileRemoved |= removeWhitelistFileEntry(id, playerName);
                }
                Bukkit.reloadWhitelist();
            } catch (Throwable t) {
                steps.add("&c✘ whitelist.json 清理失败: " + t.getMessage());
            }
            if (wasWhitelisted || fileRemoved) {
                steps.add("&a✔ 已从白名单移除（whitelist.json 已同步）");
            } else if (!steps.contains("&c✘ 白名单 API 移除失败")) {
                steps.add("&7· 玩家不在白名单中");
            }
        }

        if (s.wipeUnban) {
            boolean pluginBan = plugin.getPunish().isBanned(uuid, name);
            boolean vanillaBan = false;
            if (pluginBan) {
                plugin.getPunish().unban(target);
            }
            try {
                if (name != null && !name.isEmpty() && Bukkit.getBanList(BanList.Type.NAME).isBanned(name)) {
                    Bukkit.getBanList(BanList.Type.NAME).pardon(name);
                    vanillaBan = true;
                }
            } catch (Throwable t) {
                steps.add("&c✘ 原版封禁解除失败: " + t.getMessage());
            }
            boolean ipBan = false;
            try {
                var profile = plugin.getStore().get(uuid);
                String lastIp = profile == null ? "" : profile.lastIp;
                if (lastIp != null && !lastIp.isBlank() && plugin.getPunish().isIpBanned(lastIp)) {
                    ipBan = plugin.getPunish().ipUnban(lastIp);
                }
            } catch (Throwable ignored) {
            }
            if (pluginBan || vanillaBan || ipBan) {
                steps.add("&a✔ 已从封禁列表移除" + (vanillaBan ? "（含原版 ban）" : ""));
            } else if (!steps.contains("&c✘ 原版封禁解除失败")) {
                steps.add("&7· 玩家未被封禁");
            }
        }

        wipeScoreboard(name, steps);

        List<String> commands = new ArrayList<>();

        // ---------- 异步部分 ----------
        Sched.async(() -> {
            File backupRoot = null;
            if (s.wipeBackup) {
                try {
                    String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
                    backupRoot = new File(plugin.getDataFolder(), "wipe-backup/" + stamp);
                    Files.createDirectories(backupRoot.toPath());
                    steps.add("&7· 删除前备份目录: " + backupRoot.getPath());
                } catch (Throwable t) {
                    steps.add("&c✘ 备份目录创建失败，已停止删除: " + t.getMessage());
                    WIPING.removeAll(ids);
                    done.accept(steps);
                    return;
                }
            }
            if (wasOnline) {
                try {
                    // 等玩家真正退出，并给服务器时间把背包/进度/统计写盘，避免删完又被写回来
                    for (int i = 0; i < 15 && target.getPlayer() != null; i++) {
                        Thread.sleep(200L);
                    }
                    Thread.sleep(1000L);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
            }
            if (s.wipeVanilla) {
                wipeVanilla(ids, worldDirs, playerName, steps, backupRoot);
            }
            wipePluginPlayerData(playerName, ids, steps, backupRoot);
            if (s.wipeAuthme) {
                wipeAuthme(playerName, steps, commands);
            }
            for (String cmd : s.loginCommands) {
                commands.add(cmd);
            }
            if (s.simpleBotAuto) {
                wipeBot("BOT", playerName, uuid, s.simpleBotFolders, s.simpleBotScanRoot, steps, backupRoot);
            }
            if (s.botDbEnabled) {
                wipeBotDatabases(s, playerName, uuid, steps, backupRoot);
            }
            if (s.easyBotAutoDetect) {
                wipeEasyBotAuto(s, playerName, uuid, steps, backupRoot);
            }
            for (String tpl : s.simpleBotFiles) {
                deleteTemplate(tpl, playerName, uuid, steps);
            }
            // EasyBot 是独立主程序，绑定数据在它的 appdata 数据库里，不在 plugins/EasyBot。
            // 默认不删库；开启 bot-database 时只精确删该玩家行，避免把全服绑定一起清掉。
            commands.addAll(s.easyBotUnbindCommands);
            for (String tpl : s.extraFiles) {
                deleteTemplate(tpl, playerName, uuid, steps);
            }
            for (String tpl : s.extraYamlKeys) {
                deleteYamlKey(tpl, playerName, uuid, steps);
            }
            commands.addAll(s.extraCommands);

            if (s.wipeVanilla) {
                // 二次清理，兜住退出过程中迟到的写盘
                wipeVanilla(ids, worldDirs, playerName, new ArrayList<>(), backupRoot);
            }
            wipePluginPlayerData(playerName, ids, new ArrayList<>(), backupRoot);

            // 三次校验：文件被短暂占用时重试，避免出现“提示成功但游戏内数据还在”
            int remaining = countRemaining(ids, playerName, worldDirs);
            for (int attempt = 1; attempt <= 2 && remaining > 0; attempt++) {
                try {
                    Thread.sleep(1000L);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                    break;
                }
                if (s.wipeVanilla) {
                    wipeVanilla(ids, worldDirs, playerName, new ArrayList<>(), backupRoot);
                }
                wipePluginPlayerData(playerName, ids, new ArrayList<>(), backupRoot);
                remaining = countRemaining(ids, playerName, worldDirs);
            }
            if (remaining > 0) {
                steps.add("&c✘ 仍有 " + remaining + " 个玩家数据文件未能删除，可能被其他进程占用");
            } else {
                steps.add("&a✔ 已复核：未发现残留的玩家数据文件");
            }

            Runnable after = () -> {
                for (String cmd : commands) {
                    String filled = fill(cmd, playerName, uuid);
                    if (filled.isBlank()) {
                        continue;
                    }
                    try {
                        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), filled);
                    } catch (Throwable t) {
                        steps.add("&c✘ 命令执行失败: " + filled);
                    }
                }
                for (UUID id : ids) {
                    plugin.getStore().delete(id);
                }
                steps.add("&a✔ 已删除本插件内的玩家档案");
                WIPING.removeAll(ids);

                plugin.getLogger().info("已清除玩家数据: " + playerName + " (" + uuid + ")");
                for (String step : steps) {
                    plugin.getLogger().info("  " + step.replaceAll("§[0-9a-fA-F]", "").replaceAll("&[0-9a-fA-F]", ""));
                }
                if (broadcast) {
                    plugin.getBungee().broadcastWipe(uuid, playerName);
                }
                done.accept(steps);
            };
            if (viewer != null && viewer.isOnline()) {
                Sched.player(viewer, after);
            } else {
                Sched.global(after);
            }
        });
    }

    // ---------------- 原版数据 ----------------

    private List<File> collectWorldDirs() {
        LinkedHashSet<File> dirs = new LinkedHashSet<>();
        for (World world : Bukkit.getWorlds()) {
            dirs.add(world.getWorldFolder());
        }
        File container = Bukkit.getWorldContainer();
        File[] subs = container.listFiles(File::isDirectory);
        if (subs != null) {
            for (File sub : subs) {
                if (new File(sub, "playerdata").isDirectory()) {
                    dirs.add(sub);
                }
            }
        }
        return new ArrayList<>(dirs);
    }

    private void wipeVanilla(List<UUID> ids, List<File> worldDirs, String name, List<String> steps, File backupRoot) {
        int[] counts = new int[3]; // found, deleted, failed
        for (File root : worldDirs) {
            for (String sub : new String[]{"playerdata", "players", "advancements", "stats", "statistics"}) {
                deleteMatchingFiles(new File(root, sub), ids, name, counts, false, backupRoot);
            }
        }
        if (counts[1] > 0) {
            steps.add("&a✔ 已删除原版数据文件 " + counts[1]
                    + " 个（背包/经验/末影箱/生命饥饿/坐标/进度/统计）");
        } else if (counts[0] > 0) {
            steps.add("&c✘ 找到 " + counts[0] + " 个原版数据文件，但一个都没删掉（文件可能被占用）");
        }
        if (counts[2] > 0) {
            steps.add("&c✘ 有 " + counts[2] + " 个原版数据文件备份/删除失败，详见控制台");
        }
    }

    /** 删除目录下与玩家 UUID（含带/不带连字符）或玩家名匹配的文件，覆盖 .dat/.dat_old/.json/.yml 等后缀。 */
    private void deleteMatchingFiles(File dir, List<UUID> ids, String name, int[] counts, boolean allowName, File backupRoot) {
        File[] files = dir.listFiles();
        if (files == null) {
            return;
        }
        for (File file : files) {
            if (!file.isFile() || !matchesPlayerFile(file, ids, name, allowName)) {
                continue;
            }
            counts[0]++;
            if (!backupFile(file, backupRoot)) {
                counts[2]++;
                plugin.getLogger().warning("备份失败，已跳过删除: " + file.getAbsolutePath());
                continue;
            }
            try {
                if (file.delete()) {
                    counts[1]++;
                } else {
                    counts[2]++;
                    plugin.getLogger().warning("玩家数据文件删除失败: " + file.getAbsolutePath());
                }
            } catch (Throwable t) {
                counts[2]++;
                plugin.getLogger().warning("玩家数据文件删除异常: " + file.getAbsolutePath() + " - " + t.getMessage());
            }
        }
    }

    private boolean matchesPlayerFile(File file, List<UUID> ids, String name, boolean allowName) {
        String lower = file.getName().toLowerCase(Locale.ROOT);
        int dot = lower.indexOf('.');
        String stem = dot >= 0 ? lower.substring(0, dot) : lower;
        for (UUID id : ids) {
            if (id == null) {
                continue;
            }
            String dashed = id.toString().toLowerCase(Locale.ROOT);
            if (stem.equals(dashed) || stem.equals(dashed.replace("-", ""))) {
                return true;
            }
        }
        return allowName && name != null && !name.isBlank() && stem.equals(name.toLowerCase(Locale.ROOT));
    }

    /** 自动收集服务器里所有可能保存玩家数据的目录（原版 + 常见插件）。 */
    private List<File> collectAllPlayerDataDirs(List<File> worldDirs) {
        LinkedHashSet<File> dirs = new LinkedHashSet<>();
        for (File root : worldDirs) {
            dirs.add(new File(root, "playerdata"));
            dirs.add(new File(root, "players"));
            dirs.add(new File(root, "advancements"));
            dirs.add(new File(root, "stats"));
            dirs.add(new File(root, "statistics"));
        }
        dirs.addAll(collectPluginPlayerDataDirs());
        return new ArrayList<>(dirs);
    }

    /** 扫描 plugins 下名为 playerdata / userdata 的目录，适配 Essentials、CMI、AuthMe、PerWorldInventory 等。 */
    private List<File> collectPluginPlayerDataDirs() {
        LinkedHashSet<File> dirs = new LinkedHashSet<>();
        File plugins = new File(serverRoot(), "plugins");
        addIfDirectory(new File(plugins, "Essentials/userdata"), dirs);
        addIfDirectory(new File(plugins, "CMI/playerdata"), dirs);
        addIfDirectory(new File(plugins, "AuthMe/playerdata"), dirs);
        addIfDirectory(new File(plugins, "PerWorldInventory/playerdata"), dirs);
        scanPlayerDataDirs(plugins, 0, dirs);
        return new ArrayList<>(dirs);
    }

    private void addIfDirectory(File file, Set<File> dirs) {
        if (file.isDirectory()) {
            dirs.add(file);
        }
    }

    private void scanPlayerDataDirs(File dir, int depth, Set<File> out) {
        if (depth > 4 || dir == null || !dir.isDirectory()) {
            return;
        }
        File[] subs = dir.listFiles(File::isDirectory);
        if (subs == null) {
            return;
        }
        for (File sub : subs) {
            String lower = sub.getName().toLowerCase(Locale.ROOT);
            if ("playeradmingui".equals(lower)) {
                continue; // 本插件档案由 PlayerStore 统一删除，避免绕过写队列
            }
            if ("playerdata".equals(lower) || "userdata".equals(lower) || "players".equals(lower)) {
                out.add(sub);
            }
            scanPlayerDataDirs(sub, depth + 1, out);
        }
    }

    private void wipePluginPlayerData(String name, List<UUID> ids, List<String> steps, File backupRoot) {
        int[] counts = new int[3];
        for (File dir : collectPluginPlayerDataDirs()) {
            deleteMatchingFiles(dir, ids, name, counts, plugin.getSettings().wipeNameMatch, backupRoot);
        }
        if (counts[1] > 0) {
            steps.add("&a✔ 已清理其他插件的玩家数据 " + counts[1] + " 个");
        } else if (counts[0] > 0) {
            steps.add("&c✘ 找到 " + counts[0] + " 个插件玩家数据文件，但删除失败");
        }
        if (counts[2] > 0) {
            steps.add("&c✘ 有 " + counts[2] + " 个插件玩家数据文件备份/删除失败，详见控制台");
        }
    }

    private int countRemaining(List<UUID> ids, String name, List<File> worldDirs) {
        int remaining = 0;
        // 原版目录只认 UUID，绝不按名字删
        for (File root : worldDirs) {
            for (String sub : new String[]{"playerdata", "players", "advancements", "stats", "statistics"}) {
                remaining += countMatchingFiles(new File(root, sub), ids, name, false);
            }
        }
        // 插件目录是否允许完整玩家名，由 wipe.name-match 决定
        boolean allowName = plugin.getSettings().wipeNameMatch;
        for (File dir : collectPluginPlayerDataDirs()) {
            remaining += countMatchingFiles(dir, ids, name, allowName);
        }
        return remaining;
    }

    private int countMatchingFiles(File dir, List<UUID> ids, String name, boolean allowName) {
        int remaining = 0;
        File[] files = dir.listFiles();
        if (files == null) {
            return 0;
        }
        for (File file : files) {
            if (file.isFile() && matchesPlayerFile(file, ids, name, allowName)) {
                remaining++;
            }
        }
        return remaining;
    }

    /**
     * 删除前备份；备份失败返回 false，调用方会跳过删除，避免不可恢复的误删。
     */
    private boolean backupFile(File file, File backupRoot) {
        if (backupRoot == null) {
            return true;
        }
        try {
            Path root = (plugin == null ? file.getParentFile().toPath() : serverRoot().toPath())
                    .toAbsolutePath().normalize();
            Path source = file.toPath().toAbsolutePath().normalize();
            Path rel;
            try {
                rel = root.relativize(source);
            } catch (Throwable t) {
                rel = source.getFileName();
            }
            Path destRoot = backupRoot.toPath().toAbsolutePath().normalize();
            Path dest = destRoot.resolve(rel).normalize();
            if (!dest.startsWith(destRoot)) {
                dest = destRoot.resolve(source.getFileName());
            }
            Files.createDirectories(dest.getParent());
            Files.copy(source, dest, StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (Throwable t) {
            plugin.getLogger().warning("备份玩家数据文件失败: " + file.getAbsolutePath() + " - " + t.getMessage());
            return false;
        }
    }

    /**
     * 精准模式：只使用“选中的这个玩家”的 UUID。
     * 不再按玩家名去 usercache 猜测其他 UUID，避免同名历史账号被一起删掉。
     */
    private List<UUID> candidateUuids(UUID uuid, String name) {
        List<UUID> ids = new ArrayList<>();
        if (uuid != null) {
            ids.add(uuid);
        }
        return ids;
    }

    private String nameFromUserCache(UUID uuid) {
        if (uuid == null) {
            return null;
        }
        File cache = new File(serverRoot(), "usercache.json");
        if (!cache.isFile()) {
            return null;
        }
        try {
            String text = Files.readString(cache.toPath(), StandardCharsets.UTF_8);
            Matcher matcher = Pattern.compile("\\{[^{}]*\\}").matcher(text);
            while (matcher.find()) {
                String obj = matcher.group();
                if (jsonField(obj, "uuid").equalsIgnoreCase(uuid.toString())) {
                    String name = jsonField(obj, "name");
                    if (!name.isBlank()) {
                        return name;
                    }
                }
            }
        } catch (Throwable t) {
            plugin.getLogger().warning("读取 usercache.json 失败: " + t.getMessage());
        }
        return null;
    }

    /** 清理主记分板中该玩家留下的分数和队伍条目。 */
    private void wipeScoreboard(String name, List<String> steps) {
        if (name == null || name.isEmpty()) {
            return;
        }
        try {
            var board = Bukkit.getScoreboardManager().getMainScoreboard();
            board.resetScores(name);
            for (var team : board.getTeams()) {
                if (team.hasEntry(name)) {
                    team.removeEntry(name);
                }
            }
            steps.add("&a✔ 已清理主记分板中的玩家记录");
        } catch (Throwable t) {
            steps.add("&c✘ 记分板清理失败: " + t.getMessage());
        }
    }

    /** 直接修改 whitelist.json，移除该玩家的 UUID/名称条目；返回是否真的移除了条目。 */
    private boolean removeWhitelistFileEntry(UUID uuid, String name) {
        File file = new File(serverRoot(), "whitelist.json");
        if (!file.isFile()) {
            return false;
        }
        try {
            String text = Files.readString(file.toPath(), StandardCharsets.UTF_8).trim();
            Matcher matcher = Pattern.compile("\\{[^{}]*\\}").matcher(text);
            StringBuilder out = new StringBuilder("[");
            boolean any = false;
            boolean removed = false;
            while (matcher.find()) {
                String object = matcher.group();
                String entryUuid = jsonField(object, "uuid");
                String entryName = jsonField(object, "name");
                if ((uuid != null && entryUuid.equalsIgnoreCase(uuid.toString()))
                        || (name != null && !name.isEmpty() && entryName.equalsIgnoreCase(name))) {
                    removed = true;
                    continue;
                }
                if (any) {
                    out.append(',');
                }
                out.append(object);
                any = true;
            }
            out.append(']');
            if (removed) {
                Files.writeString(file.toPath(), out.toString(), StandardCharsets.UTF_8);
            }
            return removed;
        } catch (Throwable t) {
            plugin.getLogger().warning("清理 whitelist.json 失败: " + t.getMessage());
            return false;
        }
    }

    private String jsonField(String object, String key) {
        Matcher matcher = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*\"([^\"]*)\"",
                Pattern.CASE_INSENSITIVE).matcher(object);
        return matcher.find() ? matcher.group(1) : "";
    }

    // ---------------- 登录插件 ----------------

    private void wipeAuthme(String name, List<String> steps, List<String> commands) {
        if (name == null || name.isEmpty()) {
            steps.add("&7· 玩家名为空，跳过登录插件");
            return;
        }
        Object authMePlugin = Bukkit.getPluginManager().getPlugin("AuthMe");
        if (authMePlugin == null) {
            steps.add("&7· 未安装 AuthMe，跳过登录插件数据");
            return;
        }
        try {
            Class<?> api = Class.forName("fr.xephi.authme.api.v3.AuthMeApi", true,
                    authMePlugin.getClass().getClassLoader());
            Object instance = api.getMethod("getInstance").invoke(null);
            Object result = api.getMethod("unregisterPlayer", String.class).invoke(instance, name);
            if (Boolean.TRUE.equals(result)) {
                steps.add("&a✔ AuthMe 账号已注销（登录数据已删除）");
            } else {
                steps.add("&e· AuthMe 中未找到该账号，可能已删除");
            }
        } catch (Throwable t) {
            commands.add("authme unregister " + name);
            steps.add("&e· 无法调用 AuthMe API，已改用 authme unregister 命令");
        }
    }

    // ---------------- SimpleBot / 其他插件 ----------------

    private void wipeBot(String label, String name, UUID uuid, List<String> folders, boolean scanRoot,
                         List<String> steps, File backupRoot) {
        if (name == null || name.isEmpty()) {
            return;
        }
        List<File> targets = collectBotDirs(folders, scanRoot);
        if (targets.isEmpty()) {
            steps.add("&7· 未找到 " + label + " 数据目录，跳过");
            return;
        }
        if (scanRoot) {
            steps.add("&7· 已扫描 BOT 目录 " + targets.size() + " 个（插件目录 + 服务端根目录）");
        }
        int[] counter = {0};
        for (File dir : targets) {
            scanBotDir(dir, 0, name, uuid, counter, backupRoot);
        }
        if (counter[0] > 0) {
            steps.add("&a✔ 已清理 " + label + " 中该玩家的数据 " + counter[0] + " 项");
        } else {
            steps.add("&7· " + label + " 中没有找到该玩家的数据");
        }
    }

    /**
     * BOT 目录来源：
     * 1. plugins/ 下 config 指定的 SimpleBot 等目录（保持原行为）；
     * 2. 服务端根目录中名称含 bot 的文件夹（EasyBot、SimpleBot、BotData 等）。
     * 根目录扫描只删玩家同名数据文件/ YAML 节点，数据库文件一律跳过，避免把全服绑定库删坏。
     */
    private List<File> collectBotDirs(List<String> folders, boolean scanRoot) {
        LinkedHashSet<File> targets = new LinkedHashSet<>();
        File root = serverRoot();
        File plugins = new File(root, "plugins");
        addBotFolderMatches(plugins, folders, targets);
        if (scanRoot) {
            File[] subs = root.listFiles(File::isDirectory);
            if (subs != null) {
                for (File sub : subs) {
                    String lower = sub.getName().toLowerCase(Locale.ROOT);
                    if (isRootScanIgnored(lower)) {
                        continue;
                    }
                    if (lower.contains("bot") || matchesFolderName(lower, folders)) {
                        targets.add(sub);
                    }
                }
            }
        }
        // 同一目录可能同时命中多种规则，按真实路径去重
        LinkedHashSet<File> unique = new LinkedHashSet<>();
        for (File target : targets) {
            try {
                unique.add(target.getCanonicalFile());
            } catch (Throwable t) {
                unique.add(target.getAbsoluteFile());
            }
        }
        return new ArrayList<>(unique);
    }

    private void addBotFolderMatches(File parent, List<String> folders, Set<File> targets) {
        if (parent == null || folders == null || !parent.isDirectory()) {
            return;
        }
        File[] dirs = parent.listFiles(File::isDirectory);
        if (dirs == null) {
            return;
        }
        for (File dir : dirs) {
            if (matchesFolderName(dir.getName().toLowerCase(Locale.ROOT), folders)) {
                targets.add(dir);
            }
        }
    }

    private static boolean matchesFolderName(String lowerName, List<String> folders) {
        if (folders == null) {
            return false;
        }
        for (String folder : folders) {
            if (folder != null && !folder.isBlank() && lowerName.startsWith(folder.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    private static boolean isRootScanIgnored(String lowerName) {
        return lowerName.startsWith(".") || lowerName.equals("plugins")
                || lowerName.equals("world") || lowerName.equals("world_nether") || lowerName.equals("world_the_end")
                || lowerName.equals("logs") || lowerName.equals("crash-reports") || lowerName.equals("libraries")
                || lowerName.equals("versions") || lowerName.equals("cache") || lowerName.equals("backup")
                || lowerName.equals("backups") || lowerName.equals("jre") || lowerName.equals("runtime");
    }

    private static final java.util.Set<String> BLOCKED_NAMES = java.util.Set.of(
            "config", "settings", "data", "messages", "cache", "plugin", "storage", "database", "main", "default",
            "bot", "bots", "player", "players", "user", "users", "bans", "whitelist", "ops", "usercache",
            "server", "bukkit", "spigot", "paper", "start", "stop", "run");

    private void scanBotDir(File dir, int depth, String name, UUID uuid, int[] counter, File backupRoot) {
        if (depth > 6 || dir == null || !dir.isDirectory()) {
            return;
        }
        File[] files = dir.listFiles();
        if (files == null) {
            return;
        }
        String id = uuid == null ? "" : uuid.toString();
        String idPlain = id.replace("-", "");
        for (File file : files) {
            if (file.isDirectory()) {
                if (!isBotSubdirIgnored(file.getName().toLowerCase(Locale.ROOT))) {
                    scanBotDir(file, depth + 1, name, uuid, counter, backupRoot);
                }
                continue;
            }
            if (isDatabaseFile(file)) {
                continue; // SQLite/H2 绑定库不按文件名删，避免整库损坏
            }
            String base = baseName(file.getName());
            boolean nameMatch = base.equalsIgnoreCase(name) || base.equalsIgnoreCase(id) || base.equalsIgnoreCase(idPlain);
            if (nameMatch && !BLOCKED_NAMES.contains(base.toLowerCase(Locale.ROOT)) && isBotDataFile(file)) {
                if (!backupFile(file, backupRoot)) {
                    plugin.getLogger().warning("BOT 数据备份失败，已跳过删除: " + file.getAbsolutePath());
                    continue;
                }
                try {
                    if (file.delete()) {
                        counter[0]++;
                    }
                } catch (Throwable ignored) {
                }
                continue;
            }
            if (isYaml(file)) {
                removeYamlKeyIfPresent(file, name, counter, backupRoot);
            }
        }
    }

    private static boolean isBotSubdirIgnored(String lowerName) {
        return lowerName.equals(".git") || lowerName.equals("node_modules") || lowerName.equals("logs")
                || lowerName.equals("cache") || lowerName.equals("backup") || lowerName.equals("backups")
                || lowerName.equals("jre") || lowerName.equals("runtime") || lowerName.equals("libraries")
                || lowerName.equals("lib") || lowerName.equals("drivers") || lowerName.equals("temp")
                || lowerName.equals("tmp");
    }

    private static boolean isDatabaseFile(File file) {
        String lower = file.getName().toLowerCase(Locale.ROOT);
        return lower.endsWith(".db") || lower.endsWith(".sqlite") || lower.endsWith(".sqlite3")
                || lower.endsWith(".mv.db") || lower.endsWith(".h2.db") || lower.endsWith(".db-wal")
                || lower.endsWith(".db-shm") || lower.endsWith(".db-journal")
                || lower.endsWith(".sqlite-wal") || lower.endsWith(".sqlite-shm") || lower.endsWith(".sqlite-journal")
                || lower.endsWith(".mdb") || lower.endsWith(".ldb");
    }

    private static boolean isBotDataFile(File file) {
        String lower = file.getName().toLowerCase(Locale.ROOT);
        return lower.endsWith(".yml") || lower.endsWith(".yaml") || lower.endsWith(".json")
                || lower.endsWith(".dat") || lower.endsWith(".txt") || lower.endsWith(".properties")
                || lower.endsWith(".toml") || lower.endsWith(".conf") || lower.endsWith(".cfg");
    }

    private void removeYamlKeyIfPresent(File file, String name, int[] counter, File backupRoot) {
        if (file.length() > 4_000_000L) {
            return;
        }
        try {
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
            boolean changed = false;
            for (String key : new String[]{name, "bots." + name, "players." + name, "data." + name,
                    "bot." + name, "bind." + name, "binds." + name, "binding." + name,
                    "bindings." + name, "link." + name, "links." + name, "users." + name}) {
                if (yaml.contains(key)) {
                    yaml.set(key, null);
                    changed = true;
                }
            }
            if (changed) {
                if (!backupFile(file, backupRoot)) {
                    plugin.getLogger().warning("BOT 配置备份失败，已跳过修改: " + file.getAbsolutePath());
                    return;
                }
                yaml.save(file);
                counter[0]++;
            }
        } catch (Throwable ignored) {
        }
    }

    // ---------------- BOT SQLite 数据库（精确删行，默认关闭） ----------------

    private void wipeBotDatabases(Settings s, String name, UUID uuid, List<String> steps, File backupRoot) {
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (Throwable t) {
            steps.add("&c✘ 未找到 SQLite 驱动，已跳过 BOT 数据库清理");
            plugin.getLogger().warning("BOT 数据库清理缺少 SQLite JDBC 驱动: " + t.getMessage());
            return;
        }
        List<File> databases = collectBotDatabaseFiles(s);
        if (databases.isEmpty()) {
            steps.add("&7· 未发现 BOT 的 SQLite 数据库，跳过数据库清理");
            return;
        }
        int deleted = 0;
        for (File db : databases) {
            String rel = relativePath(db);
            if (!isSqliteHeader(db)) {
                steps.add("&7· " + shorten(rel) + " 不是 SQLite（可能是 LiteDB），已跳过");
                continue;
            }
            if (!backupDatabase(db, backupRoot)) {
                steps.add("&c✘ " + shorten(rel) + " 备份失败，已跳过数据库清理");
                continue;
            }
            try (Connection conn = DriverManager.getConnection("jdbc:sqlite:" + db.getAbsolutePath())) {
                conn.setAutoCommit(false);
                try (Statement st = conn.createStatement()) {
                    st.execute("PRAGMA busy_timeout = 3000");
                }
                DbTable table = chooseTable(conn, s, steps, rel);
                if (table == null) {
                    continue;
                }
                int n = deletePlayerRows(conn, table, name, uuid);
                deleted += n;
                if (n > 0) {
                    steps.add("&a✔ " + shorten(rel) + " → 表 " + table.name + "，已删除该玩家 " + n + " 行");
                } else {
                    steps.add("&7· " + shorten(rel) + " → 表 " + table.name + "，未找到该玩家行");
                }
            } catch (SQLException e) {
                steps.add("&c✘ 数据库 " + shorten(rel) + " 清理失败: " + e.getMessage());
                plugin.getLogger().warning("BOT 数据库清理失败 " + db.getAbsolutePath() + ": " + e.getMessage());
            } catch (Throwable t) {
                steps.add("&c✘ 数据库 " + shorten(rel) + " 清理异常: " + t.getMessage());
            }
        }
        if (deleted > 0) {
            steps.add("&a✔ BOT 数据库共精确删除 " + deleted + " 行玩家绑定数据");
        }
    }

    private List<File> collectBotDatabaseFiles(Settings s) {
        List<File> out = new ArrayList<>();
        if (!s.botDbFiles.isEmpty()) {
            for (String pattern : s.botDbFiles) {
                addDatabasePattern(pattern, out);
            }
        } else {
            for (File dir : collectBotDirs(s.simpleBotFolders, s.simpleBotScanRoot)) {
                walkDatabases(dir, 0, out);
            }
        }
        LinkedHashSet<File> unique = new LinkedHashSet<>();
        for (File file : out) {
            try {
                unique.add(file.getCanonicalFile());
            } catch (Throwable t) {
                unique.add(file.getAbsoluteFile());
            }
        }
        return new ArrayList<>(unique);
    }

    private void addDatabasePattern(String pattern, List<File> out) {
        if (pattern == null || pattern.isBlank()) {
            return;
        }
        String normalized = pattern.replace('\\', '/');
        int slash = normalized.lastIndexOf('/');
        String parentPart = slash < 0 ? "" : normalized.substring(0, slash);
        String filePart = slash < 0 ? normalized : normalized.substring(slash + 1);
        File dir = parentPart.isEmpty() ? serverRoot() : new File(serverRoot(), parentPart);
        if (!dir.isDirectory()) {
            return;
        }
        if (!filePart.contains("*") && !filePart.contains("?")) {
            File exact = new File(dir, filePart);
            if (exact.isFile() && isSqliteFile(exact)) {
                out.add(exact);
            }
            return;
        }
        String suffix = filePart.startsWith("*") ? filePart.substring(1) : filePart;
        File[] files = dir.listFiles(File::isFile);
        if (files == null) {
            return;
        }
        for (File file : files) {
            if (isSqliteFile(file) && file.getName().endsWith(suffix)) {
                out.add(file);
            }
        }
    }

    private void walkDatabases(File dir, int depth, List<File> out) {
        if (depth > 5 || dir == null || !dir.isDirectory()) {
            return;
        }
        File[] files = dir.listFiles();
        if (files == null) {
            return;
        }
        for (File file : files) {
            if (file.isDirectory()) {
                if (!isBotSubdirIgnored(file.getName().toLowerCase(Locale.ROOT))
                        && !file.getName().equalsIgnoreCase("wipe-backup")) {
                    walkDatabases(file, depth + 1, out);
                }
            } else if (isSqliteFile(file)) {
                out.add(file);
            }
        }
    }

    private static boolean isSqliteFile(File file) {
        String lower = file.getName().toLowerCase(Locale.ROOT);
        return lower.endsWith(".db") || lower.endsWith(".sqlite") || lower.endsWith(".sqlite3") || lower.endsWith(".db3");
    }

    private static boolean isSqliteHeader(File file) {
        try (FileInputStream in = new FileInputStream(file)) {
            byte[] head = new byte[15];
            int read = in.read(head);
            return read >= 15 && new String(head, StandardCharsets.US_ASCII).equals("SQLite format 3");
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean backupDatabase(File db, File backupRoot) {
        if (!backupFile(db, backupRoot)) {
            return false;
        }
        for (String suffix : new String[]{"-wal", "-shm", "-journal"}) {
            File sidecar = new File(db.getAbsolutePath() + suffix);
            if (sidecar.isFile() && !backupFile(sidecar, backupRoot)) {
                return false;
            }
        }
        return true;
    }

    private DbTable chooseTable(Connection conn, Settings s, List<String> steps, String rel) throws SQLException {
        List<DbTable> tables = readTables(conn);
        if (tables.isEmpty()) {
            steps.add("&7· " + shorten(rel) + " 没有可读数据表，跳过");
            return null;
        }
        DbTable table = null;
        if (s.botDbTable != null && !s.botDbTable.isBlank()) {
            for (DbTable candidate : tables) {
                if (candidate.name.equalsIgnoreCase(s.botDbTable.trim())) {
                    table = candidate;
                    break;
                }
            }
            if (table == null) {
                steps.add("&c✘ " + shorten(rel) + " 中找不到配置的表 " + s.botDbTable
                        + "；可用表: " + tableNames(tables));
                return null;
            }
        } else {
            List<DbTable> candidates = new ArrayList<>();
            for (DbTable candidate : tables) {
                if (findNameColumn(candidate) != null || findUuidColumn(candidate) != null) {
                    candidates.add(candidate);
                }
            }
            if (candidates.size() == 1) {
                table = candidates.get(0);
            } else if (candidates.isEmpty()) {
                steps.add("&7· " + shorten(rel) + " 未自动识别到玩家绑定表；可用表: " + tableNames(tables));
                return null;
            } else {
                steps.add("&7· " + shorten(rel) + " 有多个候选表，未自动删除；候选: " + tableNames(candidates));
                return null;
            }
        }

        String nameColumn = s.botDbPlayerColumn == null ? "" : s.botDbPlayerColumn.trim();
        String uuidColumn = s.botDbUuidColumn == null ? "" : s.botDbUuidColumn.trim();
        if (!nameColumn.isBlank() && findColumn(table, nameColumn) == null) {
            steps.add("&c✘ 表 " + table.name + " 中找不到玩家列 " + nameColumn);
            return null;
        }
        if (!uuidColumn.isBlank() && findColumn(table, uuidColumn) == null) {
            steps.add("&c✘ 表 " + table.name + " 中找不到 UUID 列 " + uuidColumn);
            return null;
        }
        if (nameColumn.isBlank()) {
            nameColumn = findNameColumn(table);
        }
        if (uuidColumn.isBlank()) {
            uuidColumn = findUuidColumn(table);
        }
        if (nameColumn == null && uuidColumn == null) {
            steps.add("&7· 表 " + table.name + " 中没有可用的玩家名列/UUID列，跳过");
            return null;
        }
        table.playerColumn = nameColumn;
        table.uuidColumn = uuidColumn;
        return table;
    }

    private List<DbTable> readTables(Connection conn) throws SQLException {
        List<DbTable> tables = new ArrayList<>();
        DatabaseMetaData meta = conn.getMetaData();
        try (ResultSet rs = meta.getTables(null, null, "%", new String[]{"TABLE"})) {
            while (rs.next()) {
                String name = rs.getString("TABLE_NAME");
                if (name == null || name.toLowerCase(Locale.ROOT).startsWith("sqlite_")) {
                    continue;
                }
                List<String> columns = new ArrayList<>();
                try (ResultSet cols = meta.getColumns(null, null, name, "%")) {
                    while (cols.next()) {
                        String column = cols.getString("COLUMN_NAME");
                        if (column != null) {
                            columns.add(column);
                        }
                    }
                }
                tables.add(new DbTable(name, columns));
            }
        }
        return tables;
    }

    private static String findColumn(DbTable table, String wanted) {
        for (String column : table.columns) {
            if (column.equalsIgnoreCase(wanted)) {
                return column;
            }
        }
        return null;
    }

    private static String findNameColumn(DbTable table) {
        String[] candidates = {"player_name", "playername", "player", "game_name", "gameid",
                "username", "user_name", "name", "account", "qq", "user"};
        for (String candidate : candidates) {
            String column = findColumn(table, candidate);
            if (column != null) {
                return column;
            }
        }
        return null;
    }

    private static String findUuidColumn(DbTable table) {
        String[] candidates = {"player_uuid", "playeruuid", "uuid", "user_uuid", "useruuid",
                "game_uuid", "gameuuid"};
        for (String candidate : candidates) {
            String column = findColumn(table, candidate);
            if (column != null) {
                return column;
            }
        }
        return null;
    }

    private int deletePlayerRows(Connection conn, DbTable table, String name, UUID uuid) throws SQLException {
        List<String> conditions = new ArrayList<>();
        if (table.playerColumn != null && name != null && !name.isBlank()) {
            conditions.add("\"" + table.playerColumn.replace("\"", "\"\"") + "\" COLLATE NOCASE = ?");
        }
        if (table.uuidColumn != null && uuid != null) {
            conditions.add("\"" + table.uuidColumn.replace("\"", "\"\"") + "\" = ?");
        }
        if (conditions.isEmpty()) {
            return 0;
        }
        String sql = "DELETE FROM \"" + table.name.replace("\"", "\"\"") + "\" WHERE "
                + String.join(" OR ", conditions);
        int count = 0;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            int index = 1;
            if (table.playerColumn != null && name != null && !name.isBlank()) {
                ps.setString(index++, name);
            }
            if (table.uuidColumn != null && uuid != null) {
                ps.setString(index, uuid.toString());
            }
            count = ps.executeUpdate();
            conn.commit();
        } catch (SQLException e) {
            conn.rollback();
            throw e;
        }
        return count;
    }

    // ---------------- EasyBot 自动识别 + 精确删行 ----------------

    private void wipeEasyBotAuto(Settings s, String name, UUID uuid, List<String> steps, File backupRoot) {
        List<EasyBotDetector.Info> infos = EasyBotDetector.detect(plugin, s.easyBotPath);
        if (infos.isEmpty()) {
            steps.add("&7· 未发现 EasyBot 安装目录，跳过版本识别");
            return;
        }
        for (EasyBotDetector.Info info : infos) {
            String rel = info.relativePath(serverRoot());
            steps.add("&7· EasyBot: " + shorten(rel)
                    + "，版本 " + info.version + "（" + info.versionSource + "）"
                    + "，数据 " + info.backendSummary());
            if (!s.easyBotAutoDelete) {
                steps.add("&7· EasyBot 自动删库已关闭，本次只识别版本");
                continue;
            }
            if (info.sqliteFiles.isEmpty()) {
                if (!info.liteDbFiles.isEmpty()) {
                    steps.add("&7· EasyBot 使用 LiteDB，已跳过自动删库");
                } else {
                    steps.add("&7· EasyBot 目录内没有可清理的 SQLite 数据库");
                }
                continue;
            }
            for (File db : info.sqliteFiles) {
                wipeEasyBotDatabase(db, name, uuid, steps, backupRoot);
            }
        }
    }

    private void wipeEasyBotDatabase(File db, String name, UUID uuid, List<String> steps, File backupRoot) {
        String rel = relativePath(db);
        if (!isSqliteHeader(db)) {
            steps.add("&7· " + shorten(rel) + " 不是 SQLite，已跳过");
            return;
        }
        if (!backupDatabase(db, backupRoot)) {
            steps.add("&c✘ " + shorten(rel) + " 备份失败，已跳过 EasyBot 数据库清理");
            return;
        }
        try (Connection conn = DriverManager.getConnection("jdbc:sqlite:" + db.getAbsolutePath())) {
            try (Statement st = conn.createStatement()) {
                st.execute("PRAGMA busy_timeout = 5000");
                // EasyBot 的 PlayerSocialAccount / PlayerServerInfo 依赖 Player 外键；
                // 打开外键后删 Player 行，绑定关联行会级联删除。
                st.execute("PRAGMA foreign_keys = ON");
            }
            conn.setAutoCommit(false);
            DbTable table = findTable(conn, "Player");
            if (table == null) {
                // 不能回退到通用选表：EasyBot 的 SocialAccount 也含 Name/Uuid，
                // 误删会清掉全服共享的社交账号，只锁定 Player 表。
                steps.add("&7· " + shorten(rel) + " 未找到 EasyBot 的 Player 表，已跳过");
                return;
            }
            table.playerColumn = findColumn(table, "Name");
            table.uuidColumn = findColumn(table, "Uuid");
            if (table.playerColumn == null) {
                table.playerColumn = findNameColumn(table);
            }
            if (table.uuidColumn == null) {
                table.uuidColumn = findUuidColumn(table);
            }
            int n = deleteEasyBotPlayerRows(conn, table, name, uuid);
            if (n > 0) {
                steps.add("&a✔ " + shorten(rel) + " → 表 " + table.name
                        + "，已删除该玩家 " + n + " 行（绑定关联随外键级联清理）");
            } else {
                steps.add("&7· " + shorten(rel) + " → 表 " + table.name + "，未找到该玩家行");
            }
        } catch (SQLException e) {
            steps.add("&c✘ EasyBot 数据库 " + shorten(rel) + " 清理失败: " + e.getMessage());
            plugin.getLogger().warning("EasyBot 数据库清理失败 " + db.getAbsolutePath() + ": " + e.getMessage());
        } catch (Throwable t) {
            steps.add("&c✘ EasyBot 数据库 " + shorten(rel) + " 清理异常: " + t.getMessage());
        }
    }

    private int deleteEasyBotPlayerRows(Connection conn, DbTable table, String name, UUID uuid) throws SQLException {
        List<String> conditions = new ArrayList<>();
        List<Object> values = new ArrayList<>();
        if (table.playerColumn != null && name != null && !name.isBlank()) {
            conditions.add("\"" + quoteIdentifier(table.playerColumn) + "\" COLLATE NOCASE = ?");
            values.add(name);
        }
        if (table.uuidColumn != null && uuid != null) {
            conditions.add("\"" + quoteIdentifier(table.uuidColumn) + "\" COLLATE NOCASE IN (?, ?)");
            values.add(uuid.toString());
            values.add(uuid.toString().replace("-", ""));
        }
        if (conditions.isEmpty()) {
            return 0;
        }
        String sql = "DELETE FROM \"" + quoteIdentifier(table.name) + "\" WHERE "
                + String.join(" OR ", conditions);
        int count = 0;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < values.size(); i++) {
                ps.setObject(i + 1, values.get(i));
            }
            count = ps.executeUpdate();
            conn.commit();
        } catch (SQLException e) {
            conn.rollback();
            throw e;
        }
        return count;
    }

    private static DbTable findTable(Connection conn, String name) throws SQLException {
        for (DbTable table : readTablesStatic(conn)) {
            if (table.name.equalsIgnoreCase(name)) {
                return table;
            }
        }
        return null;
    }

    private static List<DbTable> readTablesStatic(Connection conn) throws SQLException {
        List<DbTable> tables = new ArrayList<>();
        DatabaseMetaData meta = conn.getMetaData();
        try (ResultSet rs = meta.getTables(null, null, "%", new String[]{"TABLE"})) {
            while (rs.next()) {
                String name = rs.getString("TABLE_NAME");
                if (name == null || name.toLowerCase(Locale.ROOT).startsWith("sqlite_")) {
                    continue;
                }
                List<String> columns = new ArrayList<>();
                try (ResultSet cols = meta.getColumns(null, null, name, "%")) {
                    while (cols.next()) {
                        String column = cols.getString("COLUMN_NAME");
                        if (column != null) {
                            columns.add(column);
                        }
                    }
                }
                tables.add(new DbTable(name, columns));
            }
        }
        return tables;
    }

    private static String quoteIdentifier(String value) {
        return value.replace("\"", "\"\"");
    }

    private static String tableNames(List<DbTable> tables) {
        List<String> names = new ArrayList<>();
        for (DbTable table : tables) {
            names.add(table.name);
        }
        return names.size() > 8 ? String.join(", ", names.subList(0, 8)) + "…" : String.join(", ", names);
    }

    private String relativePath(File file) {
        try {
            return serverRoot().toPath().toAbsolutePath().normalize()
                    .relativize(file.toPath().toAbsolutePath().normalize()).toString().replace('\\', '/');
        } catch (Throwable t) {
            return file.getName();
        }
    }

    private static final class DbTable {
        private final String name;
        private final List<String> columns;
        private String playerColumn;
        private String uuidColumn;

        private DbTable(String name, List<String> columns) {
            this.name = name;
            this.columns = columns;
        }
    }

    private void deleteTemplate(String template, String name, UUID uuid, List<String> steps) {
        File file = resolve(template, name, uuid);
        if (file == null) {
            steps.add("&c✘ 路径无效: " + template);
            return;
        }
        if (file.isFile()) {
            boolean ok;
            try {
                ok = file.delete();
            } catch (Throwable t) {
                ok = false;
            }
            steps.add(ok ? "&a✔ 已删除 " + shorten(template) : "&c✘ 删除失败 " + shorten(template));
        } else {
            steps.add("&7· 未找到 " + shorten(template) + "，跳过");
        }
    }

    private void deleteYamlKey(String template, String name, UUID uuid, List<String> steps) {
        int split = template.indexOf('#');
        if (split <= 0 || split == template.length() - 1) {
            steps.add("&c✘ 配置项格式错误（应为 文件#路径）: " + template);
            return;
        }
        String filePart = template.substring(0, split);
        String pathPart = template.substring(split + 1);
        File file = resolve(filePart, name, uuid);
        if (file == null || !file.isFile()) {
            steps.add("&7· 未找到 " + shorten(filePart) + "，跳过");
            return;
        }
        String keyPath = fill(pathPart, name, uuid);
        try {
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
            if (yaml.contains(keyPath)) {
                yaml.set(keyPath, null);
                yaml.save(file);
                steps.add("&a✔ 已删除配置项 " + keyPath);
            } else {
                steps.add("&7· 配置项不存在: " + keyPath);
            }
        } catch (Throwable t) {
            steps.add("&c✘ 处理配置项失败: " + keyPath + " (" + t.getMessage() + ")");
        }
    }

    private File resolve(String template, String name, UUID uuid) {
        String path = fill(template, name, uuid);
        if (path.isBlank()) {
            return null;
        }
        return new File(serverRoot(), path);
    }

    private File serverRoot() {
        File parent = plugin.getDataFolder().getParentFile();
        if (parent != null && parent.getParentFile() != null) {
            return parent.getParentFile();
        }
        return Bukkit.getWorldContainer();
    }

    private static String fill(String template, String name, UUID uuid) {
        if (template == null) {
            return "";
        }
        return template
                .replace("{player}", name == null ? "" : name)
                .replace("{uuid}", uuid == null ? "" : uuid.toString());
    }

    private static String baseName(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot < 0 ? fileName : fileName.substring(0, dot);
    }

    private static boolean isYaml(File file) {
        String lower = file.getName().toLowerCase();
        return lower.endsWith(".yml") || lower.endsWith(".yaml");
    }

    private static String shorten(String s) {
        return s.length() > 60 ? s.substring(0, 60) + "…" : s;
    }
}
