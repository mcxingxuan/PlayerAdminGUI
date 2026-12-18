package com.padmin.util;

import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 轻量语言层：语言包放在 plugins/PlayerAdminGUI/lang/<code>.yml。
 * 键是中文原文片段，值是目标语言；服务端 GUI 和网页端共用同一套语言包。
 */
public final class Lang {

    public static final String ZH = "zh_cn";
    public static final String EN = "en_us";
    public static final List<String> CODES = List.of(ZH, EN, "fr_fr", "ru_ru", "es_es", "ar_sa");

    /** 语言包版本标记：jar 内的包版本高于磁盘文件时整包替换，保证译文随插件升级。 */
    private static final String PACK_KEY = "#pack";

    private static volatile String code = ZH;
    private static volatile List<Map.Entry<String, String>> entries = List.of();
    private static volatile Map<String, String> current = Map.of();

    private Lang() {
    }

    public static String normalize(String value) {
        if (value == null) {
            return ZH;
        }
        String v = value.trim().toLowerCase(Locale.ROOT).replace('-', '_');
        switch (v) {
            case "zh": case "zh_cn": case "cn": case "chinese": return ZH;
            case "en": case "en_us": case "english": return EN;
            case "fr": case "fr_fr": case "french": return "fr_fr";
            case "ru": case "ru_ru": case "russian": return "ru_ru";
            case "es": case "es_es": case "spanish": return "es_es";
            case "ar": case "ar_sa": case "arabic": return "ar_sa";
            default: return ZH;
        }
    }

    public static String code() {
        return code;
    }

    public static boolean isZh() {
        return ZH.equals(code);
    }

    public static boolean isRtl() {
        return "ar_sa".equals(code);
    }

    /** 六种语言的原生名称，用于语言选择菜单。 */
    public static String nativeName(String c) {
        return switch (normalize(c)) {
            case EN -> "English";
            case "fr_fr" -> "Français";
            case "ru_ru" -> "Русский";
            case "es_es" -> "Español";
            case "ar_sa" -> "العربية";
            default -> "中文";
        };
    }

    public static String next(String c) {
        String n = normalize(c);
        int i = CODES.indexOf(n);
        return CODES.get((i + 1) % CODES.size());
    }

    public static void load(JavaPlugin plugin, String lang) {
        String active = normalize(lang);
        Map<String, String> en = read(plugin, EN);
        Map<String, String> target = ZH.equals(active) ? Map.of() : read(plugin, active);
        Map<String, String> merged = new LinkedHashMap<>(en);
        merged.putAll(target);
        current = merged;
        List<Map.Entry<String, String>> list = new ArrayList<>(merged.entrySet());
        list.sort(Comparator.comparingInt((Map.Entry<String, String> e) -> e.getKey().length()).reversed());
        entries = list;
        code = active;
    }

    /** 供网页端读取语言包（非中文时自动带英文兜底，避免出现中文残留）。 */
    public static Map<String, String> dictionary(JavaPlugin plugin, String lang) {
        String active = normalize(lang);
        if (ZH.equals(active)) {
            return Map.of();
        }
        Map<String, String> en = read(plugin, EN);
        Map<String, String> target = read(plugin, active);
        Map<String, String> merged = new LinkedHashMap<>(en);
        merged.putAll(target);
        return merged;
    }

    /** 翻译整段文本：先精确命中，再按最长片段替换，保留 & 颜色代码。 */
    public static String t(String text) {
        if (text == null || text.isEmpty() || isZh()) {
            return text;
        }
        // 语言包键都是中文短语；纯 ASCII 文本（玩家名、ID、数字）直接返回，避免无意义扫描
        if (!hasCjk(text)) {
            return text;
        }
        String exact = current.get(text);
        if (exact != null) {
            return exact;
        }
        String out = text;
        for (Map.Entry<String, String> e : entries) {
            if (out.contains(e.getKey())) {
                out = out.replace(e.getKey(), e.getValue());
            }
        }
        return out;
    }

