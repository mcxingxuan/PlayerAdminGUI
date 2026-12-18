package com.padmin.api;

/** 极简 JSON 写入工具（只用来拼装响应，不做解析） */
public final class Json {

    private Json() {
    }

    public static String esc(String s) {
        if (s == null) {
            return "null";
        }
        StringBuilder sb = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }

    public static String str(String s) {
        return s == null ? "null" : "\"" + esc(s) + "\"";
    }

    public static String arr(java.util.List<String> items) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(str(items.get(i)));
        }
        return sb.append(']').toString();
    }

    public static String num(long v) {
        return Long.toString(v);
    }

    public static String bool(boolean v) {
        return v ? "true" : "false";
    }
}
