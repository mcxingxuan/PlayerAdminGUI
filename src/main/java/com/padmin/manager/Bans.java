package com.padmin.manager;

import org.bukkit.BanEntry;
import org.bukkit.BanList;
import org.bukkit.Bukkit;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 封禁列表适配层。
 * Paper / Purpur / 新版 Spigot：走 ProfileBanList（按 UUID 封禁，支持临时封禁）
 * 老版本 / 不支持时：退回 NameBanList（按名字封禁）
 * 全部反射访问，避免在低版本 API 上编译失败。
 */
public final class Bans {

    private static final boolean PROFILE_MODE = detectProfile();

    private Bans() {
    }

    private static boolean detectProfile() {
        try {
            Class.forName("org.bukkit.ban.ProfileBanList");
            BanList.Type.valueOf("PROFILE");
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean isProfileMode() {
        return PROFILE_MODE;
    }

    @SuppressWarnings("unchecked")
    private static BanList<Object> profileList() {
        return (BanList<Object>) Bukkit.getBanList(BanList.Type.valueOf("PROFILE"));
    }

    private static Object createProfile(UUID uuid, String name) throws Exception {
        if (name != null && !name.isEmpty()) {
            try {
                Method method = Bukkit.class.getMethod("createPlayerProfile", UUID.class, String.class);
                return method.invoke(null, uuid, name);
            } catch (NoSuchMethodException ignored) {
            }
        }
        try {
            Method method = Bukkit.class.getMethod("createPlayerProfile", UUID.class);
            return method.invoke(null, uuid);
        } catch (NoSuchMethodException ignored) {
        }
        if (name != null && !name.isEmpty()) {
            Method method = Bukkit.getServer().getClass()
                    .getMethod("createPlayerProfile", UUID.class, String.class);
            return method.invoke(Bukkit.getServer(), uuid, name);
        }
        Method method = Bukkit.getServer().getClass().getMethod("createPlayerProfile", UUID.class);
        return method.invoke(Bukkit.getServer(), uuid);
    }

    public static boolean ban(UUID uuid, String name, String reason, Date expires, String source) {
        if (PROFILE_MODE && uuid != null) {
            try {
                Object list = profileList();
                Object profile = createProfile(uuid, name);
                for (Method method : list.getClass().getMethods()) {
                    if (!method.getName().equals("addBan") || method.getParameterCount() != 4) {
                        continue;
                    }
                    if (!method.getParameterTypes()[0].isInstance(profile)) {
                        continue;
                    }
                    method.invoke(list, profile, reason, expires, source);
                    return true;
                }
            } catch (Throwable ignored) {
            }
        }
        if (name != null && !name.isEmpty()) {
            try {
                Bukkit.getBanList(BanList.Type.NAME).addBan(name, reason, expires, source);
                return true;
            } catch (Throwable ignored) {
            }
        }
        return false;
    }

    public static boolean unban(UUID uuid, String name) {
        boolean ok = false;
        if (PROFILE_MODE && uuid != null) {
            try {
                Object list = profileList();
                Object existing = findProfileTarget(list, uuid);
                if (existing != null && pardon(list, existing)) {
                    ok = true;
                }
                if (!ok) {
                    Object profile = createProfile(uuid, name);
                    if (pardon(list, profile)) {
                        ok = true;
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        if (name != null && !name.isEmpty()) {
            try {
                if (Bukkit.getBanList(BanList.Type.NAME).isBanned(name)) {
                    Bukkit.getBanList(BanList.Type.NAME).pardon(name);
                    ok = true;
                }
            } catch (Throwable ignored) {
            }
        }
        return ok;
    }

    /** 从现有封禁条目里找到该 UUID 的目标对象，用它 pardon 可以避开 profile 类型不一致 */
    private static Object findProfileTarget(Object list, UUID uuid) {
        try {
            Object entries = list.getClass().getMethod("getEntries").invoke(list);
            if (entries instanceof java.util.Collection<?> collection) {
                for (Object entry : collection) {
                    Object target = null;
                    for (String getter : new String[]{"getBanTarget", "getTarget", "getProfile"}) {
                        try {
                            java.lang.reflect.Method m = entry.getClass().getMethod(getter);
                            target = m.invoke(entry);
                            break;
                        } catch (Throwable ignored) {
                        }
                    }
                    if (target == null) {
                        continue;
                    }
                    Object id = null;
                    try {
                        id = target.getClass().getMethod("getId").invoke(target);
                    } catch (Throwable ignored) {
                    }
                    if (id instanceof UUID && id.equals(uuid)) {
                        return target;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static boolean pardon(Object list, Object target) {
        for (Method method : list.getClass().getMethods()) {
            if (method.getName().equals("pardon") && method.getParameterCount() == 1
                    && method.getParameterTypes()[0].isInstance(target)) {
                try {
                    method.invoke(list, target);
                    return true;
                } catch (Throwable ignored) {
                }
            }
        }
        return false;
    }

    public static boolean isBanned(UUID uuid, String name) {
        if (PROFILE_MODE && uuid != null) {
            try {
                Object list = profileList();
                if (hasActiveUuidBan(list, uuid)) {
                    return true;
                }
                Object profile = createProfile(uuid, name);
                for (Method method : list.getClass().getMethods()) {
                    if (method.getName().equals("isBanned") && method.getParameterCount() == 1
                            && method.getParameterTypes()[0].isInstance(profile)) {
                        Object result = method.invoke(list, profile);
                        if (Boolean.TRUE.equals(result)) {
                            return true;
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        if (name != null && !name.isEmpty()) {
            try {
                return Bukkit.getBanList(BanList.Type.NAME).isBanned(name);
            } catch (Throwable ignored) {
            }
        }
        return false;
    }

    /** 直接扫描现有封禁条目判断 UUID 是否在封禁中（不依赖 profile 是否带名字）。 */
    private static boolean hasActiveUuidBan(Object list, UUID uuid) {
        try {
            Object entries = list.getClass().getMethod("getEntries").invoke(list);
            if (entries instanceof java.util.Collection<?> collection) {
                for (Object o : collection) {
                    if (!(o instanceof BanEntry<?> entry)) {
                        continue;
                    }
                    Object target = entry.getTarget();
                    Object id = target.getClass().getMethod("getId").invoke(target);
                    if (!uuid.equals(id)) {
                        continue;
                    }
                    Date expiration = entry.getExpiration();
                    if (expiration == null || expiration.getTime() > System.currentTimeMillis()) {
                        return true;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static List<BanEntry<?>> entries() {
        List<BanEntry<?>> out = new ArrayList<>();
        Object list = null;
        if (PROFILE_MODE) {
            try {
                list = profileList();
            } catch (Throwable ignored) {
            }
        }
        if (list == null) {
            try {
                list = Bukkit.getBanList(BanList.Type.NAME);
            } catch (Throwable ignored) {
            }
        }
        if (list == null) {
            return out;
        }
        try {
            for (Object o : ((BanList) list).getEntries()) {
                if (o instanceof BanEntry entry) {
                    out.add(entry);
                }
            }
        } catch (Throwable ignored) {
        }
        return out;
    }
}
