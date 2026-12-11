package com.padmin.manager;

import com.padmin.util.Sched;

import com.padmin.PlayerAdminPlugin;
import com.padmin.util.Text;
import org.bukkit.BanEntry;
import org.bukkit.BanList;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/** 封禁 / 解禁 / 踢出：直接读写服务端自带的封禁列表（banned-players.json） */
public class PunishManager {

    private final PlayerAdminPlugin plugin;

    public PunishManager(PlayerAdminPlugin plugin) {
        this.plugin = plugin;
    }

    public static final class BanInfo {
        public final String name;
        public final UUID uuid;
        public final String reason;
        public final Date expires;
        public final Date created;

        public BanInfo(String name, UUID uuid, String reason, Date expires, Date created) {
            this.name = name;
            this.uuid = uuid;
            this.reason = reason;
            this.expires = expires;
            this.created = created;
        }

        public String displayName() {
            if (name != null && !name.isEmpty()) {
                return name;
            }
            return uuid == null ? "未知" : uuid.toString().substring(0, 8);
        }

        public String expireText() {
            if (expires == null) {
                return "&c永久";
            }
            if (expires.getTime() < System.currentTimeMillis()) {
                return "&7已到期";
            }
            return "&e" + Text.date(expires.getTime());
        }
    }

    /** 只接受合法 Minecraft 用户名（1~16 个字符），否则返回 null，改用纯 UUID 档案 */
    private static String validName(String name) {
        if (name == null) {
            return null;
        }
        String trimmed = name.trim();
        return trimmed.isEmpty() || trimmed.length() > 16 ? null : trimmed;
    }

    public boolean ban(OfflinePlayer target, String name, String reason, Date expires, boolean kickOnline) {
        return ban(target, name, reason, expires, kickOnline, true);
    }

    public boolean ban(OfflinePlayer target, String name, String reason, Date expires,
                       boolean kickOnline, boolean broadcast) {
        String useName = validName(name);
        if (useName == null) {
            useName = validName(target.getName());
        }
        boolean ok = Bans.ban(target.getUniqueId(), useName, reason, expires, "PlayerAdminGUI");
        if (!ok) {
            plugin.getLogger().warning("封禁失败: uuid=" + target.getUniqueId() + " name=" + useName
                    + " (服务器不支持该封禁方式)");
            return false;
        }
        if (kickOnline) {
            Player online = target.getPlayer();
            if (online != null) {
                Sched.kick(online, Text.strip("&c你已被服务器封禁\n&7原因: " + reason
                        + (expires == null ? "\n&7时长: 永久" : "\n&7到期: " + Text.date(expires.getTime()))));
            }
        }
        if (broadcast) {
            plugin.getBungee().broadcastBan(target.getUniqueId(), useName, reason,
                    expires == null ? 0L : expires.getTime());
        }
        return true;
    }

    public boolean unban(OfflinePlayer target) {
        return unban(target, null, true);
    }

    public boolean unban(OfflinePlayer target, String name) {
        return unban(target, name, true);
    }

    public boolean unban(OfflinePlayer target, String name, boolean broadcast) {
        String useName = validName(name);
        if (useName == null) {
            useName = validName(target.getName());
        }
        boolean ok = Bans.unban(target.getUniqueId(), useName);
        if (ok && broadcast) {
            plugin.getBungee().broadcastUnban(target.getUniqueId(), useName);
        }
        return ok;
    }

    public boolean isBanned(UUID uuid, String name) {
        return Bans.isBanned(uuid, validName(name));
    }

    // ---------------- IP 封禁 ----------------

    public static final class IpBanInfo {
        public final String ip;
        public final String reason;
        public final Date expires;
        public final Date created;

        public IpBanInfo(String ip, String reason, Date expires, Date created) {
            this.ip = ip;
            this.reason = reason;
            this.expires = expires;
            this.created = created;
        }
    }

    /** IP 封禁，支持原因与到期时间；到期后由定时任务自动解除 */
    public boolean ipBan(String ip, String reason, Date expires) {
        if (ip == null || ip.isBlank()) {
            return false;
        }
        String clean = ip.trim();
        try {
            ipBanList().addBan(clean, reason, expires, "PlayerAdminGUI");
        } catch (Throwable t) {
            plugin.getLogger().warning("IP 封禁失败 " + clean + ": " + t.getMessage());
            return false;
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            try {
                if (p.getAddress() != null && p.getAddress().getAddress() != null
                        && p.getAddress().getAddress().getHostAddress().equals(clean)) {
                    Sched.kick(p, Text.strip("&c你的 IP 已被封禁\n&7原因: " + reason
                            + (expires == null ? "\n&7时长: 永久" : "\n&7到期: " + Text.date(expires.getTime()))));
                }
            } catch (Throwable ignored) {
            }
        }
        return true;
    }

    public boolean ipUnban(String ip) {
        if (ip == null || ip.isBlank()) {
            return false;
        }
        try {
            String clean = ip.trim();
            BanList<?> list = ipBanList();
            if (!list.isBanned(clean)) {
                return false;
            }
            list.pardon(clean);
            return true;
        } catch (Throwable t) {
            plugin.getLogger().warning("IP 解禁失败 " + ip + ": " + t.getMessage());
            return false;
        }
    }

