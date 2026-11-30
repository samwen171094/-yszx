package com.yunshu.zhixue.security;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 管理端 RBAC 权限点校验（04 §2.8）。
 *
 * <p>权限码与数据库 permission 表一一对应（9 组 33 项）；超级管理员（super_admin）直接放行。</p>
 *
 * <pre>@RequirePermission("question:edit")</pre>
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequirePermission {

    /** 所需权限码，满足任意一个即可通过。 */
    String[] value();
}
