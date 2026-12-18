package com.padmin.manager;

import com.padmin.PlayerAdminPlugin;
import com.padmin.util.Sched;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 更新检查：定时读取仓库里的 pom.xml / plugin.yml 版本号，和服务端当前版本比较。
 * - 只发起普通 HTTP GET，不下载、不执行任何远程文件
 * - 全部在独立守护线程里跑，不占用主线程；通知玩家时才切回主线程
 * - 仓库不可达、返回 HTML、版本号解析失败都会静默跳过，换下一个源
 */
public class UpdateChecker implements Listener {

    private static final Pattern POM_VERSION = Pattern.compile("<version>([^<}{]+)</version>");
    private static final Pattern YML_VERSION = Pattern.compile("^\\s*version:\\s*['\"]?([0-9][0-9A-Za-z._-]*)");
    private static final int MAX_BYTES = 512 * 1024;

    private final PlayerAdminPlugin plugin;
    private final Set<String> notified = ConcurrentHashMap.newKeySet();

    private volatile boolean running;
    private volatile boolean enabled;
    private Thread worker;
    private volatile String latest = "";
    private volatile String source = "";      // 命中的原始来源地址（raw），只用于日志与排查
    private volatile String sourcePage = ""; // 映射后的仓库主页，网页「查看」用
    private volatile long checkedAt;
    private volatile String error = "";

    public UpdateChecker(PlayerAdminPlugin plugin) {
        this.plugin = plugin;
    }

    /** 按当前配置（重新）启动检查线程。 */
    public void restart() {
        stop();
        this.enabled = plugin.getConfig().getBoolean("update.enabled", true);
        if (!enabled) {
            latest = "";
            source = "";
            sourcePage = "";
            error = "";
            return;
        }
        running = true;
        worker = new Thread(this::loop, "PlayerAdminGUI-UpdateCheck");
        worker.setDaemon(true);
        worker.start();
    }

    public void stop() {
        running = false;
        Thread t = worker;
        worker = null;
        if (t != null) {
            t.interrupt();
        }
    }

    private void loop() {
        // 启动后先等一会儿，别和插件初始化抢资源
        if (sleep(30_000L)) {
            return;
        }
        while (running) {
            try {
                checkOnce();
            } catch (Throwable ignored) {
            }
            long minutes = Math.max(5, plugin.getConfig().getLong("update.interval-minutes", 360L));
            if (sleep(minutes * 60_000L)) {
                return;
            }
        }
    }

