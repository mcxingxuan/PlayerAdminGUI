package com.padmin.util;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.function.Consumer;

/**
 * 调度器适配层。
 * - Spigot / Paper / Purpur：走 BukkitScheduler
 * - Folia：BukkitScheduler 不可用，改用 GlobalRegionScheduler / AsyncScheduler / EntityScheduler
 * 全部通过反射调用，保证同一份 jar 在所有平台都能加载。
 */
public final class Sched {

    private static Plugin plugin;
    private static boolean folia;

    private Sched() {
    }

    public static void init(Plugin plugin) {
        Sched.plugin = plugin;
        Sched.folia = classExists("io.papermc.paper.threadedregions.RegionizedServer")
                || classExists("io.papermc.paper.threadedregions.TickRegionScheduler");
    }

    public static boolean isFolia() {
        return folia;
    }

    /** 主线程 / 全局区域线程 */
    public static void global(Runnable task) {
        if (!folia) {
            Bukkit.getScheduler().runTask(plugin, task);
            return;
        }
        try {
            Object scheduler = call(Bukkit.getServer(), "getGlobalRegionScheduler");
            Method method = find(scheduler.getClass(), "execute", 2);
            method.invoke(scheduler, plugin, task);
        } catch (Throwable t) {
            Bukkit.getScheduler().runTask(plugin, task);
        }
    }

    /** 异步线程 */
    public static void async(Runnable task) {
        if (!folia) {
            Bukkit.getScheduler().runTaskAsynchronously(plugin, task);
            return;
        }
        try {
            Object scheduler = call(Bukkit.getServer(), "getAsyncScheduler");
            Method method = find(scheduler.getClass(), "runNow", 2);
            method.invoke(scheduler, plugin, consumer(task));
        } catch (Throwable t) {
            Bukkit.getScheduler().runTaskAsynchronously(plugin, task);
        }
    }

    /** 延迟任务（单位毫秒） */
    public static void later(Runnable task, long delayMillis) {
        long ticks = Math.max(1L, delayMillis / 50L);
        if (!folia) {
            Bukkit.getScheduler().runTaskLater(plugin, task, ticks);
            return;
        }
        try {
            Object scheduler = call(Bukkit.getServer(), "getGlobalRegionScheduler");
            Method method = find(scheduler.getClass(), "runDelayed", 3);
            method.invoke(scheduler, plugin, consumer(task), ticks);
        } catch (Throwable t) {
            Bukkit.getScheduler().runTaskLater(plugin, task, ticks);
        }
    }

    /** 周期任务（单位 tick） */
    public static void timer(Runnable task, long delayTicks, long periodTicks) {
        if (!folia) {
            Bukkit.getScheduler().runTaskTimer(plugin, task, delayTicks, periodTicks);
            return;
        }
        try {
            Object scheduler = call(Bukkit.getServer(), "getGlobalRegionScheduler");
            Method method = find(scheduler.getClass(), "runAtFixedRate", 4);
            method.invoke(scheduler, plugin, consumer(task), delayTicks, periodTicks);
        } catch (Throwable t) {
            Bukkit.getScheduler().runTaskTimer(plugin, task, delayTicks, periodTicks);
        }
    }

    /** 在玩家所属区域线程执行（Folia 必需） */
    public static void player(Player player, Runnable task) {
        if (player == null) {
            return;
        }
        if (!folia) {
            if (Bukkit.isPrimaryThread()) {
                task.run();
            } else {
                Bukkit.getScheduler().runTask(plugin, task);
            }
            return;
        }
        try {
            Object scheduler = call(player, "getScheduler");
            Method method = find(scheduler.getClass(), "run", 3);
            method.invoke(scheduler, plugin, consumer(task), (Runnable) null);
        } catch (Throwable t) {
            global(task);
        }
    }


    /** 踢出玩家：Folia 必须在玩家所属区域线程执行，否则抛 IllegalStateException */
    public static void kick(Player player, String message) {
        if (player == null) {
            return;
        }
        if (!folia) {
            player.kickPlayer(message);
            return;
        }
        player(player, () -> player.kickPlayer(message));
    }

    // ---------------- 反射工具 ----------------

    private static boolean classExists(String name) {
        try {
            Class.forName(name);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static Object call(Object target, String methodName) throws Exception {
        Method method = find(target.getClass(), methodName, 0);
        return method.invoke(target);
    }

    /** 按名字 + 参数个数找方法，优先匹配可赋值的参数类型 */
    private static Method find(Class<?> type, String name, int params) throws NoSuchMethodException {
        Method fallback = null;
        for (Method method : type.getMethods()) {
            if (!method.getName().equals(name) || method.getParameterCount() != params) {
                continue;
            }
            Class<?>[] types = method.getParameterTypes();
            boolean compatible = true;
            for (int i = 0; i < params; i++) {
                Class<?> expected = types[i];
                if (expected.isPrimitive()) {
                    if (expected == long.class || expected == int.class) {
                        continue;
                    }
                    compatible = false;
                    break;
                }
                if (i == 0 && !expected.isAssignableFrom(Plugin.class) && expected != Object.class) {
                    compatible = false;
                    break;
                }
            }
            if (compatible) {
                return method;
            }
            if (fallback == null) {
                fallback = method;
            }
        }
        if (fallback != null) {
            return fallback;
        }
        throw new NoSuchMethodException(type.getName() + "#" + name + "/" + params);
    }

    @SuppressWarnings("unchecked")
    private static Consumer<Object> consumer(Runnable task) {
        return ignored -> task.run();
    }
}
