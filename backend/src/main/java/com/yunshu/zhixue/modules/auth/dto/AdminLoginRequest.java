package com.yunshu.zhixue.modules.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 后台登录入参（A-A01）。
 *
 * @param account  用户名或手机号
 * @param password 登录密码
 */
public record AdminLoginRequest(
        @NotBlank(message = "请输入账号")
        @Size(max = 50, message = "账号长度不能超过 50 位")
        String account,

        @NotBlank(message = "请输入密码")
        @Size(max = 100, message = "密码长度不正确")
        String password
) {
}
