package com.padmin.util;

/**
 * TPS 读取：
 * - Paper / Purpur / Folia 等有 Server#getTPS 的平台直接取官方值；
 * - Spigot / CraftBukkit 没有该方法，改用自带的 tick 计时器（每 tick 记一次时间戳，取最近 100 tick 的实测值）。
 */
public final class TpsMeter {

    private static final int WINDOW = 100;
    private static long[] stamps = new long[WINDOW];
    private static int cursor;
    private static int filled;

    private TpsMeter() {
    }

    /** 每 tick 调用一次（由 Sched.timer 驱动） */
    public static void tick() {
        synchronized (TpsMeter.class) {
            stamps[cursor] = System.nanoTime();
            cursor = (cursor + 1) % WINDOW;
            if (filled < WINDOW) {
                filled++;
            }
        }
    }

    public static double get() {
        try {
            Object result = org.bukkit.Bukkit.getServer().getClass().getMethod("getTPS").invoke(org.bukkit.Bukkit.getServer());
            if (result instanceof double[] values && values.length > 0) {
                return values[0];
            }
        } catch (Throwable ignored) {
        }
        synchronized (TpsMeter.class) {
            if (filled < 20) {
                return 20.0;
            }
            int oldest = (cursor - filled + WINDOW) % WINDOW;
            int newest = (cursor - 1 + WINDOW) % WINDOW;
            long span = stamps[newest] - stamps[oldest];
            if (span <= 0) {
                return 20.0;
            }
            double tps = (filled - 1) * 1_000_000_000.0 / span;
            return Math.min(20.0, Math.round(tps * 10) / 10.0);
        }
    }
}
