package com.yunshu.zhixue.common.constant;

/**
 * 认证与鉴权常量（02 整体架构 §2.5、04 API 设计 §2.2 / §2.8）。
 */
public final class SecurityConstants {

    private SecurityConstants() {
    }

    /** 访问令牌请求头：Authorization: Bearer &lt;accessToken&gt; */
    public static final String TOKEN_HEADER = "Authorization";
    public static final String TOKEN_PREFIX = "Bearer ";

    /** 刷新/登出接口携带刷新令牌的请求头（禁止放入 URL 查询参数）。 */
    public static final String REFRESH_TOKEN_HEADER = "X-Refresh-Token";

    /** 两端接口路径分区（D20）。 */
    public static final String PORTAL_PATH_PREFIX = "/api/portal";
    public static final String ADMIN_PATH_PREFIX = "/api/admin";

    /** 超级管理员角色编码，取值小写（04 §2.8 X1）。 */
    public static final String ROLE_SUPER_ADMIN = "super_admin";

    /** JWT 自定义声明。 */
    public static final String CLAIM_ACCOUNT = "account";
    public static final String CLAIM_TOKEN_TYPE = "token_type";
    public static final String TOKEN_TYPE_ACCESS = "access";
    public static final String TOKEN_TYPE_REFRESH = "refresh";

    /** 登出黑名单键前缀。 */
    public static final String BLACKLIST_KEY_PREFIX = "token:blacklist:";
}
