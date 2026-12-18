package com.padmin.gui;

import com.padmin.PlayerAdminPlugin;
import com.padmin.data.EventRecord;
import com.padmin.data.PlayerProfileData;
import com.padmin.manager.PunishManager;
import com.padmin.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/** 单个玩家的详情与管理操作 */
public class PlayerDetailGui extends Menu {

    private final UUID uuid;
    private final OfflinePlayer offline;
    private final String targetName;
    private final PlayerProfileData data;

    public PlayerDetailGui(PlayerAdminPlugin plugin, Player viewer, Menu parent, UUID uuid, String name) {
        super(plugin, viewer, parent, 54, "&8玩家详情");
        this.uuid = uuid;
        this.offline = Bukkit.getOfflinePlayer(uuid);
        String resolved = name;
        if ((resolved == null || resolved.isEmpty()) && offline.getName() != null) {
            resolved = offline.getName();
        }
        if (resolved == null || resolved.isEmpty()) {
            resolved = uuid.toString().substring(0, 8);
        }
        this.targetName = resolved;
        this.data = plugin.getStore().getOrCreate(uuid, resolved);
    }

    @Override
    protected void render() {
        fillBorder();
        Player online = offline.getPlayer();
        boolean isOnline = online != null && online.isOnline();
        long play = plugin.getTracker().livePlaytime(uuid);
        PunishManager.BanInfo ban = findBan();
        boolean whitelisted = offline.isWhitelisted();
        boolean op = offline.isOp();

        set(0, Items.head(offline, com.padmin.util.Text.color(isOnline ? "&a" : "&7") + data.displayName(),
                List.of(isOnline ? "&a● 在线" : "&7○ 离线", "&8" + uuid)));

        List<String> info = new ArrayList<>();
        info.add(com.padmin.util.Text.color("&7名称: &f") + data.displayName());
        info.add("&7UUID: &8" + uuid);
        info.add("&7状态: " + (isOnline ? "&a在线" : "&7离线"));
        info.add("&7首次加入: &f" + Text.date(data.firstJoin) + " &7(" + Text.ago(data.firstJoin) + ")");
        info.add("&7最后在线: &f" + (isOnline ? "现在"
                : Text.date(data.lastQuit > 0 ? data.lastQuit : data.lastJoin)));
        info.add("&7累计在线: &f" + Text.duration(play));
        info.add("&7进服次数: &f" + data.joins);
        info.add("&7IP: &f" + (data.lastIp == null || data.lastIp.isEmpty() ? "—" : data.lastIp));
        if (data.lastPos != null && !data.lastPos.isEmpty()) {
            info.add(com.padmin.util.Text.color("&7最后位置: &f") + data.lastPos);
        }
        if (isOnline) {
            info.add("&7等级: &fLv." + online.getLevel());
            info.add("&7血量: &f" + Math.round(online.getHealth()));
            info.add("&7模式: &f" + online.getGameMode().name());
        }
        info.add(com.padmin.util.Text.color("&7封禁: ") + (ban == null ? com.padmin.util.Text.color("&a否")
                : com.padmin.util.Text.color("&c是 &7(") + (ban.reason == null ? com.padmin.util.Text.color("无原因") : ban.reason)
                + com.padmin.util.Text.color(" / ") + com.padmin.util.Text.color(ban.expireText()) + ")"));
        info.add("&7白名单: " + (whitelisted ? "&a是" : "&7否") + "    &7OP: " + (op ? "&a是" : "&7否"));
        if (data.note != null && !data.note.isEmpty()) {
            info.add(com.padmin.util.Text.color("&7备注: &f") + data.note);
        }
        set(4, Items.make(Material.PAPER, "&e&l玩家档案", info));

        set(9, Items.make(Material.ENDER_PEARL, "&b传送",
                isOnline ? List.of("&7传送到该玩家所在位置") : List.of("&7玩家不在线，无法传送")));

        set(10, Items.make(Material.LEATHER_BOOTS, "&e踢出", List.of(
                "&7将该玩家踢下线",
                "&8Shift+点击 可自定义原因")));

        set(11, Items.make(Material.IRON_BARS, "&c封禁", List.of(
                "&7封禁并踢出该玩家",
                "&7可设置时长与原因")));

        set(12, Items.make(Material.LIME_DYE, "&a解除封禁",
                ban == null ? List.of("&7该玩家未被封禁") : List.of("&7点击解除封禁")));

        set(13, Items.make(whitelisted ? Material.WHITE_WOOL : Material.GRAY_WOOL,
                whitelisted ? "&f白名单: &a已加入" : "&f白名单: &7未加入",
                List.of("&7点击切换白名单状态")));

        set(14, Items.make(Material.COMMAND_BLOCK, op ? "&6OP: &a已开启" : "&6OP: &7已关闭",
                List.of("&7点击切换 OP 状态")));

        set(15, Items.make(Material.CLOCK, "&d游戏模式",
                isOnline ? List.of("&7当前: &f" + online.getGameMode().name(), "&7点击切换下一个模式")
                        : List.of("&7玩家不在线")));

        set(16, Items.make(Material.CHEST, "&6清空背包",
                isOnline ? List.of("&7清空背包 / 装备 / 末影箱", "&7经验与进度保留")
                        : List.of("&7玩家不在线")));

        set(17, Items.make(Material.TNT, "&4&l删除数据",
                List.of("&7彻底删除该玩家的全部数据", "&7包含背包/进度/登录插件/白名单", "&c不可恢复")));

        set(27, Items.make(Material.WRITTEN_BOOK, "&d最近动态", List.of(
                "&7共 &f" + data.events.size() + " &7条记录",
                "&7查看该玩家在服内的行为")));

        set(28, Items.make(Material.NAME_TAG, "&b备注", List.of(
                data.note == null || data.note.isEmpty() ? "&7点击添加管理员备注"
                        : com.padmin.util.Text.color("&7当前: &f") + data.note)));

        set(36, Items.make(Material.REDSTONE_TORCH, "&a刷新", List.of("&7重新读取最新信息")));
        set(45, backButton());
    }

