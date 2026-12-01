package com.yunshu.zhixue.modules.auth.service;

import com.yunshu.zhixue.common.constant.RedisKeys;
import com.yunshu.zhixue.common.constant.SecurityConstants;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.modules.auth.dto.PortalTokenResponse;
import com.yunshu.zhixue.modules.student.entity.Student;
import com.yunshu.zhixue.modules.student.service.StudentAccountService;
import com.yunshu.zhixue.security.JwtTokenProvider;
import com.yunshu.zhixue.security.TokenAudience;
import com.yunshu.zhixue.security.TokenBlacklistService;
import io.jsonwebtoken.JwtException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * 学员端认证（P-A02~P-A04、P-A07、P-A08）：
 * 注册、密码/验证码登录、失败锁定、令牌签发与轮换、登出黑名单。
 */
@Service
public class PortalAuthService {

    private static final int MAX_LOGIN_FAILURES = 5;
    private static final Duration LOCK_TTL = Duration.ofMinutes(5);

    private final StudentAccountService studentAccountService;
    private final SmsCodeService smsCodeService;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;
    private final TokenBlacklistService blacklistService;
    private final StringRedisTemplate redisTemplate;

    public PortalAuthService(StudentAccountService studentAccountService,
                             SmsCodeService smsCodeService,
                             PasswordEncoder passwordEncoder,
                             JwtTokenProvider tokenProvider,
                             TokenBlacklistService blacklistService,
                             StringRedisTemplate redisTemplate) {
        this.studentAccountService = studentAccountService;
        this.smsCodeService = smsCodeService;
        this.passwordEncoder = passwordEncoder;
        this.tokenProvider = tokenProvider;
        this.blacklistService = blacklistService;
        this.redisTemplate = redisTemplate;
    }

    /**
     * 注册（P-A02）：验证码校验 → 手机号唯一（uk_student_mobile 兜底）→ 写入默认资料 → 签发双令牌。
     */
    public PortalTokenResponse register(String mobile, String code, String password) {
        String normalizedMobile = mobile.trim();
        smsCodeService.verify(SmsCodeService.TYPE_REGISTER, normalizedMobile, code);

        if (studentAccountService.existsByMobile(normalizedMobile)) {
            throw new BizException(ErrorCode.STUDENT_CONTACT_OCCUPIED, "手机号已注册");
        }

        Student student;
        try {
            student = studentAccountService.createStudent(normalizedMobile, passwordEncoder.encode(password));
        } catch (DuplicateKeyException ex) {
            // 并发注册同号：uk_student_mobile 兜底
            throw new BizException(ErrorCode.STUDENT_CONTACT_OCCUPIED, "手机号已注册");
        }
        studentAccountService.updateLastLogin(student.getId());
        return issueTokens(student.getId(), student.getMobile());
    }

    /**
     * 密码登录（P-A03）：账号为手机号或邮箱；连续 5 次失败锁定 5 分钟；禁用 → 20005。
     */
    public PortalTokenResponse loginByPassword(String account, String password) {
        String normalizedAccount = account.trim();
        String failureKey = RedisKeys.loginFail(normalizedAccount);

        if (readFailureCount(failureKey) >= MAX_LOGIN_FAILURES) {
            throw new BizException(ErrorCode.STUDENT_LOGIN_LOCKED, lockedMessage(failureKey));
        }

        Student student = studentAccountService.findByLoginAccount(normalizedAccount);
        if (student == null
                || student.getPasswordHash() == null
                || !passwordEncoder.matches(password, student.getPasswordHash())) {
            recordFailure(failureKey);
            throw new BizException(ErrorCode.STUDENT_CREDENTIALS_INVALID);
        }
        if (!Integer.valueOf(1).equals(student.getStatus())) {
            throw new BizException(ErrorCode.STUDENT_DISABLED);
        }

        redisTemplate.delete(failureKey);
        studentAccountService.updateLastLogin(student.getId());
        return issueTokens(student.getId(), student.getMobile());
    }

    /**
     * 验证码登录（P-A04）：先校验验证码（防手机号探测），再查账号。
     */
    public PortalTokenResponse loginBySms(String mobile, String code) {
        String normalizedMobile = mobile.trim();
        // 先验码：未注册手机号也消耗同一频控与失败计数
        smsCodeService.verify(SmsCodeService.TYPE_LOGIN, normalizedMobile, code);

        Student student = studentAccountService.findByMobile(normalizedMobile);
        if (student == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "该手机号尚未注册，请先注册");
        }
        if (!Integer.valueOf(1).equals(student.getStatus())) {
            throw new BizException(ErrorCode.STUDENT_DISABLED);
        }

        studentAccountService.updateLastLogin(student.getId());
        return issueTokens(student.getId(), student.getMobile());
    }

    /** 刷新令牌（P-A07）：校验通过后轮换双令牌，旧 refreshToken 立即失效。 */
    public PortalTokenResponse refresh(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }

        JwtTokenProvider.ParsedToken parsed = parseRefreshToken(refreshToken);
        if (blacklistService.isBlacklisted(parsed.jti())) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }

        Student student = studentAccountService.findById(parsed.userId());
        if (student == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        if (!Integer.valueOf(1).equals(student.getStatus())) {
            throw new BizException(ErrorCode.STUDENT_DISABLED);
        }

        blacklistService.blacklist(parsed.jti(), parsed.expiresAt());
        return issueTokens(student.getId(), student.getMobile());
    }

    /** 登出（P-A08）：accessToken / refreshToken 的 jti 进黑名单；幂等。 */
    public void logout(String accessToken, String refreshToken) {
        blacklistIfValid(accessToken, SecurityConstants.TOKEN_TYPE_ACCESS);
        blacklistIfValid(refreshToken, SecurityConstants.TOKEN_TYPE_REFRESH);
    }

    private PortalTokenResponse issueTokens(long studentId, String mobile) {
        String accessToken = tokenProvider.issueAccessToken(TokenAudience.PORTAL, studentId, mobile);
        String refreshToken = tokenProvider.issueRefreshToken(TokenAudience.PORTAL, studentId, mobile);
        return new PortalTokenResponse(accessToken, refreshToken);
    }

    private JwtTokenProvider.ParsedToken parseRefreshToken(String refreshToken) {
        try {
            JwtTokenProvider.ParsedToken parsed = tokenProvider.parse(refreshToken, TokenAudience.PORTAL);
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
            JwtTokenProvider.ParsedToken parsed = tokenProvider.parse(token, TokenAudience.PORTAL);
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
            throw new BizException(ErrorCode.STUDENT_LOGIN_LOCKED, lockedMessage(key));
        }
    }

    /** 锁定提示含剩余分钟数（需求 §3.2「账号已锁定，请 X 分钟后重试」）。 */
    private String lockedMessage(String failureKey) {
        Long ttlSeconds = redisTemplate.getExpire(failureKey);
        long minutes = (ttlSeconds == null || ttlSeconds <= 0)
                ? 5
                : Math.max(1, (ttlSeconds + 59) / 60);
        return "账号已锁定，请 " + minutes + " 分钟后重试";
    }
}
