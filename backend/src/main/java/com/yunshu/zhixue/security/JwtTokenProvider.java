package com.yunshu.zhixue.security;

import com.yunshu.zhixue.common.constant.SecurityConstants;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

/**
 * JWT 签发与校验。访问令牌与刷新令牌以 {@code token_type} 区分；
 * 令牌只携带 {@code sub / aud / account / jti}，不写角色与权限码（04 §2.8 X9）。
 */
@Component
public class JwtTokenProvider {

    private static final int MIN_SECRET_BYTES = 32;

    private final JwtProperties properties;

    public JwtTokenProvider(JwtProperties properties) {
        this.properties = properties;
    }

    public String issueAccessToken(TokenAudience audience, long userId, String account) {
        JwtProperties.Realm realm = properties.realm(audience);
        return issue(audience, userId, account, SecurityConstants.TOKEN_TYPE_ACCESS, realm.accessTtl());
    }

    public String issueRefreshToken(TokenAudience audience, long userId, String account) {
        JwtProperties.Realm realm = properties.realm(audience);
        return issue(audience, userId, account, SecurityConstants.TOKEN_TYPE_REFRESH, realm.refreshTtl());
    }

    /**
     * 校验签名、签发方、audience 与过期时间后返回令牌内容。
     *
     * @throws JwtException 令牌无效、过期或 audience 不匹配
     */
    public ParsedToken parse(String token, TokenAudience expectedAudience) {
        JwtProperties.Realm realm = properties.realm(expectedAudience);
        Claims claims = Jwts.parser()
                .verifyWith(key(realm.secret()))
                .requireIssuer(realm.issuer())
                .requireAudience(expectedAudience.getClaimValue())
                .build()
                .parseSignedClaims(token)
                .getPayload();

        long userId;
        try {
            userId = Long.parseLong(claims.getSubject());
        } catch (NumberFormatException ex) {
            throw new JwtException("JWT subject 不是合法的用户 ID");
        }

        String account = claims.get(SecurityConstants.CLAIM_ACCOUNT, String.class);
        String tokenType = claims.get(SecurityConstants.CLAIM_TOKEN_TYPE, String.class);
        if (account == null || tokenType == null || claims.getId() == null) {
            throw new JwtException("JWT 缺少必要声明");
        }

        return new ParsedToken(
                userId,
                account,
                claims.getId(),
                expectedAudience,
                tokenType,
                claims.getExpiration().toInstant()
        );
    }

    private String issue(TokenAudience audience, long userId, String account, String tokenType, Duration ttl) {
        JwtProperties.Realm realm = properties.realm(audience);
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(Long.toString(userId))
                .issuer(realm.issuer())
                .audience().add(audience.getClaimValue()).and()
                .claim(SecurityConstants.CLAIM_ACCOUNT, account)
                .claim(SecurityConstants.CLAIM_TOKEN_TYPE, tokenType)
                .id(UUID.randomUUID().toString())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(ttl)))
                .signWith(key(realm.secret()))
                .compact();
    }

    private static SecretKey key(String secret) {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("JWT 密钥长度必须不少于 " + MIN_SECRET_BYTES + " 字节");
        }
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 解析后的令牌内容。
     */
    public record ParsedToken(
            long userId,
            String account,
            String jti,
            TokenAudience audience,
            String tokenType,
            Instant expiresAt
    ) {
    }
}