    /** true = 已被要求停止 */
    private boolean sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return true;
        }
        return !running;
    }

    private void checkOnce() {
        List<String> sources = new ArrayList<>(plugin.getConfig().getStringList("update.sources"));
        if (sources.isEmpty()) {
            sources.add("https://raw.githubusercontent.com/mcxingxuan/PlayerAdminGUI/main/pom.xml");
        }
        String best = "";
        String bestSource = "";
        String lastError = "";
        for (String raw : sources) {
            if (!running) {
                return;
            }
            String url = raw == null ? "" : raw.trim();
            if (url.isEmpty()) {
                continue;
            }
            try {
                String body = fetch(url);
                String version = parseVersion(body);
                if (version.isEmpty()) {
                    lastError = "未在内容中找到版本号";
                    continue;
                }
                if (best.isEmpty() || compare(version, best) > 0) {
                    best = version;
                    bestSource = url;
                }
            } catch (Throwable t) {
                lastError = t.getClass().getSimpleName() + (t.getMessage() == null ? "" : ": " + t.getMessage());
            }
        }
        checkedAt = System.currentTimeMillis();
        if (best.isEmpty()) {
            error = lastError.isEmpty() ? "所有更新源都不可用" : lastError;
            return;
        }
        error = "";
        latest = best;
        source = bestSource;
        sourcePage = pageOf(bestSource);
        if (compare(best, current()) > 0) {
            announce(best, bestSource);
        } else if (plugin.getSettings().debug) {
            plugin.getLogger().info("更新检查：当前已是最新版本（" + current() + "）");
        }
    }

    /** 把 raw 文件地址映射成仓库主页，网页「查看」不至于打开一屏 XML。 */
    static String pageOf(String raw) {
        if (raw == null) {
            return "";
        }
        String url = raw.trim();
        try {
            java.net.URI u = java.net.URI.create(url);
            String host = u.getHost() == null ? "" : u.getHost().toLowerCase(java.util.Locale.ROOT);
            String path = u.getPath() == null ? "" : u.getPath();
            String[] seg = path.split("/");
            if (host.equals("raw.githubusercontent.com") && seg.length >= 4) {
                return "https://github.com/" + seg[1] + "/" + seg[2];
            }
            if (host.equals("gitee.com") && seg.length >= 4) {
                return "https://gitee.com/" + seg[1] + "/" + seg[2];
            }
            if (host.endsWith("cnb.cool") && seg.length >= 4) {
                return "https://cnb.cool/" + seg[1] + "/" + seg[2];
            }
            if (host.endsWith("github.com") && seg.length >= 3) {
                return "https://github.com/" + seg[1] + "/" + seg[2];
            }
        } catch (Throwable ignored) {
        }
        return url;
    }

    private String current() {
        String v = plugin.getDescription().getVersion();
        return v == null ? "" : v.trim();
    }

    /**
     * 先按正常证书校验请求；如果服务器 JVM 的根证书链不完整、或被网络设备替换了证书
     * （典型报错 PKIX path building failed / SSLHandshakeException），再按配置用
     * 宽松 TLS 重试一次。只读取版本号文本，不发送任何数据。
     */
    private String fetch(String url) throws Exception {
        try {
            return fetchOnce(url, null);
        } catch (javax.net.ssl.SSLException ssl) {
            boolean allow = plugin.getConfig().getBoolean("update.insecure-ssl", true);
            if (!allow) {
                throw new IllegalIOException("SSL 证书校验失败（" + brief(ssl)
                        + "）；如服务端缺少根证书，可在 config.yml 打开 update.insecure-ssl");
            }
            warnSsl();
            return fetchOnce(url, lenientFactory());
        }
    }

    private String fetchOnce(String url, javax.net.ssl.SSLSocketFactory factory) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(8000);
        conn.setReadTimeout(8000);
        conn.setInstanceFollowRedirects(true);
        conn.setRequestProperty("User-Agent", "PlayerAdminGUI-UpdateChecker");
        conn.setRequestProperty("Accept", "text/plain,*/*");
        conn.setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8");
        if (factory != null && conn instanceof javax.net.ssl.HttpsURLConnection https) {
            https.setSSLSocketFactory(factory);
            https.setHostnameVerifier((h, session) -> true);
        }
        int status = conn.getResponseCode();
        if (status < 200 || status >= 300) {
            throw new IllegalIOException("HTTP " + status);
        }
        try (InputStream in = conn.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int read;
            int total = 0;
            while ((read = in.read(buf)) > 0) {
                total += read;
                if (total > MAX_BYTES) {
                    break;
                }
                out.write(buf, 0, read);
            }
            return out.toString(StandardCharsets.UTF_8.name());
        } finally {
            conn.disconnect();
        }
    }

    private static String brief(Throwable t) {
        String msg = t.getMessage();
        if (msg == null || msg.isBlank()) {
            return t.getClass().getSimpleName();
        }
        msg = msg.replace('\n', ' ').trim();
        return msg.length() > 120 ? msg.substring(0, 120) + "…" : msg;
    }

    private volatile boolean sslWarned;

    private void warnSsl() {
        if (!sslWarned) {
            sslWarned = true;
            plugin.getLogger().warning("更新检查：服务端证书链无法校验（PKIX / SSLHandshake），已改用兼容 TLS 读取版本号；"
                    + "本次只读取文本、不发送任何数据。如不希望这样，把 config.yml 的 update.insecure-ssl 设为 false。");
        }
    }

    private static volatile javax.net.ssl.SSLSocketFactory lenient;

    private static javax.net.ssl.SSLSocketFactory lenientFactory() throws Exception {
        if (lenient != null) {
            return lenient;
        }
        synchronized (UpdateChecker.class) {
            if (lenient == null) {
                javax.net.ssl.TrustManager[] trustAll = new javax.net.ssl.TrustManager[]{
                        new javax.net.ssl.X509TrustManager() {
                            @Override
                            public void checkClientTrusted(java.security.cert.X509Certificate[] chain, String authType) {
                            }

                            @Override
                            public void checkServerTrusted(java.security.cert.X509Certificate[] chain, String authType) {
                            }

                            @Override
                            public java.security.cert.X509Certificate[] getAcceptedIssuers() {
                                return new java.security.cert.X509Certificate[0];
                            }
                        }
                };
                javax.net.ssl.SSLContext ctx = javax.net.ssl.SSLContext.getInstance("TLS");
                ctx.init(null, trustAll, new java.security.SecureRandom());
                lenient = ctx.getSocketFactory();
            }
        }
        return lenient;
    }

    /** pom.xml 取第一个非占位符 &lt;version&gt;；plugin.yml / yml 取 version: 行。 */
    static String parseVersion(String body) {
        if (body == null || body.isEmpty()) {
            return "";
        }
        if (body.indexOf('<') >= 0) {
            Matcher m = POM_VERSION.matcher(body);
            while (m.find()) {
                String v = m.group(1).trim();
                if (!v.isEmpty() && v.chars().anyMatch(Character::isDigit)) {
                    return v;
                }
            }
        }
        for (String line : body.split("\\R")) {
            Matcher m = YML_VERSION.matcher(line);
            if (m.find()) {
                String v = m.group(1).trim();
                if (v.chars().anyMatch(Character::isDigit)) {
                    return v;
                }
            }
        }
        return "";
    }

    /** 逐段比较版本号，缺的段按 0 处理；返回 &gt;0 表示 a 更新。 */
    static int compare(String a, String b) {
        String[] x = a.split("[._-]");
        String[] y = b.split("[._-]");
        int n = Math.max(x.length, y.length);
        for (int i = 0; i < n; i++) {
            int xi = i < x.length ? num(x[i]) : 0;
            int yi = i < y.length ? num(y[i]) : 0;
            if (xi != yi) {
                return xi > yi ? 1 : -1;
            }
        }
        return 0;
    }

    private static int num(String s) {
        try {
            return Integer.parseInt(s.replaceAll("[^0-9]", ""));
        } catch (Throwable t) {
            return 0;
        }
    }

    private void announce(String version, String url) {
        plugin.getLogger().info("发现新版本 " + version + "（当前 " + current() + "），来源: " + url);
        plugin.getLogger().info("请到仓库更新说明页确认改动后再替换 jar：见 config.yml 的 update.sources");
        Sched.global(() -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.hasPermission("padmin.manage")) {
                    p.sendMessage(notice(version));
                }
            }
        });
    }

    private String notice(String version) {
        String cur = current();
        if (com.padmin.util.Lang.isZh()) {
            return "§e[玩家管理] §f发现新版本 §e" + version + "§f（当前 §7" + cur + "§f），请到仓库查看更新说明";
        }
        return "§e[PlayerAdmin] §fNew version §e" + version + "§f available (current §7" + cur + "§f), see the repository for details";
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (!plugin.getConfig().getBoolean("update.notify-ops", true)) {
            return;
        }
        String v = latest;
        if (v.isEmpty() || compare(v, current()) <= 0) {
            return;
        }
        Player p = event.getPlayer();
        if (p.hasPermission("padmin.manage") && notified.add(p.getName().toLowerCase(Locale.ROOT) + "|" + v)) {
            Sched.global(() -> p.sendMessage(notice(v)));
        }
    }

    /** 立即检查一次（网页「立即检查」按钮用），返回最新结果 JSON。 */
    public String checkNow() {
        if (!plugin.getConfig().getBoolean("update.enabled", true)) {
            enabled = false;
            return json();
        }
        try {
            checkOnce();
        } catch (Throwable t) {
            error = t.getClass().getSimpleName();
        }
        return json();
    }

    public boolean isNewer() {
        return !latest.isEmpty() && compare(latest, current()) > 0;
    }

    public String json() {
        boolean on = plugin.getConfig().getBoolean("update.enabled", true);
        boolean notify = plugin.getConfig().getBoolean("update.notify-ops", true);
        long interval = Math.max(5L, plugin.getConfig().getLong("update.interval-minutes", 360L));
        return "{\"ok\":true,\"enabled\":" + on + ",\"notifyOps\":" + notify
                + ",\"intervalMinutes\":" + interval
                + ",\"current\":" + com.padmin.api.Json.str(current())
                + ",\"latest\":" + com.padmin.api.Json.str(latest)
                + ",\"newer\":" + isNewer()
                + ",\"url\":" + com.padmin.api.Json.str(sourcePage)
                + ",\"source\":" + com.padmin.api.Json.str(source)
                + ",\"checkedAt\":" + checkedAt
                + ",\"error\":" + com.padmin.api.Json.str(error)
                + "}";
    }

    /** 供 status 接口嵌入的小片段。 */
    public String statusFields() {
        return "\"updateAvailable\":" + isNewer()
                + ",\"updateLatest\":" + com.padmin.api.Json.str(latest)
                + ",\"updateCheckedAt\":" + checkedAt;
    }

    private static final class IllegalIOException extends Exception {
        IllegalIOException(String message) {
            super(message);
        }
    }
}
