package com.padmin.manager;

import com.padmin.PlayerAdminPlugin;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * EasyBot（易栈）安装目录识别。
 *
 * <p>EasyBot 的版本号不一定写在 config 里，可能只存在于程序集元数据或目录名；
 * 数据库默认是 SQLite（EasyBot.db），皮肤缓存才是 LiteDB（.ldb）。
 * 这里只做只读探测，真正删除由 DataWipeManager 负责。</p>
 */
public final class EasyBotDetector {

    private static final Pattern TEXT_VERSION = Pattern.compile(
            "(?i)(?:easybot|版本|version)\\s*[:=#\\-]?\\s*v?([0-9]+(?:\\.[0-9]+){1,3}(?:[-.][A-Za-z0-9]+)?)");
    private static final Pattern ANY_VERSION = Pattern.compile(
            "(?<![0-9])([0-9]+\\.[0-9]+\\.[0-9]+(?:-[A-Za-z0-9.]+)?)(?![0-9])");

    private EasyBotDetector() {
    }

    public static final class Info {
        public final File directory;
        public final String version;
        public final String versionSource;
        public final List<File> sqliteFiles;
        public final List<File> liteDbFiles;

        private Info(File directory, String version, String versionSource,
                     List<File> sqliteFiles, List<File> liteDbFiles) {
            this.directory = directory;
            this.version = version;
            this.versionSource = versionSource;
            this.sqliteFiles = sqliteFiles;
            this.liteDbFiles = liteDbFiles;
        }

        public String backendSummary() {
            List<String> parts = new ArrayList<>();
            if (!sqliteFiles.isEmpty()) {
                parts.add("SQLite " + sqliteFiles.size() + " 个");
            }
            if (!liteDbFiles.isEmpty()) {
                parts.add("LiteDB " + liteDbFiles.size() + " 个（跳过）");
            }
            return parts.isEmpty() ? "未发现数据库" : String.join(" / ", parts);
        }

        public String relativePath(File root) {
            try {
                String path = root.toPath().relativize(directory.toPath()).toString();
                return path.replace(File.separatorChar, '/');
            } catch (Throwable ignored) {
                return directory.getAbsolutePath();
            }
        }
    }

    public static List<Info> detect(PlayerAdminPlugin plugin, String configuredPath) {
        return detect(serverRoot(plugin), configuredPath);
    }

    static List<Info> detect(File root, String configuredPath) {
        Set<File> directories = new LinkedHashSet<>();
        String path = configuredPath == null ? "" : configuredPath.trim();
        if (!path.isEmpty()) {
            File configured = new File(path);
            if (!configured.isAbsolute()) {
                configured = new File(root, path);
            }
            if (configured.isFile()) {
                configured = configured.getParentFile();
            }
            if (configured != null && configured.isDirectory()) {
                directories.add(configured);
            }
        }

        File[] rootChildren = root.listFiles();
        if (rootChildren != null) {
            for (File child : rootChildren) {
                if (child.isDirectory() && looksLikeEasyBot(child.getName())) {
                    directories.add(child);
                }
            }
        }

        File plugins = new File(root, "plugins");
        File[] pluginChildren = plugins.listFiles();
        if (pluginChildren != null) {
            for (File child : pluginChildren) {
                if (child.isDirectory() && looksLikeEasyBot(child.getName())) {
                    directories.add(child);
                }
            }
        }

        List<Info> result = new ArrayList<>();
        for (File dir : directories) {
            if (!dir.isDirectory()) {
                continue;
            }
            String versionData = detectVersion(dir, root);
            String[] version = versionData.split("\\|", 2);
            List<File> sqlite = new ArrayList<>();
            List<File> lite = new ArrayList<>();
            collectDatabases(dir, sqlite, lite);
            result.add(new Info(dir, version[0], version.length > 1 ? version[1] : "未知",
                    sqlite, lite));
        }
        result.sort(Comparator.comparing(info -> info.directory.getAbsolutePath()));
        return result;
    }

    private static File serverRoot(PlayerAdminPlugin plugin) {
        File dataFolder = plugin.getDataFolder();
        File parent = dataFolder == null ? null : dataFolder.getParentFile();
        File root = parent == null ? null : parent.getParentFile();
        if (root != null && root.isDirectory()) {
            return root;
        }
        return plugin.getServer().getWorldContainer();
    }

    private static boolean looksLikeEasyBot(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        return lower.contains("easybot") || lower.contains("easy-bot");
    }

    /** 返回 "版本|来源"；识别不到时返回 "未知|未识别"。 */
    private static String detectVersion(File dir) {
        return detectVersion(dir, null);
    }

