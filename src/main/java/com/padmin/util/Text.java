package com.padmin.util;

import org.bukkit.ChatColor;

import java.text.SimpleDateFormat;
import java.util.Date;

/** 纯 Spigot API 的文本工具，Paper / Purpur / Folia / Spigot 通用 */
public final class Text {

    private Text() {
    }

    /** 把 & 颜色代码转成 § 代码 */
    public static String color(String s) {
        String raw = s == null ? "" : s;
        // 已经用 § 上过色的文本通常夹着玩家名/备注/聊天内容，不再做机器翻译
        if (raw.indexOf('§') >= 0) {
            return ChatColor.translateAlternateColorCodes('&', raw);
        }
        return ChatColor.translateAlternateColorCodes('&', Lang.t(raw));
    }

    /** 只转换颜色代码，不做语言翻译（用于玩家自定义显示名）。 */
    public static String colorRaw(String s) {
        return ChatColor.translateAlternateColorCodes('&', s == null ? "" : s);
    }

    /** 兼容旧调用名 */
    public static String c(String s) {
        return color(s);
    }

    /** 去掉颜色代码（踢出界面、控制台日志用） */
    public static String strip(String s) {
        if (s == null) {
            return "";
        }
        return ChatColor.stripColor(color(s));
    }

    /** 毫秒 -> 当前语言时长 */
    public static String duration(long ms) {
        return Lang.duration(ms);
    }

    /** 时间戳 -> 日期字符串 */
    public static String date(long epochMillis) {
        if (epochMillis <= 0) {
            return "—";
        }
        return new SimpleDateFormat("yyyy-MM-dd HH:mm").format(new Date(epochMillis));
    }

    /** 距现在多久 */
    public static String ago(long epochMillis) {
        return Lang.ago(epochMillis);
    }

    /** 截断字符串 */
    public static String cut(String s, int max) {
        if (s == null) {
            return "";
        }
        String cleaned = s.replace('\n', ' ').replace('\r', ' ').replace('|', '/');
        return cleaned.length() <= max ? cleaned : cleaned.substring(0, max) + "…";
    }

    /** 坐标格式化 */
    public static String loc(String world, double x, double y, double z) {
        return world + " (" + (int) x + ", " + (int) y + ", " + (int) z + ")";
    }
}
