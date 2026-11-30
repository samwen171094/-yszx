package com.yunshu.zhixue.security;

import com.yunshu.zhixue.common.constant.RedisKeys;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;

/**
 * 令牌黑名单：登出、改密、禁用后使 accessToken 立即失效（02 §2.5）。
 */
@Service
public class TokenBlacklistService {

    private final StringRedisTemplate redisTemplate;

    public TokenBlacklistService(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /** 将令牌 jti 写入黑名单，TTL 取令牌剩余有效期。 */
    public void blacklist(String jti, Instant expiresAt) {
        long ttlSeconds = Duration.between(Instant.now(), expiresAt).toSeconds();
        if (ttlSeconds > 0) {
            redisTemplate.opsForValue().set(RedisKeys.tokenBlacklist(jti), "1", Duration.ofSeconds(ttlSeconds));
        }
    }

    public boolean isBlacklisted(String jti) {
        return Boolean.TRUE.equals(redisTemplate.hasKey(RedisKeys.tokenBlacklist(jti)));
    }
}
