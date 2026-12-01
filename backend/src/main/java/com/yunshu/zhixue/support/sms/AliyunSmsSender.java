package com.yunshu.zhixue.support.sms;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * 阿里云号码认证服务·发送短信验证码（SendSmsVerifyCode，RPC 风格签名）。
 * 集成依据：控制台调用示例（host dynsapi.aliyuncs.com、form-urlencoded、HMAC-SHA1 签名）。
 */
@Component
public class AliyunSmsSender {

    private static final Logger log = LoggerFactory.getLogger(AliyunSmsSender.class);
    private static final DateTimeFormatter TIMESTAMP_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'").withZone(ZoneOffset.UTC);

    private final SmsProperties properties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public AliyunSmsSender(SmsProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    /**
     * 发送验证码短信（模板变量 code / min）。
     *
     * @throws IllegalStateException 未配置或发送失败（调用方转业务错误）
     */
    public void sendVerifyCode(String mobile, String code, int validMinutes) {
        if (!properties.isConfigured()) {
            throw new IllegalStateException("短信通道未配置");
        }

        Map<String, String> params = new LinkedHashMap<>();
        params.put("Action", "SendSmsVerifyCode");
        params.put("Version", properties.getApiVersion());
        params.put("Format", "JSON");
        params.put("AccessKeyId", properties.getAccessKeyId());
        params.put("SignatureMethod", "HMAC-SHA1");
        params.put("SignatureVersion", "1.0");
        params.put("SignatureNonce", UUID.randomUUID().toString());
        params.put("Timestamp", TIMESTAMP_FORMAT.format(Instant.now()));
        params.put("PhoneNumber", mobile);
        params.put("SignName", properties.getSignName());
        params.put("TemplateCode", properties.getTemplateCode());
        params.put("TemplateParam", "{\"code\":\"" + code + "\",\"min\":\"" + validMinutes + "\"}");
        params.put("Signature", sign(params));

        try {
            String body = formBody(params);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(properties.getEndpoint()))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            JsonNode node = objectMapper.readTree(response.body());
            String result = node.path("Code").asText("");
            if (!"OK".equals(result)) {
                log.warn("短信发送失败 mobile={} code={} message={}", mobile, result, node.path("Message").asText(""));
                throw new IllegalStateException("短信服务返回: " + node.path("Message").asText(result));
            }
            log.info("短信验证码已发送 mobile={} bizId={}", mobile, node.path("BizId").asText(""));
        } catch (IOException | InterruptedException ex) {
            if (ex instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            throw new IllegalStateException("短信服务调用失败", ex);
        }
    }

    /** 阿里云 RPC 签名（HMAC-SHA1）：参数按字典序编码拼接后签名。 */
    private String sign(Map<String, String> params) {
        try {
            TreeMap<String, String> sorted = new TreeMap<>(params);
            StringBuilder canonical = new StringBuilder();
            for (Map.Entry<String, String> entry : sorted.entrySet()) {
                if (canonical.length() > 0) {
                    canonical.append('&');
                }
                canonical.append(percentEncode(entry.getKey()))
                        .append('=')
                        .append(percentEncode(entry.getValue()));
            }
            String stringToSign = "POST&%2F&" + percentEncode(canonical.toString());
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec((properties.getAccessKeySecret() + "&").getBytes(StandardCharsets.UTF_8),
                    "HmacSHA1"));
            byte[] signed = mac.doFinal(stringToSign.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(signed);
        } catch (Exception ex) {
            throw new IllegalStateException("短信签名计算失败", ex);
        }
    }

    private static String formBody(Map<String, String> params) {
        StringBuilder body = new StringBuilder();
        for (Map.Entry<String, String> entry : params.entrySet()) {
            if (body.length() > 0) {
                body.append('&');
            }
            body.append(percentEncode(entry.getKey())).append('=').append(percentEncode(entry.getValue()));
        }
        return body.toString();
    }

    /** 阿里云 RPC 要求的百分号编码（RFC3986：空格 %20、* %2A、~ 不编码）。 */
    private static String percentEncode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8)
                .replace("+", "%20")
                .replace("*", "%2A")
                .replace("%7E", "~");
    }
}
