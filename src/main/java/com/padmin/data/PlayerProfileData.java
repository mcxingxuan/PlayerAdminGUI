package com.padmin.data;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.UUID;

/** 单个玩家的持久化资料 */
public final class PlayerProfileData {

    public final UUID uuid;
    public String name;

    public long firstJoin;
    public long lastJoin;
    public long lastQuit;
    /** 累计在线时长（毫秒），不含当前正在进行的这一局 */
    public long playtimeMs;
    public int joins;

    public String lastIp = "";
    public String lastPos = "";
    public String note = "";

    /** 休息限制结束时间（毫秒时间戳），0 = 无限制；到点前禁止进入服务器 */
    public long restUntil = 0L;

    /** 是否使用该玩家单独的时间限制；false = 跟随全局设置 */
    public boolean playLimitCustom = false;
    /** 单独限制的分钟数；仅在 playLimitCustom=true 时生效，<=0 表示单独不限 */
    public int playLimitMinutes = 0;
    /** 单独限制对应的休息分钟；0 = 跟随全局休息时间 */
    public int playRestMinutes = 0;

    /** 行为记录，越新越靠前 */
    public final List<EventRecord> events = new CopyOnWriteArrayList<>();

    public PlayerProfileData(UUID uuid, String name) {
        this.uuid = uuid;
        this.name = name;
    }

    public void addEvent(EventRecord record, int max) {
        events.add(0, record);
        while (events.size() > max) {
            events.remove(events.size() - 1);
        }
    }

    public String displayName() {
        return name == null || name.isEmpty() ? uuid.toString().substring(0, 8) : name;
    }
}
