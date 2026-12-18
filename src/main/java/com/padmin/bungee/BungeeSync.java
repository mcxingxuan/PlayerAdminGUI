package com.padmin.bungee;

import com.padmin.PlayerAdminPlugin;
import com.padmin.util.Hmac;
import com.padmin.util.Sched;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.messaging.PluginMessageListener;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;

/**
 * BungeeCord 群组服支持：
 * 通过代理自带的 BungeeCord 插件消息通道（Forward / ALL）把封禁、解禁、踢出、删档同步到所有子服。
 * 不需要在代理端安装任何插件。
 *
 * 每条跨服消息都带 HMAC-SHA256 签名，签名密钥就是“连接令牌”（api.token），
 * 与网页管理端使用同一串令牌，缺令牌或令牌不一致的消息一律丢弃。
 *
 * 注意：本插件是 Bukkit 插件，装在子服（Spigot/Paper/Purpur/Folia）上，
 * 不能直接装进 BungeeCord 代理本身。
 */
public class BungeeSync implements PluginMessageListener {

    public static final String CHANNEL = "padmin:sync";
    private static final String BUNGEE_CHANNEL = "BungeeCord";
    private static final String MAGIC = "PADM1";

    private final PlayerAdminPlugin plugin;
    private final boolean enabled;
    private final String serverName;
    private final String token;

    public BungeeSync(PlayerAdminPlugin plugin) {
        this.plugin = plugin;
        this.enabled = plugin.getSettings().bungeeEnabled;
        this.token = plugin.getSettings().apiToken == null ? "" : plugin.getSettings().apiToken.trim();
        String configured = plugin.getSettings().bungeeServerName;
        this.serverName = configured == null || configured.isBlank()
                ? "server-" + Bukkit.getPort()
                : configured;
    }

    public void init() {
        if (!enabled) {
            return;
        }
        if (token.isEmpty()) {
            plugin.getLogger().warning("已开启 bungeecord.enabled 但未配置连接令牌（api.token），跨服同步已被禁用。"
                    + "请在所有子服填入同一串令牌后重启。");
            return;
        }
        try {
            Bukkit.getMessenger().registerOutgoingPluginChannel(plugin, BUNGEE_CHANNEL);
            Bukkit.getMessenger().registerIncomingPluginChannel(plugin, BUNGEE_CHANNEL, this);
            plugin.getLogger().info("BungeeCord 跨服同步已启用（本服标识: " + serverName + "，连接令牌已校验）");
        } catch (Throwable t) {
            plugin.getLogger().warning("注册 BungeeCord 通道失败: " + t.getMessage());
        }
    }

    public void close() {
        if (!enabled) {
            return;
        }
        try {
            Bukkit.getMessenger().unregisterIncomingPluginChannel(plugin, BUNGEE_CHANNEL, this);
            Bukkit.getMessenger().unregisterOutgoingPluginChannel(plugin, BUNGEE_CHANNEL);
        } catch (Throwable ignored) {
        }
    }

    public boolean isEnabled() {
        return enabled && !token.isEmpty();
    }

    // ---------------- 发送 ----------------

    public void broadcastBan(UUID uuid, String name, String reason, long expireMillis) {
        if (!isEnabled() || !plugin.getSettings().bungeeSyncBan) {
            return;
        }
        send("BAN", uuid, name, reason, String.valueOf(expireMillis));
    }

    public void broadcastUnban(UUID uuid, String name) {
        if (!isEnabled() || !plugin.getSettings().bungeeSyncBan) {
            return;
        }
        send("UNBAN", uuid, name, "", "0");
    }

    public void broadcastKick(UUID uuid, String name, String reason) {
        if (!isEnabled() || !plugin.getSettings().bungeeSyncKick) {
            return;
        }
        send("KICK", uuid, name, reason, "0");
    }

    public void broadcastWipe(UUID uuid, String name) {
        if (!isEnabled() || !plugin.getSettings().bungeeSyncWipe) {
            return;
        }
        send("WIPE", uuid, name, "", "0");
    }

