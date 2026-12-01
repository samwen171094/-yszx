package com.yunshu.zhixue.modules.ai.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * AI 能力层配置（02 §3.2：OpenAI 兼容协议，密钥仅走环境变量）。
 * 未配置 base-url / api-key / model 时，调用方按契约降级（关键词判分）。
 */
@ConfigurationProperties(prefix = "yszx.ai")
public class AiProperties {

    /** OpenAI 兼容服务地址，如 https://api.deepseek.com/v1 */
    private String baseUrl;
    private String model;
    private String apiKey;
    private Duration timeout = Duration.ofSeconds(60);

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    public Duration getTimeout() {
        return timeout;
    }

    public void setTimeout(Duration timeout) {
        this.timeout = timeout;
    }

    /** 是否已配置到可调用的程度。 */
    public boolean isConfigured() {
        return baseUrl != null && !baseUrl.isBlank()
                && model != null && !model.isBlank()
                && apiKey != null && !apiKey.isBlank();
    }
}
