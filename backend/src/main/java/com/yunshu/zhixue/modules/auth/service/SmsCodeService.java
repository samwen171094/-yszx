package com.yunshu.zhixue.modules.auth.service;

import com.yunshu.zhixue.common.constant.RedisKeys;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.util.ShanghaiTime;
import com.yunshu.zhixue.modules.student.service.StudentAccountService;
import com.yunshu.zhixue.support.sms.AliyunSmsSender;
import com.yunshu.zhixue.support.sms.SmsProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Duration;

/**
 * 短信验证码（P-A01、04 §2.12）：真流程 + 开发态模拟通道。
 *
 * <p>频控、一次性、连续失败作废均为真实流程；短信发送通道未接入，
 * 仅 dev profile 返回明文并落日志供联调，生产 profile 恒为 null（D-Y2 口径）。</p>
 */
@Service
public class SmsCodeService {

    private static final Logger log = LoggerFactory.getLogger(SmsCodeService.class);

    private static final Duration CODE_TTL = Duration.ofMinutes(5);
    private static final Duration SEND_COOLDOWN = Duration.ofSeconds(60);
    private static final int DAILY_LIMIT = 10;
    private static final int MAX_VERIFY_FAILURES = 5;

    public static final String TYPE_REGISTER = "register";
    public static final String TYPE_LOGIN = "login";
    public static final String TYPE_RESET = "reset";

    private static final SecureRandom RANDOM = new SecureRandom();

    private final StringRedisTemplate redisTemplate;
    private final StudentAccountService studentAccountService;
    private final Environment environment;
    private final AliyunSmsSender smsSender;
    private final SmsProperties smsProperties;

    public SmsCodeService(StringRedisTemplate redisTemplate,
                          StudentAccountService studentAccountService,
                          Environment environment,
                          AliyunSmsSender smsSender,
                          SmsProperties smsProperties) {
        this.redisTemplate = redisTemplate;
        this.studentAccountService = studentAccountService;
        this.environment = environment;
        this.smsSender = smsSender;
        this.smsProperties = smsProperties;
    }

    /**
     * 发送验证码：60s 冷却（10005）、每日 ≤10 次（20006）、6 位数字 TTL 5min。
     * {@code type=register} 已注册 → 20001；{@code type=reset} 未注册 → 10003；
     * {@code type=login} 不校验注册态（防手机号探测）。
     *
     * @return 开发态返回验证码明文，生产返回 null
     */
    public String send(String mobile, String type) {
        String cooldownKey = RedisKeys.smsCooldown(mobile);
        Boolean firstSend = redisTemplate.opsForValue().setIfAbsent(cooldownKey, "1", SEND_COOLDOWN);
        if (!Boolean.TRUE.equals(firstSend)) {
            throw new BizException(ErrorCode.RATE_LIMITED, "获取过于频繁，请稍后再试");
        }

        String dayKey = RedisKeys.smsDayCount(mobile);
        Long sent = redisTemplate.opsForValue().increment(dayKey);
        if (sent != null && sent == 1L) {
            redisTemplate.expire(dayKey, ShanghaiTime.untilNextShanghaiMidnight());
        }
        if (sent != null && sent > DAILY_LIMIT) {
            throw new BizException(ErrorCode.SMS_DAILY_LIMIT, "今日获取次数已达上限");
        }

        boolean registered = studentAccountService.existsByMobile(mobile);
        if (TYPE_REGISTER.equals(type) && registered) {
            throw new BizException(ErrorCode.STUDENT_CONTACT_OCCUPIED, "手机号已注册");
        }
        if (TYPE_RESET.equals(type) && !registered) {
            throw new BizException(ErrorCode.NOT_FOUND, "该手机号尚未注册");
        }

        String code = String.format("%06d", RANDOM.nextInt(1_000_000));
        redisTemplate.opsForValue().set(RedisKeys.smsCode(type, mobile), code, CODE_TTL);
        // 重新发码清零历史校验失败计数（§2.12）
        redisTemplate.delete(RedisKeys.smsFailCount(type, mobile));

        if (smsProperties.isConfigured()) {
            // 真实短信通道（阿里云号码认证服务 SendSmsVerifyCode）
            try {
                smsSender.sendVerifyCode(mobile, code, (int) CODE_TTL.toMinutes());
            } catch (RuntimeException ex) {
                log.warn("短信发送失败 mobile={} type={}", mobile, type, ex);
                redisTemplate.delete(RedisKeys.smsCode(type, mobile));
                throw new BizException(ErrorCode.INTERNAL_ERROR, "短信发送失败，请稍后再试");
            }
        } else if (!isDevProfile()) {
            // 生产环境未配置短信通道：不允许静默假发送
            redisTemplate.delete(RedisKeys.smsCode(type, mobile));
            throw new BizException(ErrorCode.INTERNAL_ERROR, "短信通道未配置");
        }

        if (isDevProfile()) {
            // 开发态随响应返回明文便于联调（真通道配置时同样返回，生产恒为 null）
            log.info("短信验证码 mobile={} type={} code={}", mobile, type, code);
            return code;
        }
        log.info("短信验证码已发送 mobile={} type={}", mobile, type);
        return null;
    }

    /**
     * 校验验证码（一次性，校验通过即删除）：错误累计 5 次立即作废（§2.12）。
     */
    public void verify(String type, String mobile, String code) {
        String codeKey = RedisKeys.smsCode(type, mobile);
        String expected = redisTemplate.opsForValue().get(codeKey);
        if (expected == null) {
            throw new BizException(ErrorCode.SMS_CODE_INVALID);
        }
        if (!expected.equals(code.trim())) {
            registerVerifyFailure(type, mobile, codeKey);
            throw new BizException(ErrorCode.SMS_CODE_INVALID);
        }
        redisTemplate.delete(codeKey);
        redisTemplate.delete(RedisKeys.smsFailCount(type, mobile));
    }

    private void registerVerifyFailure(String type, String mobile, String codeKey) {
        String failKey = RedisKeys.smsFailCount(type, mobile);
        Long failures = redisTemplate.opsForValue().increment(failKey);
        // 失败计数 TTL 与验证码同寿命
        Long codeTtl = redisTemplate.getExpire(codeKey);
        if (codeTtl != null && codeTtl > 0) {
            redisTemplate.expire(failKey, Duration.ofSeconds(codeTtl));
        }
        if (failures != null && failures >= MAX_VERIFY_FAILURES) {
            redisTemplate.delete(codeKey);
            redisTemplate.delete(failKey);
        }
    }

    private boolean isDevProfile() {
        return environment.acceptsProfiles(Profiles.of("dev"));
    }
}