    @Override
    public void onClick(InventoryClickEvent event) {
        int slot = event.getRawSlot();
        if (slot == 45) {
            back();
            return;
        }
        if (slot == 36) {
            refresh();
            return;
        }
        if (slot == 27) {
            openLog();
            return;
        }
        if (slot == 28) {
            if (!hasPerm("padmin.manage")) {
                return;
            }
            plugin.getChatInput().request(viewer, "&e请输入备注（仅管理员可见）", input -> {
                data.note = Text.cut(input, 80);
                plugin.getStore().markDirty(uuid);
                viewer.sendMessage(Text.c(plugin.getSettings().prefix + "&a备注已保存"));
                new PlayerDetailGui(plugin, viewer, parent, uuid, targetName).open();
            });
            return;
        }
        if (slot == 9) {
            if (!hasPerm("padmin.manage")) {
                return;
            }
            Player target = Bukkit.getPlayer(uuid);
            if (target == null) {
                viewer.sendMessage(Text.c(plugin.getSettings().prefix + "&c玩家不在线"));
                return;
            }
            viewer.closeInventory();
            viewer.teleport(target.getLocation());
            viewer.sendMessage(Text.c(plugin.getSettings().prefix + "&a已传送到 &f" + target.getName()));
            return;
        }
        if (slot == 10) {
            if (!hasPerm("padmin.manage")) {
                return;
            }
            Player target = Bukkit.getPlayer(uuid);
            if (target == null) {
                viewer.sendMessage(Text.c(plugin.getSettings().prefix + "&c玩家不在线"));
                return;
            }
            if (event.isShiftClick()) {
                Player finalTarget = target;
                plugin.getChatInput().request(viewer, "&e请输入踢出原因", input -> {
                    plugin.getPunish().kick(finalTarget, input);
                    plugin.getStore().log(uuid, targetName, "踢出", input);
                    viewer.sendMessage(Text.c(plugin.getSettings().prefix + "&a已踢出 &f" + targetName + " &7(" + input + ")"));
                });
            } else {
                plugin.getPunish().kick(target, "被管理员踢出");
                plugin.getStore().log(uuid, targetName, "踢出", "被管理员踢出");
                viewer.sendMessage(Text.c(plugin.getSettings().prefix + "&a已踢出 &f" + targetName));
            }
            return;
        }
        if (slot == 11) {
            if (!hasPerm("padmin.manage")) {
                return;
            }
            new BanGui(plugin, viewer, this, offline).open();
            return;
        }
        if (slot == 12) {
            if (!hasPerm("padmin.manage")) {
                return;
            }
            if (findBan() == null) {
                viewer.sendMessage(Text.c(plugin.getSettings().prefix + "&7该玩家未被封禁"));
                return;
            }
            boolean ok = plugin.getPunish().unban(offline);
            plugin.getStore().log(uuid, targetName, "解禁", ok ? "管理员解除封禁" : "解禁失败");
            viewer.sendMessage(Text.c(plugin.getSettings().prefix + (ok ? "&a已解除 &f" + targetName + " &a的封禁" : "&c解禁失败")));
            refresh();
            return;
        }
        if (slot == 13) {
            if (!hasPerm("padmin.manage")) {
                return;
            }
            boolean next = !offline.isWhitelisted();
            offline.setWhitelisted(next);
            plugin.getStore().log(uuid, targetName, "白名单", next ? "加入白名单" : "移出白名单");
            viewer.sendMessage(Text.c(plugin.getSettings().prefix + "&a白名单已" + (next ? "加入" : "移出") + " &f" + targetName));
            refresh();
            return;
        }
        if (slot == 14) {
            if (!hasPerm("padmin.manage")) {
                return;
            }
            boolean next = !offline.isOp();
            offline.setOp(next);
            plugin.getStore().log(uuid, targetName, "OP", next ? "获得 OP" : "移除 OP");
            viewer.sendMessage(Text.c(plugin.getSettings().prefix + "&a已" + (next ? "给予" : "移除") + " &f" + targetName + " &a的 OP"));
            refresh();
            return;
        }
        if (slot == 15) {
            if (!hasPerm("padmin.manage")) {
                return;
            }
            Player target = Bukkit.getPlayer(uuid);
            if (target == null) {
                viewer.sendMessage(Text.c(plugin.getSettings().prefix + "&c玩家不在线"));
                return;
            }
            GameMode next = switch (target.getGameMode()) {
                case SURVIVAL -> GameMode.CREATIVE;
                case CREATIVE -> GameMode.ADVENTURE;
                case ADVENTURE -> GameMode.SPECTATOR;
                default -> GameMode.SURVIVAL;
            };
            target.setGameMode(next);
            plugin.getStore().log(uuid, targetName, "管理", "游戏模式改为 " + next.name());
            viewer.sendMessage(Text.c(plugin.getSettings().prefix + "&a已将 &f" + targetName + " &a的游戏模式改为 &f" + next.name()));
            refresh();
            return;
        }
        if (slot == 16) {
            if (!hasPerm("padmin.manage")) {
                return;
            }
            final Player target = Bukkit.getPlayer(uuid);
            if (target == null) {
                viewer.sendMessage(Text.c(plugin.getSettings().prefix + "&c玩家不在线"));
                return;
            }
            new ConfirmGui(plugin, viewer, this, "&c清空背包", List.of(
                    "&7将清空 &f" + targetName + " &7的:",
                    "&8· 背包物品",
                    "&8· 装备栏",
                    "&8· 末影箱",
                    "&7经验与进度不受影响"
            ), () -> {
                target.getInventory().clear();
                try {
                    target.getEnderChest().clear();
                } catch (Throwable ignored) {
                }
                plugin.getStore().log(uuid, targetName, "管理", "管理员清空背包");
                viewer.sendMessage(Text.c(plugin.getSettings().prefix + "&a已清空 &f" + targetName + " &a的背包"));
            }).open();
            return;
        }
        if (slot == 17) {
            if (!hasPerm("padmin.wipe")) {
                return;
            }
            new ConfirmGui(plugin, viewer, this, "&4&l删除 &f" + targetName + " &4&l的全部数据", List.of(
                    "&7即将永久删除:",
                    "&8· 原版 playerdata（背包/经验/末影箱/位置）",
                    "&8· advancements 进度 / stats 统计",
                    "&8· 白名单 / 封禁记录",
                    "&8· AuthMe 等登录插件账号",
                    "&8· SimpleBot 中该玩家的数据",
                    "&8· 本插件内的玩家档案",
                    "",
                    "&c该操作不可恢复！"
            ), () -> plugin.getWiper().wipe(offline, viewer, steps ->
                    new ResultGui(plugin, viewer, parent, "&8删除结果 · " + targetName, steps).open()
            )).open();
            return;
        }
    }

    private void openLog() {
        List<String> lines = new ArrayList<>();
        SimpleDateFormat format = new SimpleDateFormat("MM-dd HH:mm");
        for (EventRecord record : data.events) {
            lines.add(com.padmin.util.Text.color("&7[") + format.format(new Date(record.time))
                    + com.padmin.util.Text.color("] &e") + com.padmin.util.Text.color(record.type)
                    + com.padmin.util.Text.color(" &7» &f") + record.detail);
        }
        if (lines.isEmpty()) {
            lines.add("&7暂无记录");
        }
        new LogGui(plugin, viewer, this, com.padmin.util.Text.color("&8动态 · ") + data.displayName(), lines).open();
    }

    private PunishManager.BanInfo findBan() {
        for (PunishManager.BanInfo info : plugin.getPunish().entries()) {
            if (info.uuid != null && info.uuid.equals(uuid)) {
                return info;
            }
            if (info.name != null && info.name.equalsIgnoreCase(targetName)) {
                return info;
            }
        }
        return null;
    }

    private boolean hasPerm(String permission) {
        if (viewer.hasPermission(permission)) {
            return true;
        }
        noPermission(permission);
        return false;
    }
}
