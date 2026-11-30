package com.yunshu.zhixue.modules.auth.dto;

/**
 * 管理端双令牌响应（登录 / 刷新）。
 */
public record AdminTokenResponse(String accessToken, String refreshToken) {
}
