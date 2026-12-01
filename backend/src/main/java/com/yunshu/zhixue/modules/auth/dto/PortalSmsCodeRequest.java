package com.yunshu.zhixue.modules.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * 发送短信验证码入参（P-A01）。
 *
 * @param mobile 手机号（11 位）
 * @param type   短信场景：register / login / reset
 */
public record PortalSmsCodeRequest(
        @NotBlank(message = "请输入手机号")
        @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
        String mobile,

        @NotBlank(message = "请选择验证码类型")
        @Pattern(regexp = "^(register|login|reset)$", message = "验证码类型不合法")
        String type
) {
}
