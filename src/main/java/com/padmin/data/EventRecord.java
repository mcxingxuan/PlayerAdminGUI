package com.padmin.data;

/** 一条玩家行为记录 */
public final class EventRecord {

    public final long time;
    public final String type;
    public final String detail;

    public EventRecord(long time, String type, String detail) {
        this.time = time;
        this.type = type;
        this.detail = detail == null ? "" : detail;
    }

    public static EventRecord parse(String raw) {
        if (raw == null) {
            return null;
        }
        String[] p = raw.split("\\|", 3);
        if (p.length < 3) {
            return null;
        }
        try {
            return new EventRecord(Long.parseLong(p[0]), p[1], p[2]);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public String serialize() {
        // parse 只切前两个分隔符，detail 里的 | 可以原样保留，不必破坏原始日志
        return time + "|" + type + "|" + detail.replace('\n', ' ').replace('\r', ' ');
    }

    public String display() {
        return "&7[&f" + timeText() + "&7] " + "&e" + type + " &7» &f" + detail;
    }

    private String timeText() {
        return new java.text.SimpleDateFormat("MM-dd HH:mm").format(new java.util.Date(time));
    }
}
