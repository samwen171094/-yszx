package com.yunshu.zhixue.modules.auth.dto;

/**
 * 学员端双令牌响应（P-A02/P-A03/P-A04/P-A07）。
 *
 * @param accessToken  访问令牌（JWT，aud=portal）
 * @param refreshToken 刷新令牌（轮换签发，旧令牌立即失效）
 */
public record PortalTokenResponse(String accessToken, String refreshToken) {
}