    public boolean isIpBanned(String ip) {
        if (ip == null || ip.isBlank()) {
            return false;
        }
        try {
            return ipBanList().isBanned(ip.trim());
        } catch (Throwable ignored) {
            return false;
        }
    }

    public List<IpBanInfo> ipEntries() {
        List<IpBanInfo> out = new ArrayList<>();
        try {
            for (BanEntry<?> entry : ipBanList().getEntries()) {
                out.add(new IpBanInfo(String.valueOf(entry.getTarget()), entry.getReason(),
                        entry.getExpiration(), entry.getCreated()));
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static BanList<?> ipBanList() {
        return (BanList<?>) Bukkit.getBanList(BanList.Type.IP);
    }

    private static Object ipList() {
        return Bukkit.getBanList(BanList.Type.IP);
    }

    /** 清理已到期的名称/UUID 封禁与 IP 封禁，保证“到时间自动解除” */
    public void cleanupExpired() {
        long now = System.currentTimeMillis();
        for (BanInfo b : entries()) {
            if (b.expires == null || b.expires.getTime() > now) {
                continue;
            }
            try {
                if (b.uuid != null) {
                    Bans.unban(b.uuid, b.name);
                } else if (b.name != null) {
                    Bukkit.getBanList(BanList.Type.NAME).pardon(b.name);
                }
            } catch (Throwable ignored) {
            }
        }
        try {
            Object list = ipList();
            Object entries = list.getClass().getMethod("getEntries").invoke(list);
            List<String> expired = new ArrayList<>();
            if (entries instanceof java.util.Collection<?> collection) {
                for (Object o : collection) {
                    if (o instanceof BanEntry<?> entry
                            && entry.getExpiration() != null
                            && entry.getExpiration().getTime() <= now) {
                        expired.add(String.valueOf(entry.getTarget()));
                    }
                }
            }
            for (String ip : expired) {
                for (Method m : list.getClass().getMethods()) {
                    if (m.getName().equals("pardon") && m.getParameterCount() == 1
                            && m.getParameterTypes()[0] == String.class) {
                        m.invoke(list, ip);
                        break;
                    }
                }
                plugin.getLogger().info("IP 封禁已到期自动解除: " + ip);
            }
        } catch (Throwable ignored) {
        }
    }

    public List<BanInfo> entries() {
        List<BanInfo> out = new ArrayList<>();
        for (BanEntry<?> entry : Bans.entries()) {
            Object target;
            try {
                target = entry.getBanTarget();
            } catch (Throwable t) {
                continue;
            }
            String name = null;
            UUID uuid = null;
            if (target != null) {
                try {
                    Method getName = target.getClass().getMethod("getName");
                    Object n = getName.invoke(target);
                    if (n instanceof String s && !s.isEmpty()) {
                        name = s;
                    }
                } catch (Throwable ignored) {
                }
                try {
                    Method getId = target.getClass().getMethod("getId");
                    Object id = getId.invoke(target);
                    if (id instanceof UUID u) {
                        uuid = u;
                    }
                } catch (Throwable ignored) {
                }
                if (name == null) {
                    String raw = String.valueOf(target);
                    name = raw.length() > 16 || raw.startsWith("CraftPlayerProfile") ? null : raw;
                }
            }
            if ((name == null || name.isEmpty()) && uuid == null) {
                continue;
            }
            out.add(new BanInfo(name, uuid, entry.getReason(), entry.getExpiration(), entry.getCreated()));
        }
        return out;
    }

    public boolean kick(Player player, String reason) {
        if (player == null || !player.isOnline()) {
            return false;
        }
        Sched.kick(player, Text.strip(reason));
        plugin.getBungee().broadcastKick(player.getUniqueId(), player.getName(), reason);
        return true;
    }

    // ---------------- 跨服同步的落地执行 ----------------

    public void applyRemoteBan(UUID uuid, String name, String reason, Date expires) {
        if (uuid == null) {
            return;
        }
        OfflinePlayer target = Bukkit.getOfflinePlayer(uuid);
        if (Bans.ban(uuid, validName(name), reason, expires, "PlayerAdminGUI-Sync")) {
            Player online = target.getPlayer();
            if (online != null && Bans.isBanned(uuid, validName(name))) {
                Sched.kick(online, Text.strip("&c你已被服务器封禁\n&7原因: " + reason));
            }
            plugin.getStore().log(uuid, name == null ? "" : name, "封禁", "跨服同步: " + reason);
        }
    }

    public void applyRemoteUnban(UUID uuid, String name) {
        if (uuid == null) {
            return;
        }
        Bans.unban(uuid, validName(name));
        plugin.getStore().log(uuid, name == null ? "" : name, "解禁", "跨服同步解除封禁");
    }

    public void applyRemoteKick(UUID uuid, String reason) {
        if (uuid == null) {
            return;
        }
        Player online = Bukkit.getPlayer(uuid);
        if (online != null) {
            Sched.kick(online, Text.strip(reason));
        }
    }
}