    private void send(String type, UUID uuid, String name, String reason, String expire) {
        if (uuid == null) {
            return;
        }
        Player carrier = null;
        for (Player player : Bukkit.getOnlinePlayers()) {
            carrier = player;
            break;
        }
        if (carrier == null) {
            plugin.getLogger().info("跨服同步跳过: 当前没有在线玩家可作为消息载体");
            return;
        }
        final Player messageCarrier = carrier;

        String body = MAGIC + "|" + type + "|" + serverName + "|" + uuid
                + "|" + (name == null ? "" : name)
                + "|" + (reason == null ? "" : reason.replace('|', '/'))
                + "|" + expire;
        final String payload = body + "|" + Hmac.sign(token, body);

        Sched.player(messageCarrier, () -> {
            try {
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                DataOutputStream out = new DataOutputStream(bytes);
                out.writeUTF("Forward");
                out.writeUTF("ALL");
                out.writeUTF(CHANNEL);
                byte[] data = payload.getBytes(StandardCharsets.UTF_8);
                out.writeShort(data.length);
                out.write(data);
                out.flush();
                messageCarrier.sendPluginMessage(plugin, BUNGEE_CHANNEL, bytes.toByteArray());
                if (plugin.getSettings().debug) {
                    plugin.getLogger().info("[sync] 已发送: " + body + " (载体 " + messageCarrier.getName() + ")");
                }
            } catch (Throwable t) {
                plugin.getLogger().warning("跨服同步发送失败: " + t.getMessage());
            }
        });
    }

    // ---------------- 接收 ----------------

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] message) {
        if (!isEnabled() || message == null || message.length == 0) {
            return;
        }
        if (BUNGEE_CHANNEL.equals(channel)) {
            // 代理转发时外层是 BungeeCord 通道，里面再包一层子通道名 + 长度 + 数据
            try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(message))) {
                String subChannel = in.readUTF();
                if (!CHANNEL.equals(subChannel)) {
                    return;
                }
                short len = in.readShort();
                byte[] data = new byte[len];
                in.readFully(data);
                handle(data);
            } catch (Throwable t) {
                plugin.getLogger().warning("解析跨服消息失败: " + t.getMessage());
            }
            return;
        }
        if (CHANNEL.equals(channel)) {
            handle(message);
        }
    }

    private void handle(byte[] message) {
        String payload = new String(message, StandardCharsets.UTF_8);
        if (plugin.getSettings().debug) {
            plugin.getLogger().info("[sync] 收到原始消息: " + payload);
        }
        String[] parts = payload.split("\\|", -1);
        // PADM1|TYPE|SERVER|UUID|NAME|REASON|EXPIRE|SIG
        if (parts.length != 8 || !MAGIC.equals(parts[0])) {
            plugin.getLogger().warning("丢弃一条跨服消息: 格式或版本不匹配（请确认所有子服使用同一版本插件）");
            return;
        }
        StringBuilder body = new StringBuilder();
        for (int i = 0; i < 7; i++) {
            if (i > 0) {
                body.append('|');
            }
            body.append(parts[i]);
        }
        if (!Hmac.verify(token, body.toString(), parts[7])) {
            plugin.getLogger().warning("丢弃一条跨服消息: 连接令牌签名不匹配（各子服 api.token 需完全一致）");
            return;
        }
        String type = parts[1];
        String origin = parts[2];
        if (serverName.equalsIgnoreCase(origin)) {
            return;
        }
        UUID uuid;
        try {
            uuid = UUID.fromString(parts[3]);
        } catch (Throwable t) {
            return;
        }
        String name = parts[4].isEmpty() ? null : parts[4];
        String reason = parts[5].isEmpty() ? "被管理员封禁" : parts[5];
        long expireMillis = 0L;
        try {
            expireMillis = Long.parseLong(parts[6]);
        } catch (NumberFormatException ignored) {
        }

        switch (type) {
            case "BAN" -> {
                Date expires = expireMillis <= 0 ? null : new Date(expireMillis);
                plugin.getPunish().applyRemoteBan(uuid, name, reason, expires);
                plugin.getLogger().info("收到跨服封禁: " + (name == null ? uuid : name) + " (来自 " + origin + ")");
            }
            case "UNBAN" -> {
                plugin.getPunish().applyRemoteUnban(uuid, name);
                plugin.getLogger().info("收到跨服解禁: " + (name == null ? uuid : name) + " (来自 " + origin + ")");
            }
            case "KICK" -> plugin.getPunish().applyRemoteKick(uuid, reason);
            case "WIPE" -> {
                if (plugin.getSettings().bungeeSyncWipe) {
                    plugin.getWiper().wipe(Bukkit.getOfflinePlayer(uuid), null, false, steps ->
                            plugin.getLogger().info("跨服删档完成: " + (name == null ? uuid : name)));
                }
            }
            default -> {
            }
        }
    }
}
