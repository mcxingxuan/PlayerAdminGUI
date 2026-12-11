package com.padmin.command;

import com.padmin.PlayerAdminPlugin;
import com.padmin.data.PlayerProfileData;
import com.padmin.gui.MainMenu;
import com.padmin.gui.ResultGui;
import com.padmin.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class AdminCommand implements CommandExecutor, TabCompleter {

    private final PlayerAdminPlugin plugin;

    public AdminCommand(PlayerAdminPlugin plugin) {
        this.plugin = plugin;
    }

    private String prefix() {
        return plugin.getSettings().prefix;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage(Text.c("&8&m        &r &6PlayerAdminGUI 控制台 &8&m        "));
                sender.sendMessage(Text.c("&7网页管理: &f/padmin web &7（在浏览器打开管理界面）"));
                sender.sendMessage(Text.c("&7查看令牌: &f/padmin token"));
                sender.sendMessage(Text.c("&7玩家档案: &f/padmin info <玩家>"));
                sender.sendMessage(Text.c("&7踢出/封禁: &f/padmin kick|ban|unban <玩家> [天数] [原因]"));
                sender.sendMessage(Text.c("&7IP 封禁: &f/padmin banip|unbanip <IP> [天数] [原因]"));
                sender.sendMessage(Text.c("&7时间限制: &f/padmin playtime on <分钟> [休息分钟] &7/ &fplaytime off"));
                sender.sendMessage(Text.c("&7删除数据: &f/padmin wipe <玩家> confirm"));
                return true;
            }
            if (!player.hasPermission("padmin.use")) {
                player.sendMessage(Text.c(prefix() + "&c你没有权限使用该命令"));
                return true;
            }
            new MainMenu(plugin, player).open();
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "reload" -> {
                if (!sender.hasPermission("padmin.reload")) {
                    sender.sendMessage(Text.c(prefix() + "&c没有权限"));
                    return true;
                }
                plugin.reloadPlugin();
                sender.sendMessage(Text.c(prefix() + "&a配置已重载"));
                return true;
            }
            case "info" -> {
                if (args.length < 2) {
                    sender.sendMessage(Text.c(prefix() + "&e用法: /padmin info <玩家>"));
                    return true;
                }
                OfflinePlayer target = resolve(args[1]);
                if (target == null) {
                    sender.sendMessage(Text.c(prefix() + "&c没有找到玩家 " + args[1]));
                    return true;
                }
                if (sender instanceof Player player && player.hasPermission("padmin.use")) {
                    new com.padmin.gui.PlayerDetailGui(plugin, player, null,
                            target.getUniqueId(), nameOf(target)).open();
                    return true;
                }
                sendInfo(sender, target);
                return true;
            }
            case "ban" -> {
                if (!sender.hasPermission("padmin.manage")) {
                    sender.sendMessage(Text.c(prefix() + "&c没有权限"));
                    return true;
                }
                if (args.length < 2) {
                    sender.sendMessage(Text.c(prefix() + "&e用法: /padmin ban <玩家> [天数] [原因]"));
                    return true;
                }
                OfflinePlayer target = resolve(args[1]);
                if (target == null) {
                    sender.sendMessage(Text.c(prefix() + "&c没有找到玩家 " + args[1]));
                    return true;
                }
                int days = 0;
                String reason = "被管理员封禁";
                if (args.length >= 3) {
                    try {
                        days = Integer.parseInt(args[2]);
                        reason = args.length >= 4 ? join(args, 3) : "被管理员封禁";
                    } catch (NumberFormatException e) {
                        reason = join(args, 2);
                    }
                }
                Date expires = days <= 0 ? null : new Date(System.currentTimeMillis() + days * 86_400_000L);
                boolean ok = plugin.getPunish().ban(target, realName(target), reason, expires, true);
                plugin.getStore().log(target.getUniqueId(), nameOf(target), "封禁",
                        reason + (days <= 0 ? " (永久)" : " (" + days + "天)"));
                sender.sendMessage(Text.c(prefix() + (ok ? "&a已封禁 &f" + nameOf(target) + " &7(" + reason + ")"
                        : "&c封禁失败，请查看控制台")));
                return true;
            }
            case "unban" -> {
                if (!sender.hasPermission("padmin.manage")) {
                    sender.sendMessage(Text.c(prefix() + "&c没有权限"));
                    return true;
                }
                if (args.length < 2) {
                    sender.sendMessage(Text.c(prefix() + "&e用法: /padmin unban <玩家>"));
                    return true;
                }
                OfflinePlayer target = resolve(args[1]);
                if (target == null) {
                    sender.sendMessage(Text.c(prefix() + "&c没有找到玩家 " + args[1]));
                    return true;
                }
                boolean ok = plugin.getPunish().unban(target, realName(target));
                plugin.getStore().log(target.getUniqueId(), nameOf(target), "解禁", "管理员解除封禁");
                sender.sendMessage(Text.c(prefix() + (ok ? "&a已解除 &f" + nameOf(target) + " &a的封禁" : "&c解禁失败")));
                return true;
            }
            case "kick" -> {
                if (!sender.hasPermission("padmin.manage")) {
                    sender.sendMessage(Text.c(prefix() + "&c没有权限"));
                    return true;
                }
                if (args.length < 2) {
                    sender.sendMessage(Text.c(prefix() + "&e用法: /padmin kick <玩家> [原因]"));
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    sender.sendMessage(Text.c(prefix() + "&c玩家不在线"));
                    return true;
                }
                String reason = args.length >= 3 ? join(args, 2) : "被管理员踢出";
                plugin.getPunish().kick(target, reason);
                plugin.getStore().log(target.getUniqueId(), target.getName(), "踢出", reason);
                sender.sendMessage(Text.c(prefix() + "&a已踢出 &f" + target.getName()));
                return true;
            }
            case "web" -> {
                if (!sender.hasPermission("padmin.manage")) {
                    sender.sendMessage(Text.c(prefix() + "&c没有权限"));
                    return true;
                }
                sender.sendMessage(Text.c(prefix() + "&a网页管理地址: &f" + plugin.webUrl()));
                sender.sendMessage(Text.c(prefix() + "&7浏览器打开后填入连接令牌；跨机访问需放行端口 "
                        + plugin.getSettings().apiPort));
                return true;
            }
            case "token" -> {
                if (!sender.hasPermission("padmin.manage")) {
                    sender.sendMessage(Text.c(prefix() + "&c没有权限"));
                    return true;
                }
                String token = plugin.webToken();
                if (token == null || token.isBlank()) {
                    sender.sendMessage(Text.c(prefix() + "&c当前没有令牌：请确认 api.enabled: true 后重启服务器"));
                } else {
                    sender.sendMessage(Text.c(prefix() + "&a连接令牌: &f" + token));
                    sender.sendMessage(Text.c(prefix() + "&7已写入 config.yml 的 api.token，请勿泄露"));
                }
                return true;
            }
            case "playtime", "time" -> {
                if (!sender.hasPermission("padmin.manage")) {
                    sender.sendMessage(Text.c(prefix() + "&c没有权限"));
                    return true;
                }
                if (args.length < 2) {
                    boolean on = plugin.getPlaytime().isEnabled();
                    sender.sendMessage(Text.c(prefix() + "&7时间限制: " + (on ? "&a已启用" : "&7已关闭")
                            + " &7上限 &f" + plugin.getPlaytime().getLimitMinutes() + " &7分钟，休息 &f"
                            + plugin.getPlaytime().getRestMinutes() + " &7分钟"));
                    sender.sendMessage(Text.c(prefix() + "&e用法: /padmin playtime on <分钟> [休息分钟] | off"));
                    sender.sendMessage(Text.c(prefix() + "&e单独设置: /padmin playtime player <玩家> <分钟|off|global> [休息分钟]"));
                    return true;
                }
                if ("player".equalsIgnoreCase(args[1]) || "p".equalsIgnoreCase(args[1])) {
                    if (args.length < 4) {
                        sender.sendMessage(Text.c(prefix() + "&e用法: /padmin playtime player <玩家> <分钟|off|global> [休息分钟]"));
                        return true;
                    }
                    String playerName = args[2];
                    OfflinePlayer target = Bukkit.getPlayerExact(playerName);
                    if (target == null) {
                        target = Bukkit.getOfflinePlayer(playerName);
                    }
                    if (target == null || target.getUniqueId() == null) {
                        sender.sendMessage(Text.c(prefix() + "&c找不到玩家: " + playerName));
                        return true;
                    }
                    String raw = args[3];
                    int rest = 0;
                    if (args.length >= 5) {
                        try {
                            rest = Integer.parseInt(args[4]);
                        } catch (NumberFormatException e) {
                            sender.sendMessage(Text.c(prefix() + "&c休息分钟必须是数字"));
                            return true;
                        }
                    }
                    if ("global".equalsIgnoreCase(raw) || "inherit".equalsIgnoreCase(raw) || "reset".equalsIgnoreCase(raw)) {
                        plugin.getPlaytime().applyPlayer(target.getUniqueId(), playerName, false, 0, 0);
                        sender.sendMessage(Text.c(prefix() + "&a已恢复 &f" + playerName + " &a跟随全局时间限制"));
                        return true;
                    }
                    int limit = 0;
                    boolean unlimited = "off".equalsIgnoreCase(raw) || "0".equals(raw);
                    if (!unlimited) {
                        try {
                            limit = Integer.parseInt(raw);
                        } catch (NumberFormatException e) {
                            sender.sendMessage(Text.c(prefix() + "&c分钟必须是数字，或填写 off/global"));
                            return true;
                        }
                    }
                    plugin.getPlaytime().applyPlayer(target.getUniqueId(), playerName, true, limit, rest);
                    sender.sendMessage(Text.c(prefix() + (unlimited
                            ? "&a已设置 &f" + playerName + " &a单独不限时"
                            : "&a已设置 &f" + playerName + " &a单独限制 &f" + limit + " &a分钟，休息 &f"
                                + (rest > 0 ? rest : plugin.getPlaytime().getRestMinutes()) + " &a分钟")));
                    return true;
                }
                if ("off".equalsIgnoreCase(args[1])) {
                    plugin.getPlaytime().apply(false, 0, plugin.getPlaytime().getRestMinutes());
                    sender.sendMessage(Text.c(prefix() + "&a已关闭时间限制，休息状态已清空"));
                    return true;
                }
                if ("on".equalsIgnoreCase(args[1]) || "true".equalsIgnoreCase(args[1])) {
                    int limit = 60;
                    int rest = 10;
                    if (args.length >= 3) {
                        try {
                            limit = Integer.parseInt(args[2]);
                        } catch (NumberFormatException e) {
                            sender.sendMessage(Text.c(prefix() + "&c分钟必须是数字"));
                            return true;
                        }
                    }
                    if (args.length >= 4) {
                        try {
                            rest = Integer.parseInt(args[3]);
                        } catch (NumberFormatException e) {
                            sender.sendMessage(Text.c(prefix() + "&c休息分钟必须是数字"));
                            return true;
                        }
                    }
                    plugin.getPlaytime().apply(true, limit, rest);
                    sender.sendMessage(Text.c(prefix() + "&a时间限制已启用：上限 &f" + limit
                            + " &a分钟，休息 &f" + rest + " &a分钟"));
                    return true;
                }
                sender.sendMessage(Text.c(prefix() + "&e用法: /padmin playtime on <分钟> [休息分钟] | off"));
                sender.sendMessage(Text.c(prefix() + "&e单独设置: /padmin playtime player <玩家> <分钟|off|global> [休息分钟]"));
                return true;
            }
            case "banip" -> {
                if (!sender.hasPermission("padmin.manage")) {
                    sender.sendMessage(Text.c(prefix() + "&c没有权限"));
                    return true;
                }
                if (args.length < 2) {
                    sender.sendMessage(Text.c(prefix() + "&e用法: /padmin banip <IP> [天数] [原因]"));
                    return true;
                }
                String ip = args[1];
                int days = 0;
                String reason = "IP 被管理员封禁";
                if (args.length >= 3) {
                    try {
                        days = Integer.parseInt(args[2]);
                        reason = args.length >= 4 ? join(args, 3) : reason;
                    } catch (NumberFormatException e) {
                        reason = join(args, 2);
                    }
                }
                Date expires = days <= 0 ? null : new Date(System.currentTimeMillis() + days * 86_400_000L);
                boolean ok = plugin.getPunish().ipBan(ip, reason, expires);
                sender.sendMessage(Text.c(prefix() + (ok ? "&a已封禁 IP &f" + ip + " &7(" + reason + ")"
                        : "&cIP 封禁失败，请查看控制台")));
                return true;
            }
            case "unbanip" -> {
                if (!sender.hasPermission("padmin.manage")) {
                    sender.sendMessage(Text.c(prefix() + "&c没有权限"));
                    return true;
                }
                if (args.length < 2) {
                    sender.sendMessage(Text.c(prefix() + "&e用法: /padmin unbanip <IP>"));
                    return true;
                }
                boolean ok = plugin.getPunish().ipUnban(args[1]);
                sender.sendMessage(Text.c(prefix() + (ok ? "&a已解除 IP &f" + args[1] + " &a的封禁" : "&c解禁失败")));
                return true;
            }
            case "whitelist", "wl" -> {
                if (!sender.hasPermission("padmin.manage")) {
                    sender.sendMessage(Text.c(prefix() + "&c没有权限"));
                    return true;
                }
                if (args.length < 3) {
                    sender.sendMessage(Text.c(prefix() + "&e用法: /padmin whitelist <add|remove> <玩家>"));
                    return true;
                }
                OfflinePlayer target = resolve(args[2]);
                if (target == null) {
                    sender.sendMessage(Text.c(prefix() + "&c没有找到玩家 " + args[2]));
                    return true;
                }
                boolean add = args[1].equalsIgnoreCase("add") || args[1].equalsIgnoreCase("加入");
                target.setWhitelisted(add);
                plugin.getStore().log(target.getUniqueId(), nameOf(target), "白名单", add ? "加入白名单" : "移出白名单");
                sender.sendMessage(Text.c(prefix() + "&a已" + (add ? "加入" : "移出") + "白名单: &f" + nameOf(target)));
                return true;
            }
            case "wipe" -> {
                if (!sender.hasPermission("padmin.wipe")) {
                    sender.sendMessage(Text.c(prefix() + "&c没有权限"));
                    return true;
                }
                if (args.length < 3 || !args[2].equalsIgnoreCase("confirm")) {
                    sender.sendMessage(Text.c(prefix() + "&c该操作会永久删除玩家全部数据，请追加 confirm 确认:"));
                    sender.sendMessage(Text.c("&7  /padmin wipe <玩家> confirm"));
                    return true;
                }
                OfflinePlayer target = resolve(args[1]);
                if (target == null) {
                    sender.sendMessage(Text.c(prefix() + "&c没有找到玩家 " + args[1]));
                    return true;
                }
                sender.sendMessage(Text.c(prefix() + "&e正在删除 &f" + nameOf(target) + " &e的全部数据…"));
                plugin.getWiper().wipe(target, null, steps -> {
                    for (String step : steps) {
                        sender.sendMessage(Text.c("  " + step));
                    }
                });
                return true;
            }
            default -> {
                sender.sendMessage(Text.c(prefix() + "&e未知子命令: &f" + sub));
                sender.sendMessage(Text.c("&7/padmin - 打开界面  &7/padmin info|ban|unban|kick|whitelist|wipe|reload"));
                return true;
            }
        }
    }

    private String join(String[] args, int from) {
        StringBuilder sb = new StringBuilder();
        for (int i = from; i < args.length; i++) {
            if (sb.length() > 0) {
                sb.append(' ');
            }
            sb.append(args[i]);
        }
        return sb.toString();
    }

    private String realName(OfflinePlayer player) {
        String name = player.getName();
        if (name != null && !name.isEmpty()) {
            return name;
        }
        return plugin.getStore().nameOf(player.getUniqueId());
    }

    private String nameOf(OfflinePlayer player) {
        String name = player.getName();
        if (name != null && !name.isEmpty()) {
            return name;
        }
        PlayerProfileData data = plugin.getStore().get(player.getUniqueId());
        return data != null ? data.displayName() : player.getUniqueId().toString().substring(0, 8);
    }

    @SuppressWarnings("deprecation")
    private OfflinePlayer resolve(String name) {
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
            OfflinePlayer offline = Bukkit.getOfflinePlayer(name);
            if (offline.hasPlayedBefore() || offline.isOnline()) {
                return offline;
            }
            // 允许对尚未进服的玩家名直接封禁/加白名单（用名称列表或离线 UUID 档案）
            return offline;
        } catch (Throwable t) {
            return null;
        }
    }

    private void sendInfo(CommandSender sender, OfflinePlayer target) {
        PlayerProfileData data = plugin.getStore().getOrCreate(target.getUniqueId(), nameOf(target));
        long play = plugin.getTracker().livePlaytime(target.getUniqueId());
        sender.sendMessage(Text.c("&8&m        &r &6玩家档案 &8&m        "));
        sender.sendMessage(Text.c("&7名称: &f" + data.displayName()));
        sender.sendMessage(Text.c("&7UUID: &8" + target.getUniqueId()));
        sender.sendMessage(Text.c("&7状态: " + (target.isOnline() ? "&a在线" : "&7离线")));
        sender.sendMessage(Text.c("&7累计在线: &f" + Text.duration(play)));
        sender.sendMessage(Text.c("&7首次加入: &f" + Text.date(data.firstJoin)));
        sender.sendMessage(Text.c("&7最后在线: &f" + Text.date(data.lastQuit > 0 ? data.lastQuit : data.lastJoin)));
        sender.sendMessage(Text.c("&7封禁: " + (plugin.getPunish().isBanned(target.getUniqueId(), realName(target))
                ? "&c是" : "&a否")));
        sender.sendMessage(Text.c("&7白名单: " + (target.isWhitelisted() ? "&a是" : "&7否")));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            for (String sub : List.of("info", "ban", "unban", "kick", "banip", "unbanip", "playtime",
                    "web", "token", "wipe", "whitelist", "reload")) {
                if (sub.startsWith(args[0].toLowerCase(Locale.ROOT))) {
                    out.add(sub);
                }
            }
            return out;
        }
        if (args.length == 2) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (player.getName().toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT))) {
                    out.add(player.getName());
                }
            }
            return out;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("playtime")) {
            for (String action : List.of("on", "off", "player")) {
                if (action.startsWith(args[1].toLowerCase(Locale.ROOT))) out.add(action);
            }
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("playtime")
                && ("player".equalsIgnoreCase(args[1]) || "p".equalsIgnoreCase(args[1]))) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (player.getName().toLowerCase(Locale.ROOT).startsWith(args[2].toLowerCase(Locale.ROOT))) {
                    out.add(player.getName());
                }
            }
        }
        if (args.length == 4 && args[0].equalsIgnoreCase("playtime")
                && ("player".equalsIgnoreCase(args[1]) || "p".equalsIgnoreCase(args[1]))) {
            out.add("global");
            out.add("off");
            out.add("60");
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("whitelist")) {
            out.add("add");
            out.add("remove");
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("wipe")) {
            out.add("confirm");
        }
        return out;
    }
}
