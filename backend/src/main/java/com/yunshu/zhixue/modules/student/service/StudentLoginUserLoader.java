package com.yunshu.zhixue.modules.student.service;

import com.yunshu.zhixue.security.LoginUser;
import com.yunshu.zhixue.security.LoginUserLoader;
import com.yunshu.zhixue.security.TokenAudience;
import org.springframework.stereotype.Component;

/**
 * 学员端登录上下文装载：每次请求按 sub 回查学员状态（04 §2.8 X9，禁用即时生效）。
 * 学员无角色/权限概念，LoginUser 仅承载身份与启用状态。
 */
@Component
public class StudentLoginUserLoader implements LoginUserLoader {

    private final StudentAccountService studentAccountService;

    public StudentLoginUserLoader(StudentAccountService studentAccountService) {
        this.studentAccountService = studentAccountService;
    }

    @Override
    public boolean supports(TokenAudience audience) {
        return audience == TokenAudience.PORTAL;
    }

    @Override
    public LoginUser load(TokenAudience audience, long userId, String account) {
        return studentAccountService.loadLoginUser(userId);
    }
}
