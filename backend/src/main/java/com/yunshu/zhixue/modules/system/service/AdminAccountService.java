package com.yunshu.zhixue.modules.system.service;

import com.yunshu.zhixue.modules.system.dto.AdminAccountDto;
import com.yunshu.zhixue.security.LoginUser;

/**
 * 后台账号领域服务：供 auth 模块登录校验，以及安全过滤器按请求装载登录上下文。
 */
public interface AdminAccountService {

    /** 按用户名优先、手机号兜底查找账号（唯一键保证最多一条）。 */
    AdminAccountDto findLoginAccount(String account);

    /** 登录成功后更新最后登录时间（UTC）。 */
    void updateLastLogin(long adminId);

    /**
     * 装载登录上下文：账号状态 + 角色 + 叶子权限码。
     *
     * @return 账号或角色不存在时返回 {@code null}
     */
    LoginUser loadLoginUser(long adminId);
}
