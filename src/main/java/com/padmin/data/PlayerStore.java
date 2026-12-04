package com.padmin.data;

import com.padmin.PlayerAdminPlugin;
import com.padmin.util.Text;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * 玩家档案存储：每个玩家一个 YAML 文件（plugins/PlayerAdminGUI/players/&lt;uuid&gt;.yml）
 * 写入在单独线程执行，避免主线程卡顿。
 */
public class PlayerStore {

    private final PlayerAdminPlugin plugin;
    private final File dir;
    private final java.util.Map<UUID, PlayerProfileData> data = new ConcurrentHashMap<>();
    private final java.util.Set<UUID> dirty = ConcurrentHashMap.newKeySet();
    private final java.util.Map<String, UUID> nameIndex = new ConcurrentHashMap<>();
    private final java.util.Map<UUID, Long> lastLogSave = new ConcurrentHashMap<>();
    private final ExecutorService io = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "PlayerAdmin-IO");
        t.setDaemon(true);
        return t;
    });

    public PlayerStore(PlayerAdminPlugin plugin) {
        this.plugin = plugin;
        this.dir = new File(plugin.getDataFolder(), "players");
    }

    // ---------------- 读取 ----------------

    public void load() {
        if (!dir.exists() && !dir.mkdirs()) {
            plugin.getLogger().warning("无法创建数据目录: " + dir.getAbsolutePath());
        }
        File[] files = dir.listFiles((d, n) -> n.toLowerCase().endsWith(".yml"));
        if (files == null) {
            return;
        }
        int loaded = 0;
        for (File file : files) {
            String id = file.getName().substring(0, file.getName().length() - 4);
            try {
                UUID uuid = UUID.fromString(id);
                YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
                PlayerProfileData p = new PlayerProfileData(uuid, y.getString("name", ""));
                p.firstJoin = y.getLong("first-join", 0L);
                p.lastJoin = y.getLong("last-join", 0L);
                p.lastQuit = y.getLong("last-quit", 0L);
                p.playtimeMs = y.getLong("playtime", 0L);
                p.joins = y.getInt("joins", 0);
                p.lastIp = y.getString("last-ip", "");
                p.lastPos = y.getString("last-pos", "");
                p.note = y.getString("note", "");
                p.restUntil = y.getLong("rest-until", 0L);
                p.playLimitCustom = y.getBoolean("play-limit-custom", false);
                p.playLimitMinutes = Math.max(0, y.getInt("play-limit-minutes", 0));
                p.playRestMinutes = Math.max(0, y.getInt("play-rest-minutes", 0));
                for (String raw : y.getStringList("events")) {
                    EventRecord r = EventRecord.parse(raw);
                    if (r != null) {
                        p.events.add(r);
                    }
                }
                data.put(uuid, p);
                indexName(p);
                loaded++;
            } catch (Exception ex) {
                plugin.getLogger().warning("读取玩家档案失败 " + file.getName() + ": " + ex.getMessage());
            }
        }
        plugin.getLogger().info("已载入 " + loaded + " 个玩家档案");
    }

    public PlayerProfileData get(UUID uuid) {
        return data.get(uuid);
    }

    public PlayerProfileData getOrCreate(UUID uuid, String name) {
        PlayerProfileData p = data.get(uuid);
        if (p == null) {
            PlayerProfileData created = new PlayerProfileData(uuid, name);
            PlayerProfileData old = data.putIfAbsent(uuid, created);
            p = old != null ? old : created;
        }
        if (name != null && !name.isEmpty()) {
            synchronized (p) {
                if (!name.equals(p.name)) {
                    removeName(p.name, uuid);
                    p.name = name;
                    indexName(p);
                    markDirty(uuid);
                }
            }
        }
        return p;
    }

    /** 取玩家的真实用户名；没有则返回 null（不会用 UUID 冒充名字） */
    public String nameOf(UUID uuid) {
        PlayerProfileData p = data.get(uuid);
        if (p != null && p.name != null && !p.name.isEmpty()) {
            return p.name;
        }
        String name = plugin.getServer().getOfflinePlayer(uuid).getName();
        return name == null || name.isEmpty() ? null : name;
    }

    public PlayerProfileData getByName(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        UUID indexed = nameIndex.get(name.toLowerCase(Locale.ROOT));
        if (indexed != null) {
            PlayerProfileData p = data.get(indexed);
            if (p != null && name.equalsIgnoreCase(p.name)) {
                return p;
            }
        }
        // 索引可能因旧档案或并发改名短暂失准，回退一次线性查找并修正索引
        for (PlayerProfileData p : data.values()) {
            if (name.equalsIgnoreCase(p.name)) {
                indexName(p);
                return p;
            }
        }
        // 兼容在线但尚未建档的玩家
        org.bukkit.entity.Player online = plugin.getServer().getPlayerExact(name);
        if (online != null) {
            return getOrCreate(online.getUniqueId(), online.getName());
        }
        return null;
    }

    private void indexName(PlayerProfileData p) {
        if (p == null || p.name == null || p.name.isBlank()) {
            return;
        }
        nameIndex.put(p.name.toLowerCase(Locale.ROOT), p.uuid);
    }

    private void removeName(String name, UUID uuid) {
        if (name == null || name.isBlank()) {
            return;
        }
        nameIndex.remove(name.toLowerCase(Locale.ROOT), uuid);
    }

    public Collection<PlayerProfileData> all() {
        return data.values();
    }

    public List<PlayerProfileData> sortedByRecent() {
        List<PlayerProfileData> list = new ArrayList<>(data.values());
        list.sort(Comparator.comparingLong((PlayerProfileData p) -> Math.max(p.lastJoin, p.lastQuit)).reversed());
        return list;
    }

    public int size() {
        return data.size();
    }

    // ---------------- 写入 ----------------

    public void markDirty(UUID uuid) {
        dirty.add(uuid);
    }

    public void saveAsync(UUID uuid) {
        PlayerProfileData p = data.get(uuid);
        if (p == null) {
            return;
        }
        YamlConfiguration y = toYaml(p);
        File file = new File(dir, uuid + ".yml");
        submit(() -> write(y, file));
    }

    /** 统一提交写盘任务；写线程已关闭时退回同步写，避免丢数据或抛出拒绝异常。 */
    private void submit(Runnable task) {
        try {
            io.submit(task);
        } catch (java.util.concurrent.RejectedExecutionException e) {
            task.run();
        }
    }

    /** 定时任务调用：只写有变化的档案 */
    public void flushDirty() {
        for (UUID uuid : new ArrayList<>(dirty)) {
            dirty.remove(uuid);
            saveAsync(uuid);
        }
    }

    public void saveAllNow() {
        // 先停止写线程并把排队中的旧快照跑完，再用最新数据覆盖写盘，
        // 否则旧快照可能最后落盘，把最新数据覆盖掉。
        io.shutdown();
        try {
            io.awaitTermination(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        for (PlayerProfileData p : data.values()) {
            write(toYaml(p), new File(dir, p.uuid + ".yml"));
        }
        dirty.clear();
        plugin.getLogger().info("玩家档案已保存");
    }

    public void delete(UUID uuid) {
        PlayerProfileData removed = data.remove(uuid);
        if (removed != null) {
            removeName(removed.name, uuid);
        }
        dirty.remove(uuid);
        lastLogSave.remove(uuid);
        final File file = new File(dir, uuid + ".yml");
        // 交给写线程按顺序执行：先跑完已排队的旧快照，再删文件，
        // 否则删档后旧快照落盘会把档案"复活"。
        submit(() -> {
            if (file.exists() && !file.delete()) {
                plugin.getLogger().warning("删除玩家档案失败: " + file.getAbsolutePath());
            }
        });
    }

    private void write(YamlConfiguration y, File file) {
        try {
            y.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("保存玩家档案失败 " + file.getName() + ": " + e.getMessage());
        }
    }

    private YamlConfiguration toYaml(PlayerProfileData p) {
        YamlConfiguration y = new YamlConfiguration();
        y.set("name", p.name);
        y.set("first-join", p.firstJoin);
        y.set("last-join", p.lastJoin);
        y.set("last-quit", p.lastQuit);
        y.set("playtime", p.playtimeMs);
        y.set("joins", p.joins);
        y.set("last-ip", p.lastIp);
        y.set("last-pos", p.lastPos);
        y.set("note", p.note);
        y.set("rest-until", p.restUntil);
        y.set("play-limit-custom", p.playLimitCustom);
        y.set("play-limit-minutes", p.playLimitMinutes);
        y.set("play-rest-minutes", p.playRestMinutes);
        List<String> events = new ArrayList<>(p.events.size());
        for (EventRecord r : p.events) {
            events.add(r.serialize());
        }
        y.set("events", events);
        return y;
    }

    // ---------------- 行为记录 ----------------

    public void log(UUID uuid, String name, String type, String detail) {
        PlayerProfileData p = getOrCreate(uuid, name);
        p.addEvent(new EventRecord(System.currentTimeMillis(), type, Text.cut(detail, 100)),
                plugin.getSettings().maxEvents);
        markDirty(uuid);
        // 行为记录接近实时落盘：同一玩家最多 1.5 秒写一次，避免高频方块事件打爆磁盘
        long now = System.currentTimeMillis();
        Long last = lastLogSave.get(uuid);
        if (last == null || now - last >= 1500L) {
            lastLogSave.put(uuid, now);
            saveAsync(uuid);
        }
    }
}
