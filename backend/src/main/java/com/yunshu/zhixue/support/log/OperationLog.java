package com.yunshu.zhixue.support.log;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 管理端写操作埋点（04 §5.11）：AOP 在方法成功返回后异步落库。
 *
 * <pre>@OperationLog(action = "新增", targetType = "后台用户", targetName = "#p0.username")</pre>
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface OperationLog {

    /** 操作类型：登录/登出/新增/修改/删除/禁用启用/导出/其他 */
    String action();

    /** 操作对象类型：后台用户/角色/权限/系统设置/操作日志/登录会话 等 */
    String targetType();

    /** 操作对象描述，支持 SpEL（#p0、#p1、#result 等） */
    String targetName();
}
