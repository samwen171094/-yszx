package com.yunshu.zhixue.support.log;

import com.yunshu.zhixue.common.util.ClientIpUtils;
import com.yunshu.zhixue.modules.system.service.OperationLogService;
import com.yunshu.zhixue.security.LoginUser;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.expression.MethodBasedEvaluationContext;
import org.springframework.core.DefaultParameterNameDiscoverer;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;

/**
 * {@link OperationLog} 切面：方法成功返回后，以当前管理员身份异步写入操作日志。
 */
@Aspect
@Component
public class OperationLogAspect {

    private static final Logger log = LoggerFactory.getLogger(OperationLogAspect.class);
    private static final ExpressionParser PARSER = new SpelExpressionParser();

    private final OperationLogService operationLogService;

    public OperationLogAspect(OperationLogService operationLogService) {
        this.operationLogService = operationLogService;
    }

    @AfterReturning(pointcut = "@annotation(operationLog)", returning = "result")
    public void afterReturning(JoinPoint joinPoint, OperationLog operationLog, Object result) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof LoginUser loginUser)) {
            return;
        }

        String targetName;
        try {
            targetName = resolveTargetName(joinPoint, operationLog.targetName(), result);
        } catch (RuntimeException ex) {
            log.warn("操作日志 targetName 解析失败: {}", operationLog.targetName(), ex);
            targetName = operationLog.targetName();
        }

        operationLogService.recordAsync(
                loginUser.getUserId(),
                loginUser.getAccount(),
                operationLog.action(),
                operationLog.targetType(),
                targetName,
                ClientIpUtils.currentRequestIp()
        );
    }

    private static String resolveTargetName(JoinPoint joinPoint, String expression, Object result) {
        if (expression == null || expression.isBlank()) {
            return "";
        }
        if (!expression.contains("#") && !expression.startsWith("'")) {
            return expression;
        }
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        MethodBasedEvaluationContext context = new MethodBasedEvaluationContext(
                joinPoint.getTarget(), method, joinPoint.getArgs(), new DefaultParameterNameDiscoverer());
        context.setVariable("result", result);
        Object value = PARSER.parseExpression(expression).getValue(context);
        return value == null ? "" : value.toString();
    }
}
