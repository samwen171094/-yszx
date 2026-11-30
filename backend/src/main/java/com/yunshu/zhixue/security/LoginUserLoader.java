package com.yunshu.zhixue.security;

/**
 * 登录用户装载扩展点。
 *
 * <p>账号模块（auth）与系统模块（system）开发时实现本接口：按 {@code sub} 查询账号状态、
 * 角色编码与权限码集合（04 §2.8 X9）。未提供实现时，过滤器退化为「仅校验令牌」的最小上下文，
 * 便于基础工程在业务模块接入前独立运行。</p>
 */
public interface LoginUserLoader {

    /** 是否负责该令牌域；两端各提供自己的实现。 */
    boolean supports(TokenAudience audience);

    /**
     * @param audience 令牌域（portal / admin）
     * @param userId   令牌 sub 对应的用户 ID
     * @param account  令牌中的账号标识
     * @return 登录用户上下文；账号不存在时返回 {@code null}
     */
    LoginUser load(TokenAudience audience, long userId, String account);
}
