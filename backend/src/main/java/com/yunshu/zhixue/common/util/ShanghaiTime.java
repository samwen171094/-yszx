package com.yunshu.zhixue.common.util;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

/**
 * 时区工具：数据库统一 UTC 存储；「今日」「每日上限」「日界」按 Asia/Shanghai 自然日
 * 0 点计算（database-rules §3.5、D17）。
 */
public final class ShanghaiTime {

    public static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    public static final ZoneOffset UTC = ZoneOffset.UTC;

    private static final DateTimeFormatter DAY_KEY = DateTimeFormatter.ofPattern("yyyyMMdd");

    private ShanghaiTime() {
    }

    /** 当前 UTC 时间（用于实体 created_at / updated_at）。 */
    public static LocalDateTime nowUtc() {
        return LocalDateTime.now(Clock.systemUTC());
    }

    /** 上海时区「今天」的 yyyyMMdd 键。 */
    public static String todayKey() {
        return LocalDate.now(SHANGHAI).format(DAY_KEY);
    }

    /** 距离上海时区次日 0 点的剩余时长，用于每日计数/配额的 TTL。 */
    public static Duration untilNextShanghaiMidnight() {
        LocalDateTime now = LocalDateTime.now(SHANGHAI);
        LocalDateTime nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay();
        return Duration.between(now, nextMidnight);
    }

    /** 上海时区自然日的当天 UTC 起止时间。 */
    public static Instant startOfTodayUtc() {
        return LocalDate.now(SHANGHAI).atStartOfDay(SHANGHAI).toInstant();
    }
}
