package com.padmin.listener;

import com.padmin.PlayerAdminPlugin;
import com.padmin.util.Sched;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 监听 AuthMe 的玩家自助注销事件。
 *
 * <p>AuthMe 的 `/unregister &lt;密码&gt;` 只在密码验证成功后触发
 * {@code fr.xephi.authme.events.UnregisterByPlayerEvent}，这里不直接改 AuthMe，
 * 只用反射注册监听，避免把 AuthMe API 变成硬依赖。</p>
 */
public final class AuthMeUnregisterHook implements Listener {

    private final PlayerAdminPlugin plugin;
    private final Set<UUID> handled = ConcurrentHashMap.newKeySet();

    public AuthMeUnregisterHook(PlayerAdminPlugin plugin) {
        this.plugin = plugin;
    }

    @SuppressWarnings("unchecked")
    public void register() {
        Plugin authMe = Bukkit.getPluginManager().getPlugin("AuthMe");
        if (authMe == null) {
            return;
        }
        try {
            // 用 AuthMe 自己的类加载器加载事件类，避免本插件类路径看不到 AuthMe
            Class<?> eventClass = Class.forName("fr.xephi.authme.events.UnregisterByPlayerEvent", true,
                    authMe.getClass().getClassLoader());
            Bukkit.getPluginManager().registerEvent(
                    (Class<? extends Event>) eventClass,
                    this,
                    EventPriority.MONITOR,
                    (listener, event) -> onUnregister(event),
                    plugin,
                    true);
            plugin.getLogger().info("已接入 AuthMe：玩家 /unregister 验证成功后将自动执行删档");
        } catch (ClassNotFoundException e) {
            plugin.getLogger().info("未找到 AuthMe 注销事件，跳过 /unregister 联动");
        } catch (Throwable t) {
            plugin.getLogger().warning("注册 AuthMe 注销联动失败: " + t.getMessage());
        }
    }

    private void onUnregister(Event event) {
        if (!plugin.getSettings().wipeOnUnregister) {
            return;
        }
        try {
            Method getPlayer = event.getClass().getMethod("getPlayer");
            Object value = getPlayer.invoke(event);
            if (!(value instanceof Player player)) {
                return;
            }
            UUID uuid = player.getUniqueId();
            if (plugin.getWiper().isWiping(uuid) || !handled.add(uuid)) {
                return;
            }
            String name = player.getName();
            plugin.getLogger().info("玩家 " + name + " 已通过 /unregister 注销，开始联动删档");
            // AuthMe 事件可能是异步的，删档里的 Bukkit 操作必须回主线程
            Sched.global(() -> {
                if (player.isOnline()) {
                    plugin.getWiper().wipeForUnregister(player, steps -> handled.remove(uuid));
                } else {
                    OfflinePlayer offline = Bukkit.getOfflinePlayer(uuid);
                    plugin.getWiper().wipeForUnregister(offline, steps -> handled.remove(uuid));
                }
            });
            // 防止删档失败或事件回调丢失时永久占位
            Sched.later(() -> handled.remove(uuid), 60_000L);
        } catch (Throwable t) {
            plugin.getLogger().warning("处理 AuthMe 注销联动失败: " + t.getMessage());
        }
    }
}
