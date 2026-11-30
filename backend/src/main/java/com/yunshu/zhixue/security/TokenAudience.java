package com.yunshu.zhixue.security;

/**
 * 令牌域：学员端与管理端为两套独立 JWT（02 D7 / D12），令牌互不通用。
 */
public enum TokenAudience {

    PORTAL("portal"),
    ADMIN("admin");

    private final String claimValue;

    TokenAudience(String claimValue) {
        this.claimValue = claimValue;
    }

    /** JWT 的 aud 声明取值。 */
    public String getClaimValue() {
        return claimValue;
    }
}
