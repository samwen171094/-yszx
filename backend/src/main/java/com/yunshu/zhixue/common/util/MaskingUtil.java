package com.yunshu.zhixue.common.util;

/**
 * 敏感信息脱敏工具（04 §2.10：手机号按 138****1234 展示，不返回完整号）。
 */
public final class MaskingUtil {

    private MaskingUtil() {
    }

    /** 手机号脱敏：保留前 3 位与后 4 位，中间 4 位以 * 代替；非 11 位原样返回。 */
    public static String maskMobile(String mobile) {
        if (mobile == null || mobile.length() != 11) {
            return mobile;
        }
        return mobile.substring(0, 3) + "****" + mobile.substring(7);
    }
}
