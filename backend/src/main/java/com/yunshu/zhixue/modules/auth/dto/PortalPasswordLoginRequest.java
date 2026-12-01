package com.yunshu.zhixue.modules.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 密码登录入参（P-A03）。account 为手机号或邮箱，不支持昵称登录。
 *
 * @param account  手机号或邮箱
 * @param password 密码
 */
public record PortalPasswordLoginRequest(
        @NotBlank(message = "请输入手机号或邮箱")
        @Size(max = 100, message = "账号长度不能超过 100 位")
        String account,

        @NotBlank(message = "请输入密码")
        @Size(max = 20, message = "密码长度不正确")
        String password
) {
}
