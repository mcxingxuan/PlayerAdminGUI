package com.padmin.api;

import com.padmin.PlayerAdminPlugin;
import com.padmin.data.EventRecord;
import com.padmin.data.PlayerProfileData;
import com.padmin.manager.PunishManager;
import com.padmin.util.Sched;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 给网页管理端和外部 HTTP 客户端用的接口。
 * 只依赖 JDK 自带的 com.sun.net.httpserver，不需要任何第三方库。
 * 默认只监听 127.0.0.1，必须带令牌访问。
 */
public class ApiServer {

    private final PlayerAdminPlugin plugin;
    private HttpServer server;
    private ExecutorService apiPool;
    private volatile boolean running;
    private volatile String webHost = "127.0.0.1";
    private volatile int webPort;
    private volatile int propertyMaxPlayers = -1;
    private volatile long propertyMaxMtime = -1L;
    private byte[] indexHtml;

    public ApiServer(PlayerAdminPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        if (!plugin.getSettings().apiEnabled) {
            return;
        }
        String token = plugin.getSettings().apiToken;
        if (token == null || token.isBlank()) {
            // 兜底：配置读取异常或运行中清空令牌时，重新生成一次
            token = plugin.ensureWebToken();
            if (!token.isBlank()) {
                plugin.reloadPlugin();
                plugin.getLogger().info("网页管理令牌: " + token);
            }
        }
        if (token == null || token.isBlank()) {
            plugin.getLogger().warning("网页管理端未启动：api.token 为空。");
            return;
        }
        int port = plugin.getSettings().apiPort;
        String bind = plugin.getSettings().apiBind;
        if (bind == null || bind.isBlank()) {
            bind = "127.0.0.1";
        }
        try {
            server = HttpServer.create(new InetSocketAddress(bind, port), 0);
            apiPool = Executors.newFixedThreadPool(4, r -> {
                Thread t = new Thread(r, "PlayerAdmin-API");
                t.setDaemon(true);
                return t;
            });
            server.setExecutor(apiPool);
            server.createContext("/api/", this::handle);
            server.createContext("/", this::handleStatic);
            server.start();
            running = true;
            boolean wildcard = "0.0.0.0".equals(bind);
            String host = wildcard ? detectHost() : bind;
            webHost = host;
            webPort = port;
            plugin.getLogger().info("网页管理端已启动: http://" + host + ":" + port + "/");
            plugin.getLogger().info("接口地址: http://" + host + ":" + port + "/api/ （请求需带令牌）");
            if (wildcard) {
                plugin.getLogger().info("已监听所有网卡，请在防火墙放行端口 " + port + "，并妥善保管令牌。");
            }
        } catch (Throwable t) {
            if (apiPool != null) {
                apiPool.shutdownNow();
                apiPool = null;
            }
            plugin.getLogger().warning("网页管理端接口启动失败: " + t.getMessage());
        }
    }

    public void stop() {
        running = false;
        if (server != null) {
            server.stop(0);
            server = null;
        }
        if (apiPool != null) {
            apiPool.shutdownNow();
            apiPool = null;
        }
    }

    public boolean isRunning() {
        return running;
    }

    /** 网页管理端地址；未启动时按配置回退。 */
    public String url() {
        if (running) {
            return "http://" + webHost + ":" + webPort + "/";
        }
        String bind = plugin.getSettings().apiBind;
        String host = bind == null || bind.isBlank() || "0.0.0.0".equals(bind)
                ? detectHost() : bind;
        return "http://" + host + ":" + plugin.getSettings().apiPort + "/";
    }

    // ---------------- 请求分发 ----------------

    private void handle(HttpExchange ex) throws IOException {
        try {
            ex.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
            ex.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
            ex.getResponseHeaders().add("Access-Control-Allow-Headers", "X-Token, Content-Type");
            if ("OPTIONS".equalsIgnoreCase(ex.getRequestMethod())) {
                ex.sendResponseHeaders(204, -1);
                return;
            }
            String path = ex.getRequestURI().getPath();
            if ("/".equals(path) || "/index.html".equals(path) || "/web".equals(path)
                    || "/web/".equals(path) || "/web/index.html".equals(path)) {
                serveWeb(ex, "web/index.html");
                return;
            }
            if ("/favicon.ico".equals(path)) {
                ex.sendResponseHeaders(204, -1);
                return;
            }
            Map<String, String> q = query(ex.getRequestURI().getRawQuery());
            String action = path.startsWith("/api/") ? path.substring(5) : path.replaceFirst("^/", "");
            // 登录页在拿到令牌前也要能加载语言包
            if ("lang".equalsIgnoreCase(action)) {
                write(ex, 200, languagePack(q));
                return;
            }
            if (!authorized(ex, q)) {
                write(ex, 401, "{\"ok\":false,\"error\":\"无效或缺失令牌\"}");
                return;
            }
            if ("client/download".equalsIgnoreCase(action)) {
                serveClientDownload(ex, q);
                return;
            }
            String body = route(action, q, ex.getRequestMethod());
            write(ex, 200, body);
        } catch (Throwable t) {
            plugin.getLogger().warning("API 处理失败 " + ex.getRequestURI() + ": " + t);
            try {
                write(ex, 500, "{\"ok\":false,\"error\":" + Json.str(String.valueOf(t.getMessage())) + "}");
            } catch (IOException ignored) {
            }
        } finally {
            ex.close();
        }
    }

    // ---------------- 客户端下载 ----------------

    private static final String CLIENT_WINDOWS = "PlayerAdminGUI-Client-1.3.0.exe";
    private static final String CLIENT_ANDROID = "PlayerAdminGUI-Android-1.3.0.apk";

    private String clientInfo() {
        return "{\"ok\":true,\"enabled\":" + plugin.getSettings().clientDownloadEnabled
                + ",\"windows\":" + clientEntry("windows", CLIENT_WINDOWS)
                + ",\"android\":" + clientEntry("android", CLIENT_ANDROID)
                + ",\"note\":\"客户端已内置在 jar 中，首次打开下载窗口时自动解压\"}";
    }

    private String clientEntry(String platform, String fallbackName) {
        File file = clientFile(platform);
        if (file != null && file.isFile()) {
            return "{\"available\":true,\"filename\":" + Json.str(file.getName())
                    + ",\"size\":" + file.length()
                    + ",\"modified\":" + file.lastModified() + "}";
        }
        return "{\"available\":false,\"filename\":" + Json.str(fallbackName) + ",\"size\":0}";
    }

    /** 客户端只从插件数据目录 / clients 或 jar 内置资源读取，不接受任意路径。 */
    private File clientFile(String platform) {
        String filename;
        if ("windows".equalsIgnoreCase(platform)) filename = CLIENT_WINDOWS;
        else if ("android".equalsIgnoreCase(platform)) filename = CLIENT_ANDROID;
        else return null;
        File data = plugin.getDataFolder();
        List<File> candidates = new ArrayList<>();
        candidates.add(new File(data, "clients/" + filename));
        candidates.add(new File(data, "客户端/" + filename));
        candidates.add(new File(data, filename));
        File pluginsDir = data.getParentFile();
        if (pluginsDir != null) {
            candidates.add(new File(pluginsDir, "clients/" + filename));
            candidates.add(new File(pluginsDir, "客户端/" + filename));
            File serverRoot = pluginsDir.getParentFile();
            if (serverRoot != null) candidates.add(new File(serverRoot, "clients/" + filename));
        }
        for (File file : candidates) {
            if (file.isFile()) return file;
        }
        return extractBundledClient(filename);
    }

