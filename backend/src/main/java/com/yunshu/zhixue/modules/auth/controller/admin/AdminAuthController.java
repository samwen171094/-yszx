package com.yunshu.zhixue.modules.auth.controller.admin;

import com.yunshu.zhixue.common.constant.SecurityConstants;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.common.util.ClientIpUtils;
import com.yunshu.zhixue.modules.auth.dto.AdminLoginRequest;
import com.yunshu.zhixue.modules.auth.dto.AdminProfileResponse;
import com.yunshu.zhixue.modules.auth.dto.AdminTokenResponse;
import com.yunshu.zhixue.modules.auth.service.AdminAuthService;
import com.yunshu.zhixue.security.LoginUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理端认证接口（04 §5.1 A-A01 ~ A-A04）。
 */
@RestController
@RequestMapping("/api/admin/v1/auth")
@Tag(name = "管理端-认证")
public class AdminAuthController {

    private final AdminAuthService adminAuthService;

    public AdminAuthController(AdminAuthService adminAuthService) {
        this.adminAuthService = adminAuthService;
    }

    @PostMapping("/login")
    @Operation(summary = "后台账号登录")
    public ApiResponse<AdminTokenResponse> login(@Valid @RequestBody AdminLoginRequest request,
                                                 HttpServletRequest servletRequest) {
        return ApiResponse.ok(adminAuthService.login(
                request.account(), request.password(), ClientIpUtils.resolve(servletRequest)));
    }

    @PostMapping("/refresh")
    @Operation(summary = "刷新管理端令牌")
    public ApiResponse<AdminTokenResponse> refresh(
            @RequestHeader(value = SecurityConstants.REFRESH_TOKEN_HEADER, required = false) String refreshToken) {
        return ApiResponse.ok(adminAuthService.refresh(refreshToken));
    }

    @PostMapping("/logout")
    @Operation(summary = "后台登出")
    public ApiResponse<Void> logout(
            HttpServletRequest request,
            @RequestHeader(value = SecurityConstants.REFRESH_TOKEN_HEADER, required = false) String refreshToken,
            @AuthenticationPrincipal LoginUser current) {
        adminAuthService.logout(
                resolveAccessToken(request),
                refreshToken,
                current.getUserId(),
                current.getAccount(),
                ClientIpUtils.resolve(request)
        );
        return ApiResponse.ok();
    }

    @GetMapping("/profile")
    @Operation(summary = "当前管理员信息")
    public ApiResponse<AdminProfileResponse> profile(@AuthenticationPrincipal LoginUser loginUser) {
        if (loginUser == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        List<String> permissions = loginUser.getPermissions().stream().sorted().toList();
        return ApiResponse.ok(new AdminProfileResponse(
                loginUser.getUserId(),
                loginUser.getAccount(),
                loginUser.getRoleId(),
                loginUser.getRoleName(),
                loginUser.getRoleCode(),
                permissions
        ));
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
