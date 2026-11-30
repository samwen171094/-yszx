package com.yunshu.zhixue.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * 双端 JWT 配置（yszx.jwt.*）。
 *
 * <p>每端独立签发/验签密钥与过期策略；密钥只允许来自配置文件/环境变量，禁止落库
 * （02 §2.4 第 5 条）。</p>
 *
 * @param portal 学员端令牌域
 * @param admin  管理端令牌域
 */
@ConfigurationProperties(prefix = "yszx.jwt")
public record JwtProperties(Realm portal, Realm admin) {

    public JwtProperties {
        requireRealm(portal, "portal");
        requireRealm(admin, "admin");
    }

    public Realm realm(TokenAudience audience) {
        return audience == TokenAudience.PORTAL ? portal : admin;
    }

    private static void requireRealm(Realm realm, String name) {
        if (realm == null) {
            throw new IllegalStateException("缺少 JWT 配置：yszx.jwt." + name);
        }
    }

    /**
     * @param secret     HMAC 密钥，长度不少于 32 字节
     * @param issuer     签发方
     * @param accessTtl  访问令牌有效期（默认 2h）
     * @param refreshTtl 刷新令牌有效期（默认 14d，滚动续期）
     */
    public record Realm(String secret, String issuer, Duration accessTtl, Duration refreshTtl) {
    }
}