    /** 第一次下载时把 jar 内的客户端解压到数据目录，之后直接读本地文件。 */
    private File extractBundledClient(String filename) {
        File dir = new File(plugin.getDataFolder(), "clients");
        File target = new File(dir, filename);
        try (InputStream in = plugin.getResource("clients/" + filename)) {
            if (in == null) return null;
            if (!dir.isDirectory() && !dir.mkdirs()) return null;
            File tmp = new File(dir, filename + ".tmp");
            try (OutputStream out = new java.io.FileOutputStream(tmp)) {
                byte[] buffer = new byte[64 * 1024];
                int read;
                while ((read = in.read(buffer)) >= 0) out.write(buffer, 0, read);
            }
            if (target.exists() && !target.delete()) return target;
            if (!tmp.renameTo(target)) {
                java.nio.file.Files.copy(tmp.toPath(), target.toPath(),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                tmp.delete();
            }
            return target;
        } catch (Throwable t) {
            plugin.getLogger().warning("解压内置客户端失败 " + filename + ": " + t);
            return null;
        }
    }

    private void serveClientDownload(HttpExchange ex, Map<String, String> q) throws IOException {
        if (!"GET".equalsIgnoreCase(ex.getRequestMethod())) {
            write(ex, 405, "{\"ok\":false,\"error\":\"只支持 GET 下载\"}");
            return;
        }
        if (!plugin.getSettings().clientDownloadEnabled) {
            write(ex, 403, "{\"ok\":false,\"error\":\"服务端已关闭客户端下载\"}");
            return;
        }
        String platform = q.getOrDefault("platform", "").trim().toLowerCase(Locale.ROOT);
        File file = clientFile(platform);
        if (file == null || !file.isFile()) {
            write(ex, 404, "{\"ok\":false,\"error\":\"内置客户端缺失，请重新安装插件 jar\"}");
            return;
        }
        long total = file.length();
        long start = 0L;
        long end = total - 1L;
        boolean partial = false;
        String range = ex.getRequestHeaders().getFirst("Range");
        if (range != null && range.startsWith("bytes=") && total > 0) {
            String spec = range.substring(6).split(",", 2)[0].trim();
            String[] parts = spec.split("-", -1);
            try {
                if (parts[0].isEmpty()) {
                    long suffix = Long.parseLong(parts[1]);
                    start = Math.max(0L, total - suffix);
                } else {
                    start = Long.parseLong(parts[0]);
                    if (parts.length > 1 && !parts[1].isEmpty()) end = Math.min(total - 1L, Long.parseLong(parts[1]));
                }
                if (start < 0 || start >= total || start > end) {
                    ex.getResponseHeaders().set("Content-Range", "bytes */" + total);
                    ex.sendResponseHeaders(416, -1);
                    return;
                }
                partial = true;
            } catch (Throwable ignored) {
                start = 0L;
                end = total - 1L;
                partial = false;
            }
        }
        long length = end - start + 1L;
        ex.getResponseHeaders().set("Content-Type", "application/octet-stream");
        ex.getResponseHeaders().set("Content-Disposition", "attachment; filename=\"" + file.getName() + "\"");
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        ex.getResponseHeaders().set("Accept-Ranges", "bytes");
        if (partial) ex.getResponseHeaders().set("Content-Range", "bytes " + start + "-" + end + "/" + total);
        ex.sendResponseHeaders(partial ? 206 : 200, length);
        try (InputStream in = new FileInputStream(file); OutputStream out = ex.getResponseBody()) {
            long skipped = 0L;
            while (skipped < start) {
                long n = in.skip(start - skipped);
                if (n <= 0) break;
                skipped += n;
            }
            byte[] buffer = new byte[64 * 1024];
            long remaining = length;
            while (remaining > 0) {
                int read = in.read(buffer, 0, (int) Math.min(buffer.length, remaining));
                if (read < 0) break;
                out.write(buffer, 0, read);
                remaining -= read;
            }
        }
    }

    private void serveWeb(HttpExchange ex, String resource) throws IOException {
        try (java.io.InputStream in = plugin.getResource(resource)) {
            if (in == null) {
                ex.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
                byte[] msg = "网页管理端资源缺失，请重新安装插件。".getBytes(StandardCharsets.UTF_8);
                ex.sendResponseHeaders(404, msg.length);
                try (OutputStream out = ex.getResponseBody()) {
                    out.write(msg);
                }
                return;
            }
            byte[] body = in.readAllBytes();
            ex.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
            ex.getResponseHeaders().set("Cache-Control", "no-store");
            ex.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
            ex.sendResponseHeaders(200, body.length);
            try (OutputStream out = ex.getResponseBody()) {
                out.write(body);
            }
        }
    }

    private void handleStatic(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        if ("/".equals(path) || "/index.html".equals(path)) {
            if (indexHtml == null) {
                try (InputStream in = plugin.getResource("web/index.html")) {
                    indexHtml = in == null
                            ? "<h1>PlayerAdminGUI</h1><p>缺少 web/index.html 资源</p>".getBytes(StandardCharsets.UTF_8)
                            : in.readAllBytes();
                } catch (Throwable t) {
                    indexHtml = ("<h1>PlayerAdminGUI</h1><p>页面加载失败: " + t.getMessage() + "</p>")
                            .getBytes(StandardCharsets.UTF_8);
                }
            }
            byte[] body = indexHtml;
            ex.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
            ex.getResponseHeaders().set("Cache-Control", "no-cache");
            ex.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
            ex.sendResponseHeaders(200, body.length);
            try (OutputStream out = ex.getResponseBody()) {
                out.write(body);
            }
            return;
        }
        if ("/manifest.webmanifest".equals(path)) {
            serveResource(ex, "web/manifest.webmanifest", "application/manifest+json; charset=utf-8", "no-cache", false);
            return;
        }
        if ("/sw.js".equals(path)) {
            serveResource(ex, "web/sw.js", "application/javascript; charset=utf-8", "no-cache", true);
            return;
        }
        if (path.startsWith("/icons/") && path.indexOf("..") < 0) {
            String file = path.substring("/icons/".length());
            if (file.matches("[A-Za-z0-9._-]+\\.png")) {
                serveResource(ex, "web/icons/" + file, "image/png",
                        "public, max-age=604800", false);
                return;
            }
        }
        if ("/favicon.ico".equals(path)) {
            ex.sendResponseHeaders(204, -1);
            ex.close();
            return;
        }
        byte[] body = "{\"ok\":false,\"error\":\"not found\"}".getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.sendResponseHeaders(404, body.length);
        try (OutputStream out = ex.getResponseBody()) {
            out.write(body);
        }
    }

    private void serveResource(HttpExchange ex, String resource, String contentType,
                               String cacheControl, boolean serviceWorker) throws IOException {
        try (InputStream in = plugin.getResource(resource)) {
            if (in == null) {
                byte[] body = "{\"ok\":false,\"error\":\"not found\"}".getBytes(StandardCharsets.UTF_8);
                ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
                ex.sendResponseHeaders(404, body.length);
                try (OutputStream out = ex.getResponseBody()) {
                    out.write(body);
                }
                return;
            }
            byte[] body = in.readAllBytes();
            ex.getResponseHeaders().set("Content-Type", contentType);
            ex.getResponseHeaders().set("Cache-Control", cacheControl);
            ex.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
            if (serviceWorker) {
                ex.getResponseHeaders().set("Service-Worker-Allowed", "/");
            }
            ex.sendResponseHeaders(200, body.length);
            try (OutputStream out = ex.getResponseBody()) {
                out.write(body);
            }
        }
    }

    /** 自动获取可访问的本机 IPv4，优先局域网地址。 */
    private static String detectHost() {
        try {
            InetAddress local = InetAddress.getLocalHost();
            if (usable(local)) {
                return local.getHostAddress();
            }
        } catch (Throwable ignored) {
        }
        String fallback = null;
        try {
            java.util.Enumeration<NetworkInterface> nets = NetworkInterface.getNetworkInterfaces();
            while (nets != null && nets.hasMoreElements()) {
                NetworkInterface ni = nets.nextElement();
                if (!ni.isUp() || ni.isLoopback()) {
                    continue;
                }
                java.util.Enumeration<InetAddress> addrs = ni.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress addr = addrs.nextElement();
                    if (!(addr instanceof Inet4Address) || !usable(addr)) {
                        continue;
                    }
                    if (addr.isSiteLocalAddress()) {
                        return addr.getHostAddress();
                    }
                    if (fallback == null) {
                        fallback = addr.getHostAddress();
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return fallback != null ? fallback : "127.0.0.1";
    }

    private static boolean usable(InetAddress addr) {
        return addr != null && !addr.isLoopbackAddress() && !addr.isLinkLocalAddress();
    }

    /** 读取服务器根目录 server.properties 的 max-players；文件变化后自动刷新，读不到则用服务端值。 */
    private int maxPlayers() {
        try {
            File file = new File(plugin.getDataFolder().getParentFile().getParentFile(), "server.properties");
            long stamp = file.exists() ? file.lastModified() : 0L;
            if (stamp != propertyMaxMtime) {
                synchronized (this) {
                    if (stamp != propertyMaxMtime) {
                        int value = -1;
                        if (file.exists()) {
                            try (InputStream in = new FileInputStream(file)) {
                                Properties props = new Properties();
                                props.load(in);
                                String text = props.getProperty("max-players", "").trim();
                                if (!text.isEmpty()) {
                                    int parsed = Integer.parseInt(text);
                                    if (parsed >= 0) {
                                        value = parsed;
                                    }
                                }
                            } catch (Throwable ignored) {
                            }
                        }
                        propertyMaxPlayers = value;
                        propertyMaxMtime = stamp;
                    }
                }
            }
            if (propertyMaxPlayers >= 0) {
                return propertyMaxPlayers;
            }
        } catch (Throwable ignored) {
        }
        return Bukkit.getMaxPlayers();
    }

    private String route(String action, Map<String, String> q, String method) throws Exception {
        switch (action.toLowerCase(Locale.ROOT)) {
            case "ping":
                return "{\"ok\":true,\"plugin\":\"PlayerAdminGUI\",\"version\":" + Json.str(plugin.getDescription().getVersion()) + "}";
            case "status":
                return status();
            case "update":
                return plugin.getUpdate() == null ? "{\"ok\":false,\"error\":\"更新检查未初始化\"}"
                        : plugin.getUpdate().json();
            case "update/check":
                return plugin.getUpdate() == null ? "{\"ok\":false,\"error\":\"更新检查未初始化\"}"
                        : plugin.getUpdate().checkNow();
            case "setupdate":
                return setUpdate(q);
            case "client/info":
                return clientInfo();
            case "players":
                return players(q);
            case "player":
                return playerDetail(q);
            case "events":
                return events(q);
            case "bans":
                return bans();
            case "whitelist":
                return whitelist(q, method);
            case "kick":
                return kick(q);
            case "ban":
                return ban(q);
            case "unban":
                return unban(q);
            case "banip":
                return banIp(q);
            case "unbanip":
                return unbanIp(q);
            case "playtime":
                return playtime();
            case "setplaytime":
                return setPlaytime(q);
            case "playertime":
                return playerTime(q, method);
            case "setplayertime":
                return setPlayerTime(q);
            case "setwipe":
                return setWipe(q);
            case "setappearance":
                return setAppearance(q);
            case "wipe":
                return wipe(q);
            case "note":
                return note(q);
            default:
                return "{\"ok\":false,\"error\":\"未知接口: " + Json.esc(action) + "\"}";
        }
    }

    // ---------------- 数据接口 ----------------

    private String status() throws Exception {
        String[] info = main(() -> {
            String version = Bukkit.getVersion();
            String name = Bukkit.getName();
            int online = Bukkit.getOnlinePlayers().size();
            int max = maxPlayers();
            List<String> names = new ArrayList<>();
            for (Player p : Bukkit.getOnlinePlayers()) {
                names.add(p.getName());
            }
            double tps = 20.0;
            try {
                Object result = Bukkit.getServer().getClass().getMethod("getTPS").invoke(Bukkit.getServer());
                if (result instanceof double[] values && values.length > 0) {
                    tps = values[0];
                }
            } catch (Throwable ignored) {
            }
            return new String[]{version, name, String.valueOf(online), String.valueOf(max),
                    String.valueOf(Math.round(tps * 10) / 10.0), String.join("\u0001", names)};
        });
        String[] parts = info[5].split("\u0001", -1);
        StringBuilder online = new StringBuilder("[");
        for (int i = 0; i < parts.length; i++) {
            if (parts[i].isEmpty()) {
                continue;
            }
            if (online.length() > 1) {
                online.append(',');
            }
            online.append(Json.str(parts[i]));
        }
        online.append(']');
        return "{\"ok\":true,\"plugin\":\"PlayerAdminGUI\",\"version\":" + Json.str(plugin.getDescription().getVersion()) + ","
                + "\"serverName\":" + Json.str(plugin.getServer().getName()) + ","
                + "\"bukkit\":" + Json.str(info[1]) + ","
                + "\"minecraft\":" + Json.str(info[0]) + ","
                + "\"online\":" + info[2] + ",\"max\":" + info[3] + ","
                + "\"tps\":" + info[4] + ","
                + "\"recordedPlayers\":" + plugin.getStore().size() + ","
                + "\"bans\":" + (plugin.getPunish().entries().size()
                        + plugin.getPunish().ipEntries().size()) + ","
                + "\"playtimeEnabled\":" + plugin.getPlaytime().isEnabled() + ","
                + "\"playtimeLimit\":" + plugin.getPlaytime().getLimitMinutes() + ","
                + "\"playtimeRest\":" + plugin.getPlaytime().getRestMinutes() + ","
                + "\"wipeVanilla\":" + plugin.getSettings().wipeVanilla + ","
                + "\"wipeNameMatch\":" + plugin.getSettings().wipeNameMatch + ","
                + "\"wipeBackup\":" + plugin.getSettings().wipeBackup + ","
                + "\"wipeOnUnregister\":" + plugin.getSettings().wipeOnUnregister + ","
                + "\"simpleBotAuto\":" + plugin.getSettings().simpleBotAuto + ","
                + "\"simpleBotScanRoot\":" + plugin.getSettings().simpleBotScanRoot + ","
                + "\"botDbEnabled\":" + plugin.getSettings().botDbEnabled + ","
                + "\"botDbTable\":" + Json.str(plugin.getSettings().botDbTable) + ","
                + "\"botDbPlayerColumn\":" + Json.str(plugin.getSettings().botDbPlayerColumn) + ","
                + "\"botDbUuidColumn\":" + Json.str(plugin.getSettings().botDbUuidColumn) + ","
                + "\"easyBotAutoDetect\":" + plugin.getSettings().easyBotAutoDetect + ","
                + "\"easyBotAutoDelete\":" + plugin.getSettings().easyBotAutoDelete + ","
                + "\"easyBotPath\":" + Json.str(plugin.getSettings().easyBotPath) + ","
                + "\"easyBotUnbindCommands\":" + Json.str(String.join(" ; ", plugin.getSettings().easyBotUnbindCommands)) + ","
                + "\"language\":" + Json.str(plugin.getSettings().language) + ","
                + "\"displayName\":" + Json.str(plugin.getSettings().displayName) + ","
                + "\"webAccent\":" + Json.str(plugin.getSettings().webAccent) + ","
                + "\"guiAccent\":" + Json.str(plugin.getSettings().guiAccent) + ","
                + "\"whitelistCount\":" + Bukkit.getWhitelistedPlayers().size() + ","
                + "\"webHost\":" + Json.str(webHost) + ","
                + "\"webPort\":" + webPort + ","
                + "\"webUrl\":" + Json.str("http://" + webHost + ":" + webPort + "/") + ","
                + "\"players\":" + online + ","
                + (plugin.getUpdate() == null ? "\"updateAvailable\":false" : plugin.getUpdate().statusFields()) + "}";
    }

    private String players(Map<String, String> q) throws Exception {
        boolean onlyOnline = "1".equals(q.get("online")) || "true".equalsIgnoreCase(q.get("online"));
        String search = q.getOrDefault("q", "").trim().toLowerCase(Locale.ROOT);
        int limit = intParam(q, "limit", 300, 1, 1000);
        int offset = intParam(q, "offset", 0, 0, 100000);
        List<PlayerProfileData> all = main(() -> new ArrayList<>(plugin.getStore().all()));
        // 补上在线但还没建档的玩家
        Map<UUID, String> online = main(() -> {
            Map<UUID, String> map = new HashMap<>();
            for (Player p : Bukkit.getOnlinePlayers()) {
                map.put(p.getUniqueId(), p.getName());
            }
            return map;
        });
        for (Map.Entry<UUID, String> e : online.entrySet()) {
            boolean exists = false;
            for (PlayerProfileData p : all) {
                if (p.uuid.equals(e.getKey())) {
                    exists = true;
                    break;
                }
            }
            if (!exists) {
                PlayerProfileData created = main(() -> plugin.getStore().getOrCreate(e.getKey(), e.getValue()));
                all.add(created);
            }
        }
        all.sort(Comparator.comparingLong((PlayerProfileData p) -> Math.max(p.lastJoin, p.lastQuit)).reversed()
                .thenComparing(p -> p.displayName().toLowerCase(Locale.ROOT)));
        List<PlayerProfileData> matched = new ArrayList<>();
        List<Boolean> matchedOnline = new ArrayList<>();
        for (PlayerProfileData p : all) {
            boolean isOnline = online.containsKey(p.uuid);
            String name = p.displayName();
            if (onlyOnline && !isOnline) {
                continue;
            }
            if (!search.isEmpty() && !name.toLowerCase(Locale.ROOT).contains(search)
                    && !p.uuid.toString().startsWith(search)) {
                continue;
            }
            matched.add(p);
            matchedOnline.add(isOnline);
        }
        StringBuilder out = new StringBuilder("{\"ok\":true,\"total\":").append(matched.size())
                .append(",\"players\":[");
        int endIndex = Math.min(matched.size(), offset + limit);
        for (int i = offset; i < endIndex; i++) {
            if (i > offset) {
                out.append(',');
            }
            out.append(playerJson(matched.get(i), matchedOnline.get(i)));
        }
        out.append("]}");
        return out.toString();
    }

    private String playerDetail(Map<String, String> q) throws Exception {
        OfflinePlayer target = resolve(q);
        if (target == null) {
            return "{\"ok\":false,\"error\":\"找不到该玩家\"}";
        }
        UUID uuid = target.getUniqueId();
        PlayerProfileData data = plugin.getStore().get(uuid);
        String name = nameOf(uuid, target);
        boolean online = main(() -> Bukkit.getPlayer(uuid) != null);
        PlayerProfileData snapshot = data == null ? null : main(() -> copy(data));
        StringBuilder sb = new StringBuilder("{\"ok\":true,\"player\":{");
        if (snapshot == null) {
            sb.append("\"uuid\":").append(Json.str(uuid.toString()))
                    .append(",\"name\":").append(Json.str(name))
                    .append(",\"online\":").append(online)
                    .append(",\"playtimeSeconds\":0,\"firstJoin\":0,\"lastJoin\":0,\"lastQuit\":0,\"joins\":0,")
                    .append("\"lastIp\":\"\",\"lastPos\":\"\",\"note\":\"\"");
        } else {
            sb.append(playerJsonInner(snapshot, online));
        }
        boolean banned = main(() -> plugin.getPunish().isBanned(uuid, name));
        boolean white = main(() -> Bukkit.getOfflinePlayer(uuid).isWhitelisted());
        boolean op = main(() -> Bukkit.getOfflinePlayer(uuid).isOp());
        sb.append(",\"banned\":").append(banned)
                .append(",\"whitelisted\":").append(white)
                .append(",\"op\":").append(op);
        // 在线附加信息
        String live = main(() -> {
            Player p = Bukkit.getPlayer(uuid);
            if (p == null) {
                return "";
            }
            return ",\"level\":" + p.getLevel() + ",\"health\":" + Math.round(p.getHealth() * 10) / 10.0
                    + ",\"gamemode\":" + Json.str(p.getGameMode().name())
                    + ",\"world\":" + Json.str(p.getWorld().getName())
                    + ",\"ping\":" + p.getPing();
        });
        sb.append(live);
        sb.append(",\"events\":[");
        if (snapshot != null) {
            List<EventRecord> list = new ArrayList<>(snapshot.events);
            int limit = intParam(q, "events", 30, 1, 200);
            for (int i = 0; i < Math.min(limit, list.size()); i++) {
                if (i > 0) {
                    sb.append(',');
                }
                sb.append(eventJson(list.get(i), uuid, name));
            }
        }
        sb.append("]}}");
        return sb.toString();
    }

    private String events(Map<String, String> q) throws Exception {
        int limit = intParam(q, "limit", 50, 1, 300);
        String nameFilter = q.get("name");
        UUID uuidFilter = null;
        if (q.get("uuid") != null && !q.get("uuid").isBlank()) {
            try {
                uuidFilter = UUID.fromString(q.get("uuid"));
            } catch (Throwable ignored) {
            }
        }
        List<PlayerProfileData> all = main(() -> new ArrayList<>(plugin.getStore().all()));
        List<Object[]> rows = new ArrayList<>();
        for (PlayerProfileData p : all) {
            if (uuidFilter != null && !p.uuid.equals(uuidFilter)) {
                continue;
            }
            if (nameFilter != null && !nameFilter.isBlank()
                    && !p.displayName().equalsIgnoreCase(nameFilter)) {
                continue;
            }
            for (EventRecord r : p.events) {
                rows.add(new Object[]{r, p.uuid, p.displayName()});
            }
        }
        rows.sort((a, b) -> Long.compare(((EventRecord) b[0]).time, ((EventRecord) a[0]).time));
        StringBuilder sb = new StringBuilder("{\"ok\":true,\"events\":[");
        for (int i = 0; i < Math.min(limit, rows.size()); i++) {
            if (i > 0) {
                sb.append(',');
            }
            EventRecord r = (EventRecord) rows.get(i)[0];
            sb.append(eventJson(r, (UUID) rows.get(i)[1], (String) rows.get(i)[2]));
        }
        sb.append("]}");
        return sb.toString();
    }

    private String bans() throws Exception {
        List<PunishManager.BanInfo> list = main(() -> plugin.getPunish().entries());
        StringBuilder sb = new StringBuilder("{\"ok\":true,\"bans\":[");
        for (int i = 0; i < list.size(); i++) {
            PunishManager.BanInfo b = list.get(i);
            if (i > 0) {
                sb.append(',');
            }
            sb.append("{\"name\":").append(Json.str(b.displayName()))
                    .append(",\"uuid\":").append(Json.str(b.uuid == null ? "" : b.uuid.toString()))
                    .append(",\"reason\":").append(Json.str(b.reason == null ? "" : b.reason))
                    .append(",\"created\":").append(b.created == null ? 0 : b.created.getTime())
                    .append(",\"expires\":").append(b.expires == null ? 0 : b.expires.getTime())
                    .append('}');
        }
        sb.append("],\"ipBans\":[");
        List<PunishManager.IpBanInfo> ips = main(() -> plugin.getPunish().ipEntries());
        for (int i = 0; i < ips.size(); i++) {
            PunishManager.IpBanInfo b = ips.get(i);
            if (i > 0) {
                sb.append(',');
            }
            sb.append("{\"ip\":").append(Json.str(b.ip))
                    .append(",\"reason\":").append(Json.str(b.reason == null ? "" : b.reason))
                    .append(",\"created\":").append(b.created == null ? 0 : b.created.getTime())
                    .append(",\"expires\":").append(b.expires == null ? 0 : b.expires.getTime())
                    .append('}');
        }
        sb.append("]}");
        return sb.toString();
    }

    private String whitelist(Map<String, String> q, String method) throws Exception {
        if ("GET".equalsIgnoreCase(method) && !q.containsKey("name") && !q.containsKey("uuid")) {
            List<String> names = main(() -> {
                List<String> out = new ArrayList<>();
                for (OfflinePlayer p : Bukkit.getWhitelistedPlayers()) {
                    if (p.getName() != null) {
                        out.add(p.getName());
                    }
                }
                return out;
            });
            StringBuilder sb = new StringBuilder("{\"ok\":true,\"whitelist\":[");
            for (int i = 0; i < names.size(); i++) {
                if (i > 0) {
                    sb.append(',');
                }
                sb.append(Json.str(names.get(i)));
            }
            sb.append("]}");
            return sb.toString();
        }
        OfflinePlayer target = resolve(q);
        if (target == null) {
            return "{\"ok\":false,\"error\":\"找不到该玩家\"}";
        }
        String addRaw = q.get("add");
        if (addRaw == null || addRaw.isBlank()) {
            return "{\"ok\":false,\"error\":\"请指定 add=1（加入）或 add=0（移除）\"}";
        }
        boolean add = !"0".equals(addRaw) && !"false".equalsIgnoreCase(addRaw);
        boolean ok = main(() -> {
            target.setWhitelisted(add);
            return true;
        });
        return "{\"ok\":" + ok + ",\"name\":" + Json.str(nameOf(target.getUniqueId(), target))
                + ",\"whitelisted\":" + add + "}";
    }

    private String kick(Map<String, String> q) throws Exception {
        OfflinePlayer target = resolve(q);
        if (target == null) {
            return "{\"ok\":false,\"error\":\"找不到该玩家\"}";
        }
        String reason = q.getOrDefault("reason", "被管理员踢出");
        boolean ok = main(() -> {
            Player p = Bukkit.getPlayer(target.getUniqueId());
            if (p == null) {
                return false;
            }
            plugin.getPunish().kick(p, reason);
            return true;
        });
        if (!ok) {
            return "{\"ok\":false,\"error\":\"玩家不在线\"}";
        }
        return "{\"ok\":true,\"name\":" + Json.str(nameOf(target.getUniqueId(), target)) + "}";
    }

    private String ban(Map<String, String> q) throws Exception {
        OfflinePlayer target = resolve(q);
        if (target == null) {
            return "{\"ok\":false,\"error\":\"找不到该玩家\"}";
        }
        String reason = q.getOrDefault("reason", "被管理员封禁");
        int days = intParam(q, "days", 0, 0, 36500);
        Date expires = days <= 0 ? null : new Date(System.currentTimeMillis() + days * 86400000L);
        String targetName = nameOf(target.getUniqueId(), target);
        boolean ok = main(() -> plugin.getPunish().ban(target, targetName, reason, expires, true));
        if (!ok) {
            return "{\"ok\":false,\"error\":\"封禁失败，服务器可能不支持该封禁方式\"}";
        }
        return "{\"ok\":true,\"name\":" + Json.str(nameOf(target.getUniqueId(), target))
                + ",\"expires\":" + (expires == null ? 0 : expires.getTime()) + "}";
    }

    private String unban(Map<String, String> q) throws Exception {
        OfflinePlayer target = resolve(q);
        if (target == null) {
            return "{\"ok\":false,\"error\":\"找不到该玩家\"}";
        }
        String targetName = nameOf(target.getUniqueId(), target);
        boolean ok = main(() -> plugin.getPunish().unban(target, targetName));
        return "{\"ok\":" + ok + ",\"name\":" + Json.str(nameOf(target.getUniqueId(), target)) + "}";
    }

    private String banIp(Map<String, String> q) throws Exception {
        String ip = q.getOrDefault("ip", "").trim();
        if (ip.isEmpty() || ip.length() > 64) {
            return "{\"ok\":false,\"error\":\"IP 地址无效\"}";
        }
        String reason = q.getOrDefault("reason", "IP 被管理员封禁");
        int days = intParam(q, "days", 0, 0, 36500);
        Date expires = days <= 0 ? null : new Date(System.currentTimeMillis() + days * 86400000L);
        boolean ok = main(() -> plugin.getPunish().ipBan(ip, reason, expires));
        if (!ok) {
            return "{\"ok\":false,\"error\":\"IP 封禁失败，服务器可能不支持\"}";
        }
        return "{\"ok\":true,\"ip\":" + Json.str(ip)
                + ",\"expires\":" + (expires == null ? 0 : expires.getTime()) + "}";
    }

    private String unbanIp(Map<String, String> q) throws Exception {
        String ip = q.getOrDefault("ip", "").trim();
        if (ip.isEmpty()) {
            return "{\"ok\":false,\"error\":\"IP 地址无效\"}";
        }
        boolean ok = main(() -> plugin.getPunish().ipUnban(ip));
        return "{\"ok\":" + ok + ",\"ip\":" + Json.str(ip) + "}";
    }

    private String playtime() throws Exception {
        List<String> names = new ArrayList<>();
        List<Long> sessions = new ArrayList<>();
        List<Long> rests = new ArrayList<>();
        main(() -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                names.add(p.getName());
                sessions.add(plugin.getPlaytime().sessionSeconds(p.getUniqueId()));
                rests.add(plugin.getPlaytime().restRemainingSeconds(p.getUniqueId()));
            }
            return true;
        });
        StringBuilder sb = new StringBuilder("{\"ok\":true,\"enabled\":")
                .append(plugin.getPlaytime().isEnabled())
                .append(",\"limitMinutes\":").append(plugin.getPlaytime().getLimitMinutes())
                .append(",\"restMinutes\":").append(plugin.getPlaytime().getRestMinutes())
                .append(",\"sessions\":[");
        for (int i = 0; i < names.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append("{\"name\":").append(Json.str(names.get(i)))
                    .append(",\"sessionSeconds\":").append(sessions.get(i))
                    .append(",\"restSeconds\":").append(rests.get(i)).append('}');
        }
        sb.append("]}");
        return sb.toString();
    }

    private String playerTime(Map<String, String> q, String method) throws Exception {
        if (!"GET".equalsIgnoreCase(method)) {
            return "{\"ok\":false,\"error\":\"请使用 GET 查询单个玩家限制\"}";
        }
        OfflinePlayer target = main(() -> resolve(q));
        if (target == null) {
            return "{\"ok\":false,\"error\":\"找不到该玩家\"}";
        }
        UUID uuid = target.getUniqueId();
        String targetName = nameOf(uuid, target);
        PlayerProfileData p = main(() -> plugin.getStore().getOrCreate(uuid, targetName));
        int effectiveLimit = plugin.getPlaytime().limitMinutesFor(uuid);
        int effectiveRest = plugin.getPlaytime().restMinutesFor(uuid);
        boolean online = main(() -> Bukkit.getPlayer(uuid) != null);
        return "{\"ok\":true"
                + ",\"name\":" + Json.str(targetName)
                + ",\"online\":" + online
                + ",\"custom\":" + p.playLimitCustom
                + ",\"limitMinutes\":" + (p.playLimitCustom ? p.playLimitMinutes : plugin.getPlaytime().getLimitMinutes())
                + ",\"restMinutes\":" + (p.playLimitCustom ? p.playRestMinutes : plugin.getPlaytime().getRestMinutes())
                + ",\"effectiveLimit\":" + effectiveLimit
                + ",\"effectiveRest\":" + effectiveRest
                + ",\"globalEnabled\":" + plugin.getPlaytime().isEnabled()
                + ",\"globalLimit\":" + plugin.getPlaytime().getLimitMinutes()
                + ",\"globalRest\":" + plugin.getPlaytime().getRestMinutes()
                + ",\"sessionSeconds\":" + plugin.getPlaytime().sessionSeconds(uuid)
                + ",\"restSeconds\":" + plugin.getPlaytime().restRemainingSeconds(uuid) + "}";
    }

    private String setPlayerTime(Map<String, String> q) throws Exception {
        OfflinePlayer target = main(() -> resolve(q));
        if (target == null) {
            return "{\"ok\":false,\"error\":\"找不到该玩家\"}";
        }
        UUID uuid = target.getUniqueId();
        String targetName = nameOf(uuid, target);
        boolean custom = "1".equals(q.get("custom")) || "true".equalsIgnoreCase(q.get("custom"));
        int limit = intParam(q, "limit", 0, 0, 1440);
        int rest = intParam(q, "rest", 0, 0, 1440);
        main(() -> {
            plugin.getPlaytime().applyPlayer(uuid, targetName, custom, limit, rest);
            return true;
        });
        return "{\"ok\":true,\"name\":" + Json.str(targetName)
                + ",\"custom\":" + custom
                + ",\"limitMinutes\":" + limit
                + ",\"restMinutes\":" + rest + "}";
    }

    private String setPlaytime(Map<String, String> q) throws Exception {
        boolean enabled = "1".equals(q.get("enabled")) || "true".equalsIgnoreCase(q.get("enabled"));
        int limit = intParam(q, "limit", 0, 0, 1440);
        int rest = intParam(q, "rest", 10, 1, 1440);
        plugin.getPlaytime().apply(enabled, limit, rest);
        return "{\"ok\":true,\"enabled\":" + enabled + ",\"limitMinutes\":" + limit
                + ",\"restMinutes\":" + rest + "}";
    }

    private String languagePack(Map<String, String> q) {
        String code = com.padmin.util.Lang.normalize(q.getOrDefault("code", plugin.getSettings().language));
        Map<String, String> map = com.padmin.util.Lang.dictionary(plugin, code);
        StringBuilder sb = new StringBuilder("{\"ok\":true,\"code\":");
        sb.append(Json.str(code)).append(",\"rtl\":").append("ar_sa".equals(code));
        sb.append(",\"map\":{");
        boolean first = true;
        for (Map.Entry<String, String> e : map.entrySet()) {
            if (!first) {
                sb.append(',');
            }
            first = false;
            sb.append(Json.str(e.getKey())).append(':').append(Json.str(e.getValue()));
        }
        sb.append("}}");
        return sb.toString();
    }

    private String setUpdate(Map<String, String> q) throws Exception {
        boolean enabled = q.containsKey("enabled")
                ? ("1".equals(q.get("enabled")) || "true".equalsIgnoreCase(q.get("enabled")))
                : plugin.getConfig().getBoolean("update.enabled", true);
        boolean notifyOps = q.containsKey("notifyOps")
                ? ("1".equals(q.get("notifyOps")) || "true".equalsIgnoreCase(q.get("notifyOps")))
                : plugin.getConfig().getBoolean("update.notify-ops", true);
        main(() -> {
            plugin.getConfig().set("update.enabled", enabled);
            plugin.getConfig().set("update.notify-ops", notifyOps);
            plugin.saveConfig();
            plugin.reloadPlugin();
            return true;
        });
        return "{\"ok\":true,\"enabled\":" + enabled + ",\"notifyOps\":" + notifyOps + "}";
    }

    private String setAppearance(Map<String, String> q) throws Exception {
        String language = com.padmin.util.Lang.normalize(q.getOrDefault("language", plugin.getSettings().language));
        String displayName = q.getOrDefault("displayName", plugin.getSettings().displayName).trim();
        String webAccent = q.getOrDefault("webAccent", plugin.getSettings().webAccent).trim();
        String guiAccent = q.getOrDefault("guiAccent", plugin.getSettings().guiAccent).trim().toLowerCase(Locale.ROOT);

        if (displayName.isEmpty() || displayName.length() > 32) {
            return "{\"ok\":false,\"error\":\"displayName must be 1-32 chars\"}";
        }
        if (!webAccent.matches("#[0-9a-fA-F]{6}")) {
            return "{\"ok\":false,\"error\":\"webAccent must be #RRGGBB\"}";
        }
        if (!List.of("blue", "green", "purple", "gold", "red").contains(guiAccent)) {
            return "{\"ok\":false,\"error\":\"guiAccent must be blue/green/purple/gold/red\"}";
        }
        main(() -> {
            plugin.getConfig().set("appearance.language", language);
            plugin.getConfig().set("appearance.display-name", displayName);
            plugin.getConfig().set("appearance.web-accent", webAccent.toLowerCase(Locale.ROOT));
            plugin.getConfig().set("appearance.gui-accent", guiAccent);
            plugin.saveConfig();
            plugin.reloadPlugin();
            return true;
        });
        return "{\"ok\":true,\"language\":" + Json.str(language) + "}";
    }

    private String setWipe(Map<String, String> q) throws Exception {
        boolean vanilla = q.containsKey("vanilla")
                ? ("1".equals(q.get("vanilla")) || "true".equalsIgnoreCase(q.get("vanilla")))
                : plugin.getSettings().wipeVanilla;
        boolean nameMatch = q.containsKey("nameMatch")
                ? ("1".equals(q.get("nameMatch")) || "true".equalsIgnoreCase(q.get("nameMatch")))
                : plugin.getSettings().wipeNameMatch;
        boolean backup = q.containsKey("backup")
                ? ("1".equals(q.get("backup")) || "true".equalsIgnoreCase(q.get("backup")))
                : plugin.getSettings().wipeBackup;
        boolean wipeOnUnregister = q.containsKey("wipeOnUnregister")
                ? ("1".equals(q.get("wipeOnUnregister")) || "true".equalsIgnoreCase(q.get("wipeOnUnregister")))
                : plugin.getSettings().wipeOnUnregister;
        boolean simpleBotAuto = q.containsKey("simpleBotAuto")
                ? ("1".equals(q.get("simpleBotAuto")) || "true".equalsIgnoreCase(q.get("simpleBotAuto")))
                : plugin.getSettings().simpleBotAuto;
        boolean simpleBotScanRoot = q.containsKey("simpleBotScanRoot")
                ? ("1".equals(q.get("simpleBotScanRoot")) || "true".equalsIgnoreCase(q.get("simpleBotScanRoot")))
                : plugin.getSettings().simpleBotScanRoot;
        boolean botDbEnabled = q.containsKey("botDbEnabled")
                ? ("1".equals(q.get("botDbEnabled")) || "true".equalsIgnoreCase(q.get("botDbEnabled")))
                : plugin.getSettings().botDbEnabled;
        String botDbTable = q.containsKey("botDbTable") ? q.get("botDbTable").trim() : plugin.getSettings().botDbTable;
        String botDbPlayer = q.containsKey("botDbPlayerColumn") ? q.get("botDbPlayerColumn").trim() : plugin.getSettings().botDbPlayerColumn;
        String botDbUuid = q.containsKey("botDbUuidColumn") ? q.get("botDbUuidColumn").trim() : plugin.getSettings().botDbUuidColumn;
        boolean easyBotAutoDelete = q.containsKey("easyBotAutoDelete")
                ? ("1".equals(q.get("easyBotAutoDelete")) || "true".equalsIgnoreCase(q.get("easyBotAutoDelete")))
                : plugin.getSettings().easyBotAutoDelete;
        String easyBotPath = q.containsKey("easyBotPath") ? q.get("easyBotPath").trim() : plugin.getSettings().easyBotPath;
        String easybot = q.getOrDefault("easybotCommand", "").trim();
        List<String> commands = new ArrayList<>();
        if (!easybot.isEmpty() && !"-".equals(easybot)) {
            for (String part : easybot.split("\\s*;\\s*")) {
                if (!part.isBlank()) {
                    commands.add(part.trim());
                }
            }
        }
        main(() -> {
            plugin.getConfig().set("wipe.vanilla-files", vanilla);
            plugin.getConfig().set("wipe.name-match", nameMatch);
            plugin.getConfig().set("wipe.backup", backup);
            plugin.getConfig().set("wipe.on-player-unregister", wipeOnUnregister);
            plugin.getConfig().set("wipe.simplebot.auto", simpleBotAuto);
            plugin.getConfig().set("wipe.simplebot.scan-root", simpleBotScanRoot);
            plugin.getConfig().set("wipe.bot-database.enabled", botDbEnabled);
            plugin.getConfig().set("wipe.bot-database.table", botDbTable);
            plugin.getConfig().set("wipe.bot-database.player-column", botDbPlayer);
            plugin.getConfig().set("wipe.bot-database.uuid-column", botDbUuid);
            plugin.getConfig().set("wipe.easybot.auto-delete", easyBotAutoDelete);
            plugin.getConfig().set("wipe.easybot.path", easyBotPath);
            plugin.getConfig().set("wipe.easybot.unbind-commands", commands);
            plugin.saveConfig();
            plugin.reloadPlugin();
            return true;
        });
        return "{\"ok\":true}";
    }

    private String wipe(Map<String, String> q) throws Exception {
        OfflinePlayer target = resolve(q);
        if (target == null) {
            return "{\"ok\":false,\"error\":\"找不到该玩家\"}";
        }
        String targetName = nameOf(target.getUniqueId(), target);
        String confirm = q.get("confirm");
        if (confirm == null || !confirm.trim().equalsIgnoreCase(targetName)) {
            return "{\"ok\":false,\"error\":\"删除数据需要二次确认：请携带 confirm=玩家名\"}";
        }
        List<String> steps = new ArrayList<>();
        CountDownLatch done = new CountDownLatch(1);
        try {
            main(() -> {
                plugin.getWiper().wipe(target, null, false, result -> {
                    steps.addAll(result);
                    done.countDown();
                });
                return true;
            });
        } catch (Exception e) {
            steps.add("&c✘ 删档启动失败: " + e.getMessage());
            done.countDown();
        }
        if (!done.await(40, TimeUnit.SECONDS)) {
            return "{\"ok\":false,\"error\":\"删档超时，请查看服务器控制台\"}";
        }
        StringBuilder sb = new StringBuilder("{\"ok\":true,\"name\":")
                .append(Json.str(targetName))
                .append(",\"steps\":[");
        for (int i = 0; i < steps.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(Json.str(steps.get(i)));
        }
        sb.append("]}");
        return sb.toString();
    }

    private String note(Map<String, String> q) throws Exception {
        OfflinePlayer target = resolve(q);
        if (target == null) {
            return "{\"ok\":false,\"error\":\"找不到该玩家\"}";
        }
        String note = q.getOrDefault("note", "");
        PlayerProfileData data = plugin.getStore().getOrCreate(target.getUniqueId(),
                nameOf(target.getUniqueId(), target));
        main(() -> {
            data.note = note.length() > 200 ? note.substring(0, 200) : note;
            plugin.getStore().markDirty(data.uuid);
            return true;
        });
        return "{\"ok\":true}";
    }

    // ---------------- 组装 ----------------

    private String playerJson(PlayerProfileData p, boolean online) {
        return "{" + playerJsonInner(p, online) + "}";
    }

    private String playerJsonInner(PlayerProfileData p, boolean online) {
        long playtime = p.playtimeMs;
        if (online) {
            playtime += Math.max(0, System.currentTimeMillis() - Math.max(p.lastJoin, 0));
        }
        return "\"uuid\":" + Json.str(p.uuid.toString())
                + ",\"name\":" + Json.str(p.displayName())
                + ",\"online\":" + online
                + ",\"playtimeSeconds\":" + (playtime / 1000)
                + ",\"firstJoin\":" + p.firstJoin
                + ",\"lastJoin\":" + p.lastJoin
                + ",\"lastQuit\":" + p.lastQuit
                + ",\"joins\":" + p.joins
                + ",\"lastIp\":" + Json.str(p.lastIp)
                + ",\"lastPos\":" + Json.str(p.lastPos)
                + ",\"note\":" + Json.str(p.note)
                + ",\"restUntil\":" + p.restUntil
                + ",\"playLimitCustom\":" + p.playLimitCustom
                + ",\"playLimitMinutes\":" + p.playLimitMinutes
                + ",\"playRestMinutes\":" + p.playRestMinutes
                + ",\"sessionSeconds\":" + (online ? Math.max(0, (System.currentTimeMillis() - Math.max(p.lastJoin, 0)) / 1000) : 0)
                + ",\"restSeconds\":" + plugin.getPlaytime().restRemainingSeconds(p.uuid);
    }

    private String eventJson(EventRecord r, UUID uuid, String name) {
        return "{\"time\":" + r.time + ",\"type\":" + Json.str(r.type)
                + ",\"detail\":" + Json.str(r.detail)
                + ",\"uuid\":" + Json.str(uuid == null ? "" : uuid.toString())
                + ",\"name\":" + Json.str(name) + "}";
    }

    private PlayerProfileData copy(PlayerProfileData src) {
        PlayerProfileData c = new PlayerProfileData(src.uuid, src.name);
        c.firstJoin = src.firstJoin;
        c.lastJoin = src.lastJoin;
        c.lastQuit = src.lastQuit;
        c.playtimeMs = src.playtimeMs;
        c.joins = src.joins;
        c.lastIp = src.lastIp;
        c.lastPos = src.lastPos;
        c.note = src.note;
        c.restUntil = src.restUntil;
        c.playLimitCustom = src.playLimitCustom;
        c.playLimitMinutes = src.playLimitMinutes;
        c.playRestMinutes = src.playRestMinutes;
        c.events.addAll(src.events);
        return c;
    }

    private String nameOf(UUID uuid, OfflinePlayer target) {
        String fromStore = plugin.getStore().nameOf(uuid);
        if (fromStore != null && !fromStore.isEmpty()) {
            return fromStore;
        }
        String name = target.getName();
        return name == null ? "" : name;
    }

    // ---------------- 工具 ----------------

    private OfflinePlayer resolve(Map<String, String> q) {
        String uuidRaw = q.get("uuid");
        if (uuidRaw != null && !uuidRaw.isBlank()) {
            try {
                return Bukkit.getOfflinePlayer(UUID.fromString(uuidRaw));
            } catch (Throwable ignored) {
                return null;
            }
        }
        String name = q.get("name");
        if (name == null || name.isBlank()) {
            return null;
        }
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) {
            return online;
        }
        PlayerProfileData data = plugin.getStore().getByName(name);
        if (data != null) {
            return Bukkit.getOfflinePlayer(data.uuid);
        }
        if (!name.matches("[A-Za-z0-9_]{1,16}")) {
            return null;
        }
        try {
            return Bukkit.getOfflinePlayer(name);
        } catch (Throwable t) {
            return null;
        }
    }

    private boolean authorized(HttpExchange ex, Map<String, String> q) {
        String token = plugin.getSettings().apiToken;
        String given = ex.getRequestHeaders().getFirst("X-Token");
        if (given == null || given.isBlank()) {
            given = q.get("token");
        }
        if (given == null) {
            return false;
        }
        return MessageDigest.isEqual(given.getBytes(StandardCharsets.UTF_8),
                token.getBytes(StandardCharsets.UTF_8));
    }

    private Map<String, String> query(String raw) {
        Map<String, String> map = new LinkedHashMap<>();
        if (raw == null || raw.isEmpty()) {
            return map;
        }
        for (String pair : raw.split("&")) {
            int idx = pair.indexOf('=');
            String key = idx < 0 ? pair : pair.substring(0, idx);
            String value = idx < 0 ? "" : pair.substring(idx + 1);
            try {
                map.put(URLDecoder.decode(key, StandardCharsets.UTF_8),
                        URLDecoder.decode(value, StandardCharsets.UTF_8));
            } catch (Throwable ignored) {
            }
        }
        return map;
    }

    private int intParam(Map<String, String> q, String key, int def, int min, int max) {
        try {
            String raw = q.get(key);
            if (raw == null || raw.isBlank()) {
                return def;
            }
            int v = (int) Double.parseDouble(raw);
            return Math.max(min, Math.min(max, v));
        } catch (Throwable t) {
            return def;
        }
    }

    private <T> T main(Callable<T> callable) throws Exception {
        if (Bukkit.isPrimaryThread()) {
            return callable.call();
        }
        AtomicReference<T> result = new AtomicReference<>();
        AtomicReference<Throwable> error = new AtomicReference<>();
        CountDownLatch latch = new CountDownLatch(1);
        Sched.global(() -> {
            try {
                result.set(callable.call());
            } catch (Throwable t) {
                error.set(t);
            } finally {
                latch.countDown();
            }
        });
        if (!latch.await(15, TimeUnit.SECONDS)) {
            throw new IllegalStateException("等待服务器主线程超时");
        }
        if (error.get() != null) {
            throw new RuntimeException(error.get());
        }
        return result.get();
    }

    private void write(HttpExchange ex, int code, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.sendResponseHeaders(code, bytes.length);
        try (OutputStream out = ex.getResponseBody()) {
            out.write(bytes);
        }
    }
}
