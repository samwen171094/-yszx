package com.yunshu.zhixue.modules.auth.controller.portal;

import com.yunshu.zhixue.common.constant.SecurityConstants;
import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.modules.auth.dto.PortalPasswordLoginRequest;
import com.yunshu.zhixue.modules.auth.dto.PortalRegisterRequest;
import com.yunshu.zhixue.modules.auth.dto.PortalSmsCodeRequest;
import com.yunshu.zhixue.modules.auth.dto.PortalSmsCodeResponse;
import com.yunshu.zhixue.modules.auth.dto.PortalSmsLoginRequest;
import com.yunshu.zhixue.modules.auth.dto.PortalTokenResponse;
import com.yunshu.zhixue.modules.auth.service.PortalAuthService;
import com.yunshu.zhixue.modules.auth.service.SmsCodeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 学员端认证接口（04 §4.1 P-A01~P-A04、P-A07、P-A08）。
 * P-A05/P-A06 找回密码本轮未实现（契约保留）。
 */
@RestController
@RequestMapping("/api/portal/v1/auth")
@Tag(name = "学员端-认证")
public class PortalAuthController {

    private static final int SMS_EXPIRE_SECONDS = 300;

    private final SmsCodeService smsCodeService;
    private final PortalAuthService portalAuthService;

    public PortalAuthController(SmsCodeService smsCodeService, PortalAuthService portalAuthService) {
        this.smsCodeService = smsCodeService;
        this.portalAuthService = portalAuthService;
    }

    @PostMapping("/sms-code")
    @Operation(summary = "发送短信验证码（P-A01）")
    public ApiResponse<PortalSmsCodeResponse> sendSmsCode(@Valid @RequestBody PortalSmsCodeRequest request) {
        String devCode = smsCodeService.send(request.mobile(), request.type());
        return ApiResponse.ok(new PortalSmsCodeResponse(SMS_EXPIRE_SECONDS, devCode));
    }

    @PostMapping("/register")
    @Operation(summary = "学员注册（P-A02）")
    public ApiResponse<PortalTokenResponse> register(@Valid @RequestBody PortalRegisterRequest request) {
        return ApiResponse.ok(portalAuthService.register(request.mobile(), request.code(), request.password()));
    }

    @PostMapping("/login/password")
    @Operation(summary = "密码登录（P-A03）")
    public ApiResponse<PortalTokenResponse> loginByPassword(@Valid @RequestBody PortalPasswordLoginRequest request) {
        return ApiResponse.ok(portalAuthService.loginByPassword(request.account(), request.password()));
    }

    @PostMapping("/login/sms")
    @Operation(summary = "验证码登录（P-A04）")
    public ApiResponse<PortalTokenResponse> loginBySms(@Valid @RequestBody PortalSmsLoginRequest request) {
        return ApiResponse.ok(portalAuthService.loginBySms(request.mobile(), request.code()));
    }

    @PostMapping("/refresh")
    @Operation(summary = "刷新学员端令牌（P-A07）")
    public ApiResponse<PortalTokenResponse> refresh(
            @RequestHeader(value = SecurityConstants.REFRESH_TOKEN_HEADER, required = false) String refreshToken) {
        return ApiResponse.ok(portalAuthService.refresh(refreshToken));
    }

    @PostMapping("/logout")
    @Operation(summary = "学员登出（P-A08，幂等）")
    public ApiResponse<Void> logout(
            HttpServletRequest request,
            @RequestHeader(value = SecurityConstants.REFRESH_TOKEN_HEADER, required = false) String refreshToken) {
        portalAuthService.logout(resolveAccessToken(request), refreshToken);
        return ApiResponse.ok();
    }

    private static String resolveAccessToken(HttpServletRequest request) {
        String header = request.getHeader(SecurityConstants.TOKEN_HEADER);
        if (header != null && header.startsWith(SecurityConstants.TOKEN_PREFIX)) {
            String token = header.substring(SecurityConstants.TOKEN_PREFIX.length()).trim();
            return token.isEmpty() ? null : token;
        }
        return null;
    }
}
