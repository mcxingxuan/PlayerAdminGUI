package com.padmin;

import com.padmin.api.ApiServer;
import com.padmin.bungee.BungeeSync;
import com.padmin.command.AdminCommand;
import com.padmin.data.PlayerStore;
import com.padmin.gui.GuiListener;
import com.padmin.input.ChatInput;
import com.padmin.listener.PlayerTracker;
import com.padmin.listener.AuthMeUnregisterHook;
import com.padmin.manager.DataWipeManager;
import com.padmin.manager.PlaytimeManager;
import com.padmin.manager.PunishManager;
import com.padmin.manager.UpdateChecker;
import com.padmin.util.Sched;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class PlayerAdminPlugin extends JavaPlugin {

    private Settings settings;
    private PlayerStore store;
    private PunishManager punish;
    private DataWipeManager wiper;
    private ChatInput chatInput;
    private PlayerTracker tracker;
    private PlaytimeManager playtime;
    private BungeeSync bungee;
    private ApiServer api;
    private UpdateChecker update;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        Sched.init(this);
        this.settings = Settings.load(getConfig());
        com.padmin.util.Lang.load(this, this.settings.language);
        String webToken = ensureWebToken();
        // 令牌可能是本次启动刚生成的，重新读取一次配置
        this.settings = Settings.load(getConfig());
        com.padmin.util.Lang.load(this, this.settings.language);

        this.store = new PlayerStore(this);
        this.store.load();

        this.punish = new PunishManager(this);
        this.wiper = new DataWipeManager(this);
        this.chatInput = new ChatInput(this);
        this.tracker = new PlayerTracker(this);
        this.playtime = new PlaytimeManager(this);
        this.bungee = new BungeeSync(this);
        this.api = new ApiServer(this);
        this.update = new UpdateChecker(this);

        getServer().getPluginManager().registerEvents(tracker, this);
        getServer().getPluginManager().registerEvents(chatInput, this);
        getServer().getPluginManager().registerEvents(new GuiListener(), this);
        new AuthMeUnregisterHook(this).register();
        getServer().getPluginManager().registerEvents(update, this);
        playtime.register();

        AdminCommand executor = new AdminCommand(this);
        PluginCommand command = getCommand("padmin");
        if (command != null) {
            command.setExecutor(executor);
            command.setTabCompleter(executor);
        } else {
            getLogger().severe("无法注册 /padmin 命令，请检查 plugin.yml");
        }

        bungee.init();
        api.start();
        update.restart();

        long period = settings.autosaveMinutes * 60L * 20L;
        Sched.timer(() -> store.flushDirty(), period, period);
        // 每分钟清理一次到期的名称/UUID/IP 封禁
        Sched.timer(() -> punish.cleanupExpired(), 1200L, 1200L);
        Sched.timer(com.padmin.util.TpsMeter::tick, 20L, 1L);

        if (!webToken.isBlank()) {
            getLogger().info("网页管理令牌: " + webToken);
            if (settings.bungeeEnabled) {
                getLogger().warning("群组服已开启跨服同步：请把各子服的 api.rotate-token-on-start 设为 false，"
                        + "并统一 api.token，否则跨服消息会因令牌不一致被丢弃。");
            }
        }
    }

    /** 确保网页管理令牌存在；返回当前令牌（网页关闭时返回空串）。 */
    public String ensureWebToken() {
        if (!getConfig().getBoolean("api.enabled", true)) {
            return "";
        }
        String token = getConfig().getString("api.token", "");
        boolean rotate = getConfig().getBoolean("api.rotate-token-on-start", true);
        if (!rotate && token != null && !token.trim().isEmpty()) {
            return token.trim();
        }
        byte[] random = new byte[24];
        new java.security.SecureRandom().nextBytes(random);
        String generated = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(random);
        getConfig().set("api.token", generated);
        saveConfig();
        return generated;
    }

    public String webToken() {
        return getSettings().apiToken == null ? "" : getSettings().apiToken;
    }

    public String webUrl() {
        return api != null ? api.url() : "http://127.0.0.1:" + getSettings().apiPort + "/";
    }

    @Override
    public void onDisable() {
        if (tracker != null) {
            tracker.flushAll();
        }
        if (store != null) {
            store.saveAllNow();
        }
        if (bungee != null) {
            bungee.close();
        }
        if (api != null) {
            api.stop();
        }
        if (update != null) {
            update.stop();
        }
        getLogger().info("PlayerAdminGUI 已卸载，数据已保存");
    }

    public void reloadPlugin() {
        reloadConfig();
        this.settings = Settings.load(getConfig());
        com.padmin.util.Lang.load(this, this.settings.language);
        if (update != null) {
            update.restart();
        }
    }

    public Settings getSettings() {
        return settings;
    }

    public UpdateChecker getUpdate() {
        return update;
    }

    public PlayerStore getStore() {
        return store;
    }

    public PunishManager getPunish() {
        return punish;
    }

    public DataWipeManager getWiper() {
        return wiper;
    }

    public ChatInput getChatInput() {
        return chatInput;
    }

    public PlayerTracker getTracker() {
        return tracker;
    }

    public PlaytimeManager getPlaytime() {
        return playtime;
    }

    public BungeeSync getBungee() {
        return bungee;
    }

    public ApiServer getApi() {
        return api;
    }
}