    private static String detectVersion(File dir, File root) {
        // 1. 目录名里带版本，例如 EasyBot-2.3.0-dev.1
        Matcher dirMatcher = ANY_VERSION.matcher(dir.getName());
        if (dirMatcher.find()) {
            return dirMatcher.group(1) + "|目录名";
        }

        // 1.1 解压到带版本的外层目录，例如 easybot-2.3.0-dev.1/easybot
        File parent = dir.getParentFile();
        if (parent != null) {
            Matcher parentMatcher = ANY_VERSION.matcher(parent.getName());
            if (parentMatcher.find()) {
                return parentMatcher.group(1) + "|上级目录名";
            }
        }

        // 2. 同目录旁的发行压缩包名，例如 easybot-dev-linux-x64-2.3.0-dev.1.zip
        String archiveVersion = versionFromSiblingArchives(dir);
        if (archiveVersion != null) {
            return archiveVersion + "|发行包名";
        }
        if (root != null) {
            String rootArchive = versionFromArchives(root);
            if (rootArchive != null) {
                return rootArchive + "|服务器根目录发行包名";
            }
        }

        // 3. version 文件
        for (String name : List.of("version", "version.txt", "VERSION", "VERSION.txt",
                "appdata/version", "data/version")) {
            File file = new File(dir, name);
            if (!file.isFile() || file.length() > 512 * 1024L) {
                continue;
            }
            String text = readText(file, 512 * 1024L);
            Matcher matcher = TEXT_VERSION.matcher(text);
            if (matcher.find()) {
                return matcher.group(1) + "|" + name;
            }
        }

        // 4. 小型文本配置 / 日志里的显式版本
        for (String name : List.of("config.json", "config.yml", "config.yaml",
                "appsettings.json", "logs/latest.log")) {
            File file = new File(dir, name);
            if (!file.isFile() || file.length() > 1024 * 1024L) {
                continue;
            }
            String text = readText(file, 1024 * 1024L);
            Matcher matcher = TEXT_VERSION.matcher(text);
            if (matcher.find()) {
                return matcher.group(1) + "|" + name;
            }
        }

        return "未知|未识别";
    }

    private static String versionFromSiblingArchives(File dir) {
        return versionFromArchives(dir.getParentFile());
    }

    private static String versionFromArchives(File folder) {
        File[] siblings = folder == null ? null : folder.listFiles(File::isFile);
        if (siblings == null) {
            return null;
        }
        File newest = null;
        String newestVersion = null;
        for (File sibling : siblings) {
            String name = sibling.getName().toLowerCase(Locale.ROOT);
            if (!name.contains("easybot") || !(name.endsWith(".zip") || name.endsWith(".jar")
                    || name.endsWith(".tar.gz") || name.endsWith(".tgz"))) {
                continue;
            }
            Matcher matcher = ANY_VERSION.matcher(sibling.getName()
                    .replaceAll("(?i)\\.(zip|jar|tar\\.gz|tgz)$", ""));
            if (!matcher.find()) {
                continue;
            }
            if (newest == null || sibling.lastModified() > newest.lastModified()) {
                newest = sibling;
                newestVersion = matcher.group(1);
            }
        }
        return newestVersion;
    }

    private static void collectDatabases(File dir, List<File> sqlite, List<File> lite) {
        ArrayDeque<FileDepth> queue = new ArrayDeque<>();
        queue.add(new FileDepth(dir, 0));
        int visited = 0;
        while (!queue.isEmpty() && visited < 600) {
            FileDepth current = queue.removeFirst();
            File[] files = current.file.listFiles();
            if (files == null) {
                continue;
            }
            for (File file : files) {
                if (file.isDirectory()) {
                    if (current.depth < 4 && !skipDirectory(file.getName())) {
                        queue.addLast(new FileDepth(file, current.depth + 1));
                    }
                    continue;
                }
                visited++;
                String name = file.getName().toLowerCase(Locale.ROOT);
                if (!name.endsWith(".db") && !name.endsWith(".sqlite")
                        && !name.endsWith(".sqlite3") && !name.endsWith(".ldb")) {
                    continue;
                }
                // 备份库 / 测试库不当作主库处理，避免误删人工复制的副本
                if (name.contains("test") || name.contains("backup") || name.contains("bak")
                        || name.contains("copy") || name.contains("old")) {
                    continue;
                }
                if (isSqlite(file)) {
                    sqlite.add(file);
                } else if (isLiteDb(file)) {
                    lite.add(file);
                }
            }
        }
        sqlite.sort(Comparator.comparing(File::getAbsolutePath));
        lite.sort(Comparator.comparing(File::getAbsolutePath));
    }

    private static boolean skipDirectory(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        return lower.equals("logs") || lower.equals("cache") || lower.equals("backup")
                || lower.equals("backups") || lower.equals("wipe-backup")
                || lower.equals(".git") || lower.equals("node_modules")
                || lower.equals("temp") || lower.equals("tmp");
    }

    private static String readText(File file, long limit) {
        try {
            byte[] bytes = Files.readAllBytes(file.toPath());
            int length = (int) Math.min(bytes.length, limit);
            return new String(bytes, 0, length, StandardCharsets.UTF_8);
        } catch (IOException ignored) {
            return "";
        }
    }

    public static boolean isSqlite(File file) {
        if (file == null || !file.isFile() || file.length() < 16) {
            return false;
        }
        try (RandomAccessFile raf = new RandomAccessFile(file, "r")) {
            byte[] header = new byte[16];
            raf.readFully(header);
            return header[0] == 'S' && header[1] == 'Q' && header[2] == 'L'
                    && header[3] == 'i' && header[4] == 't' && header[5] == 'e';
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean isLiteDb(File file) {
        if (file == null || !file.isFile() || file.length() < 20) {
            return false;
        }
        try (RandomAccessFile raf = new RandomAccessFile(file, "r")) {
            byte[] header = new byte[64];
            raf.readFully(header);
            String text = new String(header, StandardCharsets.ISO_8859_1);
            return text.contains("** This is a LiteDB file **");
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static final class FileDepth {
        private final File file;
        private final int depth;

        private FileDepth(File file, int depth) {
            this.file = file;
            this.depth = depth;
        }
    }
}
