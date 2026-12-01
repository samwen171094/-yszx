package com.yunshu.zhixue.support.sms;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 阿里云号码认证服务（PNVS）短信验证码配置。
 * AccessKey 仅走环境变量（ALIYUN_SMS_ACCESS_KEY_ID / ALIYUN_SMS_ACCESS_KEY_SECRET），不进代码库；
 * 未配置 AccessKey 时短信通道不启用，验证码走开发态模拟（P-A01 既定口径）。
 */
@ConfigurationProperties(prefix = "yszx.sms")
public class SmsProperties {

    /** 短信签名（如「恒创联众」） */
    private String signName;
    /** 短信模板 CODE（如 100001，模板变量：code / min） */
    private String templateCode;
    /** 接口地址（PNVS SendSmsVerifyCode，RPC 风格） */
    private String endpoint = "https://dynsapi.aliyuncs.com";
    /** API 版本号（Version 参数，取自阿里云控制台 SDK 示例） */
    private String apiVersion;
    private String accessKeyId;
    private String accessKeySecret;

    public String getSignName() {
        return signName;
    }

    public void setSignName(String signName) {
        this.signName = signName;
    }

    public String getTemplateCode() {
        return templateCode;
    }

    public void setTemplateCode(String templateCode) {
        this.templateCode = templateCode;
    }

    public String getEndpoint() {
        return endpoint;
    }

    public void setEndpoint(String endpoint) {
        this.endpoint = endpoint;
    }

    public String getApiVersion() {
        return apiVersion;
    }

    public void setApiVersion(String apiVersion) {
        this.apiVersion = apiVersion;
    }

    public String getAccessKeyId() {
        return accessKeyId;
    }

    public void setAccessKeyId(String accessKeyId) {
        this.accessKeyId = accessKeyId;
    }

    public String getAccessKeySecret() {
        return accessKeySecret;
    }

    public void setAccessKeySecret(String accessKeySecret) {
        this.accessKeySecret = accessKeySecret;
    }

    /** 是否已配置到可发送的程度。 */
    public boolean isConfigured() {
        return notBlank(accessKeyId) && notBlank(accessKeySecret)
                && notBlank(signName) && notBlank(templateCode) && notBlank(apiVersion);
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }
}
