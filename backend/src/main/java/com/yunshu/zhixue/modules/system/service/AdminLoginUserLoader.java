package com.yunshu.zhixue.modules.system.service;

import com.yunshu.zhixue.security.LoginUser;
import com.yunshu.zhixue.security.LoginUserLoader;
import com.yunshu.zhixue.security.TokenAudience;
import org.springframework.stereotype.Component;

/**
 * 管理端登录上下文装载：每次请求按 sub 查账号状态、角色与权限码（04 §2.8 X9）。
 */
@Component
public class AdminLoginUserLoader implements LoginUserLoader {

    private final AdminAccountService adminAccountService;

    public AdminLoginUserLoader(AdminAccountService adminAccountService) {
        this.adminAccountService = adminAccountService;
    }

    @Override
    public boolean supports(TokenAudience audience) {
        return audience == TokenAudience.ADMIN;
    }

    @Override
    public LoginUser load(TokenAudience audience, long userId, String account) {
        return adminAccountService.loadLoginUser(userId);
    }
}