    private static boolean hasCjk(String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= 0x4E00 && c <= 0x9FFF) {
                return true;
            }
        }
        return false;
    }

    public static String duration(long ms) {
        if (ms <= 0) {
            return isZh() ? "0 分钟" : unit("m", 0);
        }
        long totalSec = ms / 1000L;
        long days = totalSec / 86400L;
        long hours = (totalSec % 86400L) / 3600L;
        long minutes = (totalSec % 3600L) / 60L;
        if (days > 0) {
            return unit("d", days) + " " + unit("h", hours);
        }
        if (hours > 0) {
            return unit("h", hours) + " " + unit("m", minutes);
        }
        if (minutes > 0) {
            return unit("m", minutes);
        }
        return unit("s", totalSec);
    }

    public static String ago(long epochMillis) {
        if (epochMillis <= 0) {
            return "—";
        }
        long diff = System.currentTimeMillis() - epochMillis;
        if (isZh()) {
            if (diff < 60_000L) return "刚刚";
            if (diff < 3_600_000L) return (diff / 60_000L) + " 分钟前";
            if (diff < 86_400_000L) return (diff / 3_600_000L) + " 小时前";
            return (diff / 86_400_000L) + " 天前";
        }
        if (diff < 60_000L) return switch (code) {
            case "fr_fr" -> "à l'instant";
            case "ru_ru" -> "только что";
            case "es_es" -> "ahora";
            case "ar_sa" -> "الآن";
            default -> "just now";
        };
        if (diff < 3_600_000L) return unit("m", diff / 60_000L) + " " + switch (code) {
            case "fr_fr" -> "il y a";
            case "ru_ru" -> "назад";
            case "es_es" -> "hace";
            case "ar_sa" -> "منذ";
            default -> "ago";
        };
        if (diff < 86_400_000L) return unit("h", diff / 3_600_000L) + " " + switch (code) {
            case "fr_fr" -> "il y a";
            case "ru_ru" -> "назад";
            case "es_es" -> "hace";
            case "ar_sa" -> "منذ";
            default -> "ago";
        };
        return unit("d", diff / 86_400_000L) + " " + switch (code) {
            case "fr_fr" -> "il y a";
            case "ru_ru" -> "назад";
            case "es_es" -> "hace";
            case "ar_sa" -> "منذ";
            default -> "ago";
        };
    }

    private static String unit(String kind, long n) {
        return switch (code) {
            case "fr_fr" -> n + switch (kind) {
                case "d" -> " j";
                case "h" -> " h";
                case "m" -> " min";
                default -> " s";
            };
            case "ru_ru" -> n + switch (kind) {
                case "d" -> " д";
                case "h" -> " ч";
                case "m" -> " мин";
                default -> " с";
            };
            case "es_es" -> n + switch (kind) {
                case "d" -> " d";
                case "h" -> " h";
                case "m" -> " min";
                default -> " s";
            };
            case "ar_sa" -> n + switch (kind) {
                case "d" -> " ي";
                case "h" -> " س";
                case "m" -> " د";
                default -> " ث";
            };
            default -> n + switch (kind) {
                case "d" -> "d";
                case "h" -> "h";
                case "m" -> "m";
                default -> "s";
            };
        };
    }

    private static Map<String, String> read(JavaPlugin plugin, String c) {
        String code = normalize(c);
        if (ZH.equals(code)) {
            return Map.of();
        }
        // 先读 jar 内置的默认包，再用服务器上的同名文件覆盖：
        // 这样老服务器升级后不会因为旧语言包缺新词条而出现中文残留。
        Map<String, String> jar = readJar(plugin, code);
        String jarPack = jar.remove(PACK_KEY);
        Map<String, String> map = new LinkedHashMap<>(jar);
        File file = new File(plugin.getDataFolder(), "lang/" + code + ".yml");
        if (!file.isFile()) {
            try {
                plugin.saveResource("lang/" + code + ".yml", false);
            } catch (Throwable ignored) {
            }
        }
        Map<String, String> disk = new LinkedHashMap<>();
        String diskPack = null;
        if (file.isFile()) {
            // 注意：不能用 Bukkit 的 YamlConfiguration —— 它把键里的 "." 当作节点分隔符，
            // 语言包中带句号的中文键（如 "&7等级: &fLv."）会让整份包加载异常、词条全丢。
            // 这里直接用 SnakeYAML 读成扁平 Map，键原样保留。
            try (java.io.Reader reader = new java.io.InputStreamReader(
                    new java.io.FileInputStream(file), java.nio.charset.StandardCharsets.UTF_8)) {
                Object root = new org.yaml.snakeyaml.Yaml().load(reader);
                if (root instanceof Map<?, ?> data) {
                    for (Map.Entry<?, ?> e : data.entrySet()) {
                        if (e.getKey() == null || e.getValue() == null) {
                            continue;
                        }
                        String key = String.valueOf(e.getKey());
                        String value = String.valueOf(e.getValue());
                        if (key.isEmpty()) {
                            continue;
                        }
                        if (PACK_KEY.equals(key)) {
                            diskPack = value;
                        } else if (!key.startsWith("#")) {
                            disk.put(key, value);
                        }
                    }
                }
            } catch (Throwable t) {
                plugin.getLogger().warning("语言包 " + code + ".yml 解析失败: " + t);
            }
        }
        // 语言包升级：jar 里带的包版本与磁盘上的不一致时，用 jar 的新包覆盖磁盘文件，
        // 否则老服务器会一直沿用升级前的旧译文（改了文案也匹配不上，界面里夹中文）。
        if (jarPack != null && !jarPack.equals(diskPack)) {
            try (java.io.InputStream in = plugin.getResource("lang/" + code + ".yml")) {
                if (in != null) {
                    java.nio.file.Files.copy(in, file.toPath(),
                            java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    plugin.getLogger().info("语言包已更新: " + code + ".yml → " + jarPack);
                    return new LinkedHashMap<>(jar);
                }
            } catch (Throwable t) {
                plugin.getLogger().warning("语言包 " + code + ".yml 更新失败，沿用现有文件: " + t);
            }
        }
        map.putAll(disk);
        return map;
    }

    private static Map<String, String> readJar(JavaPlugin plugin, String code) {
        Map<String, String> map = new LinkedHashMap<>();
        try (java.io.InputStream in = plugin.getResource("lang/" + code + ".yml")) {
            if (in == null) {
                return map;
            }
            try (java.io.Reader reader = new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)) {
                Object root = new org.yaml.snakeyaml.Yaml().load(reader);
                if (root instanceof Map<?, ?> data) {
                    for (Map.Entry<?, ?> e : data.entrySet()) {
                        if (e.getKey() == null || e.getValue() == null) {
                            continue;
                        }
                        String key = String.valueOf(e.getKey());
                        if (!key.isEmpty()) {
                            map.put(key, String.valueOf(e.getValue()));
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return map;
    }
}
