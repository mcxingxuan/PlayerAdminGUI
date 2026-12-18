package com.padmin.manager;

import com.padmin.PlayerAdminPlugin;
import com.padmin.data.PlayerProfileData;
import com.padmin.util.Sched;
import com.padmin.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerLoginEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.io.File;
import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 游戏时间限制（不是封禁）：
 * 连续在线达到上限后踢出，并要求休息 N 分钟；休息期内登录会被拒绝，休息结束后自动放行。
 * 设置存在 plugins/PlayerAdminGUI/playtime.yml，网页端可远程修改，立即生效。
 */
public class PlaytimeManager implements Listener {

    private final PlayerAdminPlugin plugin;
    private final File file;
    private final Map<UUID, Long> sessions = new ConcurrentHashMap<>();

    private volatile boolean enabled;
    private volatile int limitMinutes;
    private volatile int restMinutes;

    public PlaytimeManager(PlayerAdminPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "playtime.yml");
        load();
    }

    private void load() {
        boolean first = !file.exists();
        YamlConfiguration y = first ? new YamlConfiguration() : YamlConfiguration.loadConfiguration(file);
        enabled = y.getBoolean("enabled", plugin.getSettings().playtimeEnabled);
        limitMinutes = Math.max(0, y.getInt("limit-minutes", plugin.getSettings().playtimeLimitMinutes));
        restMinutes = Math.max(1, y.getInt("rest-minutes", plugin.getSettings().playtimeRestMinutes));
        if (first) {
            y.set("enabled", enabled);
            y.set("limit-minutes", limitMinutes);
            y.set("rest-minutes", restMinutes);
            y.set("check-seconds", plugin.getSettings().playtimeCheckSeconds);
            y.set("kick-message", plugin.getSettings().playtimeKickMessage);
            save(y);
        }
    }

    private void save(YamlConfiguration y) {
        try {
            if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
                return;
            }
            y.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("保存 playtime.yml 失败: " + e.getMessage());
        }
    }

    public void register() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        // 5~10 秒检查一次，避免 check-seconds 设得太大导致到点后迟迟不踢
        int check = Math.min(10, Math.max(5, plugin.getSettings().playtimeCheckSeconds));
        Sched.timer(this::tick, check * 20L, check * 20L);
    }

    // ---------------- 配置读写 ----------------

    public boolean isEnabled() {
        return enabled;
    }

    public int getLimitMinutes() {
        return limitMinutes;
    }

    public int getRestMinutes() {
        return restMinutes;
    }

    public void apply(boolean enabled, int limitMinutes, int restMinutes) {
        this.enabled = enabled;
        this.limitMinutes = Math.max(0, Math.min(1440, limitMinutes));
        this.restMinutes = Math.max(1, Math.min(1440, restMinutes));
        YamlConfiguration y = file.exists() ? YamlConfiguration.loadConfiguration(file)
                : new YamlConfiguration();
        y.set("enabled", this.enabled);
        y.set("limit-minutes", this.limitMinutes);
        y.set("rest-minutes", this.restMinutes);
        y.set("check-seconds", plugin.getSettings().playtimeCheckSeconds);
        y.set("kick-message", plugin.getSettings().playtimeKickMessage);
        save(y);
        if (!this.enabled || this.limitMinutes <= 0) {
            // 关闭全局限制时，只清掉跟随全局的休息状态；单独限制的玩家继续按自己的规则执行
            for (PlayerProfileData data : plugin.getStore().all()) {
                if (!data.playLimitCustom && data.restUntil > 0) {
                    data.restUntil = 0L;
                    plugin.getStore().saveAsync(data.uuid);
                }
            }
        }
        if (this.enabled && this.limitMinutes > 0) {
            // 给当前已经在线的玩家补上计时起点，尤其是 /padmin reload 或热更新后
            long now = System.currentTimeMillis();
            for (Player player : Bukkit.getOnlinePlayers()) {
                sessions.putIfAbsent(player.getUniqueId(), now);
            }
        }
        plugin.getLogger().info("时间限制已更新: enabled=" + this.enabled
                + " limit=" + this.limitMinutes + "min rest=" + this.restMinutes + "min");
    }

    public long sessionSeconds(UUID uuid) {
        Long start = sessions.get(uuid);
        if (start == null) {
            return 0L;
        }
        return Math.max(0L, (System.currentTimeMillis() - start) / 1000L);
    }

    public long restRemainingSeconds(UUID uuid) {
        PlayerProfileData data = plugin.getStore().get(uuid);
        if (data == null || data.restUntil <= 0) {
            return 0L;
        }
        return Math.max(0L, (data.restUntil - System.currentTimeMillis()) / 1000L);
    }

    // ---------------- 单个玩家的单独限制 ----------------

    /** 该玩家实际生效的单次时长（分钟）：0 = 不限；单独设置优先于全局。 */
    public int limitMinutesFor(UUID uuid) {
        PlayerProfileData data = plugin.getStore().get(uuid);
        if (data != null && data.playLimitCustom) {
            return Math.max(0, Math.min(1440, data.playLimitMinutes));
        }
        return enabled ? limitMinutes : 0;
    }

    /** 该玩家实际生效的休息时长（分钟）。 */
    public int restMinutesFor(UUID uuid) {
        PlayerProfileData data = plugin.getStore().get(uuid);
        if (data != null && data.playLimitCustom && data.playRestMinutes > 0) {
            return Math.max(1, Math.min(1440, data.playRestMinutes));
        }
        return restMinutes;
    }

    public boolean isCustom(UUID uuid) {
        PlayerProfileData data = plugin.getStore().get(uuid);
        return data != null && data.playLimitCustom;
    }

    /**
     * 设置单个玩家：
     * custom=false 恢复跟随全局；
     * custom=true 且 limitMinutes<=0 表示该玩家单独不限；
     * restMinutes=0 表示休息时间跟随全局。
     */
    public void applyPlayer(UUID uuid, String name, boolean custom, int limitMinutes, int restMinutes) {
        PlayerProfileData data = plugin.getStore().getOrCreate(uuid, name);
        data.playLimitCustom = custom;
        data.playLimitMinutes = custom ? Math.max(0, Math.min(1440, limitMinutes)) : 0;
        data.playRestMinutes = custom ? Math.max(0, Math.min(1440, restMinutes)) : 0;
        if (!custom || data.playLimitMinutes <= 0) {
            // 恢复全局或单独不限时，立即解除该玩家当前的休息状态
            data.restUntil = 0L;
        }
        if (custom && data.playLimitMinutes > 0) {
            // 新规则从设置这一刻开始计时
            sessions.put(uuid, System.currentTimeMillis());
        }
        plugin.getStore().saveAsync(uuid);
        plugin.getStore().log(uuid, name, "时间限制",
                custom
                        ? (data.playLimitMinutes <= 0
                            ? "单独时间限制：不限制"
                            : "单独时间限制：" + data.playLimitMinutes + " 分钟 / 休息 "
                                + (data.playRestMinutes > 0 ? data.playRestMinutes : restMinutes) + " 分钟")
                        : "时间限制恢复为跟随全局");
        plugin.getLogger().info("玩家单独时间限制: " + name + " custom=" + custom
                + " limit=" + data.playLimitMinutes + "min rest="
                + (data.playRestMinutes > 0 ? data.playRestMinutes : restMinutes) + "min");
    }

    // ---------------- 事件 ----------------

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onLogin(PlayerLoginEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        PlayerProfileData data = plugin.getStore().getOrCreate(uuid, event.getPlayer().getName());
        int limit = limitMinutesFor(uuid);
        if (limit <= 0) {
            // 该玩家不受限制：顺手清掉历史休息状态，避免误拦截
            if (data.restUntil > 0) {
                data.restUntil = 0L;
                plugin.getStore().saveAsync(uuid);
            }
            return;
        }
        if (data.restUntil <= 0) {
            return;
        }
        long now = System.currentTimeMillis();
        if (data.restUntil > now) {
            long remain = (data.restUntil - now) / 1000L;
            String msg = Text.strip("&c你还在休息时间内，暂时不能进入服务器。\n"
                    + "&7剩余休息时间: &e" + format(remain) + "\n&7休息结束后再进来吧。");
            event.disallow(PlayerLoginEvent.Result.KICK_OTHER, msg);
        } else {
            data.restUntil = 0L;
            plugin.getStore().saveAsync(uuid);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        sessions.put(event.getPlayer().getUniqueId(), System.currentTimeMillis());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        sessions.remove(event.getPlayer().getUniqueId());
    }

    private void tick() {
        // 全局关闭时仍可能有“单独限制”的玩家，因此这里不能直接 return
        for (Player player : Bukkit.getOnlinePlayers()) {
            // 只认显式授予的 bypass 权限；OP 默认不应该自动豁免
            if (player.isPermissionSet("padmin.playtime.bypass")
                    && player.hasPermission("padmin.playtime.bypass")) {
                continue;
            }
            UUID uuid = player.getUniqueId();
            int effectiveLimit = limitMinutesFor(uuid);
            if (effectiveLimit <= 0) {
                continue;
            }
            long limitMs = effectiveLimit * 60_000L;
            Long start = sessions.get(uuid);
            if (start == null) {
                // 插件重载/玩家在插件启用前已在线：从下一次检查开始计时，不能直接跳过
                sessions.put(uuid, System.currentTimeMillis());
                continue;
            }
            if (System.currentTimeMillis() - start < limitMs) {
                continue;
            }
            int rest = restMinutesFor(uuid);
            Sched.player(player, () -> engage(player, limitMinutesFor(uuid), rest));
        }
    }

    private void engage(Player player, int limitMinutes, int restMinutes) {
        if (!player.isOnline() || limitMinutes <= 0) {
            return;
        }
        UUID uuid = player.getUniqueId();
        PlayerProfileData data = plugin.getStore().getOrCreate(uuid, player.getName());
        long now = System.currentTimeMillis();
        data.restUntil = now + restMinutes * 60_000L;
        plugin.getStore().saveAsync(uuid);
        plugin.getStore().log(uuid, player.getName(), "时间限制",
                "连续在线 " + limitMinutes + " 分钟，进入 " + restMinutes + " 分钟休息");
        String msg = plugin.getSettings().playtimeKickMessage
                .replace("{rest}", String.valueOf(restMinutes))
                .replace("{limit}", String.valueOf(limitMinutes))
                .replace("{player}", player.getName());
        Sched.kick(player, Text.strip(msg));
        plugin.getLogger().info("时间限制: " + player.getName() + " 连续在线 " + limitMinutes
                + " 分钟，已踢出并进入 " + restMinutes + " 分钟休息");
    }

    public static String format(long seconds) {
        long m = seconds / 60;
        long s = seconds % 60;
        if (m <= 0) {
            return s + " 秒";
        }
        return m + " 分 " + s + " 秒";
    }
}
