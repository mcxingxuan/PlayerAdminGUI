package com.padmin.listener;

import com.padmin.PlayerAdminPlugin;
import com.padmin.data.PlayerProfileData;
import com.padmin.util.Sched;
import com.padmin.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerAdvancementDoneEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerLoginEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 自动收集：在线时长 + 玩家在服内的行为（Spigot 通用事件） */
public class PlayerTracker implements Listener {

    private final PlayerAdminPlugin plugin;
    private final Map<UUID, Long> sessions = new HashMap<>();

    public PlayerTracker(PlayerAdminPlugin plugin) {
        this.plugin = plugin;
    }

    /** 档案里的累计时长 + 本次在线时长 */
    public long livePlaytime(UUID uuid) {
        PlayerProfileData data = plugin.getStore().get(uuid);
        long base = data == null ? 0L : data.playtimeMs;
        Long start = sessions.get(uuid);
        return start == null ? base : base + (System.currentTimeMillis() - start);
    }

    /** 插件卸载时结算在线玩家的时长 */
    public void flushAll() {
        long now = System.currentTimeMillis();
        for (Player player : Bukkit.getOnlinePlayers()) {
            UUID uuid = player.getUniqueId();
            Long start = sessions.remove(uuid);
            PlayerProfileData data = plugin.getStore().get(uuid);
            if (data != null && start != null) {
                data.playtimeMs += now - start;
                data.lastQuit = now;
            }
        }
    }

    // ---------------- 上下线 ----------------

    @EventHandler(priority = EventPriority.LOWEST)
    public void onLogin(PlayerLoginEvent event) {
        // 删档进行中先拒绝登录，避免服务器把旧背包/进度重新加载并写回
        if (plugin.getWiper() != null && plugin.getWiper().isWiping(event.getPlayer().getUniqueId())) {
            event.disallow(PlayerLoginEvent.Result.KICK_OTHER,
                    Text.strip("&c该玩家的数据正在清理，请约 20 秒后再进入"));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();
        long now = System.currentTimeMillis();
        PlayerProfileData data = plugin.getStore().getOrCreate(uuid, player.getName());
        if (data.firstJoin == 0) {
            data.firstJoin = now;
        }
        data.lastJoin = now;
        data.joins++;
        try {
            if (player.getAddress() != null && player.getAddress().getAddress() != null) {
                data.lastIp = player.getAddress().getAddress().getHostAddress();
            }
        } catch (Throwable ignored) {
        }
        sessions.put(uuid, now);
        plugin.getStore().log(uuid, player.getName(), "登录", "进入服务器");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();
        long now = System.currentTimeMillis();
        PlayerProfileData data = plugin.getStore().getOrCreate(uuid, player.getName());
        Long start = sessions.remove(uuid);
        if (start != null) {
            data.playtimeMs += now - start;
        }
        data.lastQuit = now;
        data.lastPos = Text.loc(player.getWorld().getName(),
                player.getLocation().getX(), player.getLocation().getY(), player.getLocation().getZ());
        plugin.getStore().log(uuid, player.getName(), "退出", "离开服务器");
        plugin.getStore().saveAsync(uuid);
    }

    // ---------------- 行为 ----------------

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onChat(AsyncPlayerChatEvent event) {
        if (!plugin.getSettings().logChat) {
            return;
        }
        Player player = event.getPlayer();
        if (plugin.getChatInput().has(player.getUniqueId())) {
            return;
        }
        String message = event.getMessage();
        UUID uuid = player.getUniqueId();
        String name = player.getName();
        Sched.global(() -> plugin.getStore().log(uuid, name, "聊天", message));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        if (!plugin.getSettings().logCommands) {
            return;
        }
        Player player = event.getPlayer();
        String msg = event.getMessage();
        if (msg.toLowerCase().startsWith("/padmin") || msg.toLowerCase().startsWith("/pgui")) {
            return;
        }
        plugin.getStore().log(player.getUniqueId(), player.getName(), "命令", msg);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (!plugin.getSettings().logBlocks) {
            return;
        }
        Player player = event.getPlayer();
        plugin.getStore().log(player.getUniqueId(), player.getName(), "破坏",
                event.getBlock().getType() + " @ " + Text.loc(player.getWorld().getName(),
                        event.getBlock().getX(), event.getBlock().getY(), event.getBlock().getZ()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (!plugin.getSettings().logBlocks) {
            return;
        }
        Player player = event.getPlayer();
        plugin.getStore().log(player.getUniqueId(), player.getName(), "放置",
                event.getBlock().getType() + " @ " + Text.loc(player.getWorld().getName(),
                        event.getBlock().getX(), event.getBlock().getY(), event.getBlock().getZ()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        if (!plugin.getSettings().logDeaths) {
            return;
        }
        Player player = event.getEntity();
        String reason = event.getDeathMessage() == null ? "死亡" : Text.strip(event.getDeathMessage());
        plugin.getStore().log(player.getUniqueId(), player.getName(), "死亡", reason);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntityDeath(EntityDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (killer == null || !(event.getEntity() instanceof Player victim)) {
            return;
        }
        plugin.getStore().log(killer.getUniqueId(), killer.getName(), "击杀", "击杀了 " + victim.getName());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onAdvancement(PlayerAdvancementDoneEvent event) {
        if (!plugin.getSettings().logAdvancements) {
            return;
        }
        String key;
        try {
            key = event.getAdvancement().getKey().getKey();
        } catch (Throwable t) {
            return;
        }
        if (key.startsWith("recipes/")) {
            return;
        }
        Player player = event.getPlayer();
        plugin.getStore().log(player.getUniqueId(), player.getName(), "成就", "达成 " + key);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldChange(PlayerChangedWorldEvent event) {
        if (!plugin.getSettings().logWorld) {
            return;
        }
        Player player = event.getPlayer();
        plugin.getStore().log(player.getUniqueId(), player.getName(), "世界",
                event.getFrom().getName() + " → " + player.getWorld().getName());
    }
}
