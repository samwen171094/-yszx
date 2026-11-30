package com.yunshu.zhixue.modules.auth.service;

import com.yunshu.zhixue.common.constant.RedisKeys;
import com.yunshu.zhixue.common.constant.SecurityConstants;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.modules.auth.dto.AdminTokenResponse;
import com.yunshu.zhixue.modules.system.dto.AdminAccountDto;
import com.yunshu.zhixue.modules.system.service.AdminAccountService;
import com.yunshu.zhixue.modules.system.service.OperationLogService;
import com.yunshu.zhixue.security.JwtTokenProvider;
import com.yunshu.zhixue.security.LoginUser;
import com.yunshu.zhixue.security.TokenAudience;
import com.yunshu.zhixue.security.TokenBlacklistService;
import io.jsonwebtoken.JwtException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * 管理端认证（A-A01/A-A02/A-A03）：
 * 密码登录、失败锁定、令牌签发与轮换、登出黑名单。
 */
@Service
public class AdminAuthService {

    private static final int MAX_LOGIN_FAILURES = 5;
    private static final Duration LOCK_TTL = Duration.ofMinutes(5);

    private final AdminAccountService adminAccountService;
    private final OperationLogService operationLogService;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;
    private final TokenBlacklistService blacklistService;
    private final StringRedisTemplate redisTemplate;

    public AdminAuthService(AdminAccountService adminAccountService,
                            OperationLogService operationLogService,
                            PasswordEncoder passwordEncoder,
                            JwtTokenProvider tokenProvider,
                            TokenBlacklistService blacklistService,
                            StringRedisTemplate redisTemplate) {
        this.adminAccountService = adminAccountService;
        this.operationLogService = operationLogService;
        this.passwordEncoder = passwordEncoder;
        this.tokenProvider = tokenProvider;
        this.blacklistService = blacklistService;
        this.redisTemplate = redisTemplate;
    }

    public AdminTokenResponse login(String account, String password, String ip) {
        String normalizedAccount = account.trim();
        String failureKey = RedisKeys.loginFail(normalizedAccount);

        if (readFailureCount(failureKey) >= MAX_LOGIN_FAILURES) {
            throw new BizException(ErrorCode.ADMIN_LOGIN_LOCKED);
        }

        AdminAccountDto admin = adminAccountService.findLoginAccount(normalizedAccount);
        if (admin == null
                || admin.passwordHash() == null
                || !passwordEncoder.matches(password, admin.passwordHash())) {
            recordFailure(failureKey);
            throw new BizException(ErrorCode.ADMIN_CREDENTIALS_INVALID);
        }
        if (!Integer.valueOf(1).equals(admin.status())) {
            throw new BizException(ErrorCode.ADMIN_DISABLED);
        }

        redisTemplate.delete(failureKey);
        adminAccountService.updateLastLogin(admin.id());
        AdminTokenResponse tokens = issueTokens(admin.id(), admin.username());
        operationLogService.recordAsync(admin.id(), admin.username(), "登录", "登录会话", admin.username(), ip);
        return tokens;
    }

    public AdminTokenResponse refresh(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }

        JwtTokenProvider.ParsedToken parsed = parseRefreshToken(refreshToken);
        if (blacklistService.isBlacklisted(parsed.jti())) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }

        LoginUser user = adminAccountService.loadLoginUser(parsed.userId());
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        if (!user.isEnabled()) {
            throw new BizException(ErrorCode.ADMIN_DISABLED);
        }

        // 轮换：旧 refreshToken 立即失效（A-A02）
        blacklistService.blacklist(parsed.jti(), parsed.expiresAt());
        return issueTokens(user.getUserId(), user.getAccount());
    }

    /** 登出幂等：accessToken 与 refreshToken 的 jti 均进入黑名单，缺失或非法时忽略。 */
    public void logout(String accessToken, String refreshToken,
                       long operatorId, String operatorAccount, String ip) {
        blacklistIfValid(accessToken, SecurityConstants.TOKEN_TYPE_ACCESS);
        blacklistIfValid(refreshToken, SecurityConstants.TOKEN_TYPE_REFRESH);
        operationLogService.recordAsync(operatorId, operatorAccount, "登出", "登录会话", operatorAccount, ip);
    }

    private AdminTokenResponse issueTokens(long adminId, String username) {
        String accessToken = tokenProvider.issueAccessToken(TokenAudience.ADMIN, adminId, username);
        String refreshToken = tokenProvider.issueRefreshToken(TokenAudience.ADMIN, adminId, username);
        return new AdminTokenResponse(accessToken, refreshToken);
    }

    private JwtTokenProvider.ParsedToken parseRefreshToken(String refreshToken) {
        try {
            JwtTokenProvider.ParsedToken parsed = tokenProvider.parse(refreshToken, TokenAudience.ADMIN);
            if (!SecurityConstants.TOKEN_TYPE_REFRESH.equals(parsed.tokenType())) {
                throw new BizException(ErrorCode.UNAUTHORIZED);
            }
            return parsed;
        } catch (JwtException | IllegalArgumentException ex) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
    }

    private void blacklistIfValid(String token, String expectedType) {
        if (token == null || token.isBlank()) {
            return;
        }
        try {
            JwtTokenProvider.ParsedToken parsed = tokenProvider.parse(token, TokenAudience.ADMIN);
            if (expectedType.equals(parsed.tokenType())) {
                blacklistService.blacklist(parsed.jti(), parsed.expiresAt());
            }
        } catch (JwtException | IllegalArgumentException ignored) {
            // 登出幂等：令牌已过期或不合法时直接视为已完成
        }
    }

    private long readFailureCount(String key) {
        String value = redisTemplate.opsForValue().get(key);
        if (value == null) {
            return 0L;
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException ex) {
            redisTemplate.delete(key);
            return 0L;
        }
    }

    private void recordFailure(String key) {
        Long failures = redisTemplate.opsForValue().increment(key);
        redisTemplate.expire(key, LOCK_TTL);
        if (failures != null && failures >= MAX_LOGIN_FAILURES) {
            throw new BizException(ErrorCode.ADMIN_LOGIN_LOCKED);
        }
    }
}
