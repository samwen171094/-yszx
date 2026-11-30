package com.yunshu.zhixue.security;

import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Arrays;

/**
 * {@link RequirePermission} 切面：按当前登录管理员的权限码集合校验。
 */
@Aspect
@Component
public class PermissionAspect {

    @Before("@annotation(requirePermission)")
    public void check(JoinPoint joinPoint, RequirePermission requirePermission) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof LoginUser loginUser)) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        if (loginUser.isSuperAdmin()) {
            return;
        }
        String[] required = requirePermission.value();
        if (required.length == 0) {
            return;
        }
        boolean granted = Arrays.stream(required).anyMatch(loginUser.getPermissions()::contains);
        if (!granted) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
    }
}
