package com.yunshu.zhixue.common.constant;

import com.yunshu.zhixue.common.util.ShanghaiTime;

/**
 * Redis 键约定（04.API接口设计 §2.12）。所有与「每日」相关的键均按 Asia/Shanghai 日界（D17）。
 */
public final class RedisKeys {

    private RedisKeys() {
    }

    public static String tokenBlacklist(String jti) {
        return SecurityConstants.BLACKLIST_KEY_PREFIX + jti;
    }

    public static String smsCode(String type, String mobile) {
        return "sms:code:" + type + ":" + mobile;
    }

    public static String smsCooldown(String mobile) {
        return "sms:cooldown:" + mobile;
    }

    public static String smsDayCount(String mobile) {
        return "sms:daycount:" + mobile + ":" + ShanghaiTime.todayKey();
    }

    public static String smsFailCount(String type, String mobile) {
        return "sms:fail:" + type + ":" + mobile;
    }

    public static String loginFail(String account) {
        return "login:fail:" + account;
    }

    public static String interviewQuota(long studentId) {
        return "interview:quota:" + studentId + ":" + ShanghaiTime.todayKey();
    }

    public static String interviewTemp(String sessionId) {
        return "interview:temp:" + sessionId;
    }

    public static String rateLimit(String api, String identity) {
        return "rate:" + api + ":" + identity;
    }

    public static String idempotency(String key) {
        return "idempotency:" + key;
    }

    /** 课程批量导入预览 token（含管理员 id，TTL 30min）。 */
    public static String courseImportPreview(long adminId, String token) {
        return "course:import:" + adminId + ":" + token;
    }

    /** 题库批量导入预览 token（含管理员 id，TTL 30min）。 */
    public static String questionImportPreview(long adminId, String token) {
        return "question:import:" + adminId + ":" + token;
    }

    /** 面试题库批量导入预览 token（含管理员 id，TTL 30min）。 */
    public static String interviewImportPreview(long adminId, String token) {
        return "interview:import:" + adminId + ":" + token;
    }
}
