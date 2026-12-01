package com.yunshu.zhixue.modules.auth.dto;

/**
 * 短信验证码发送结果（P-A01）。
 *
 * @param expireSeconds 验证码有效期（秒）
 * @param devCode       验证码明文：仅 dev profile 返回，生产恒为 null（真流程 + 开发态模拟通道）
 */
public record PortalSmsCodeResponse(int expireSeconds, String devCode) {
}
