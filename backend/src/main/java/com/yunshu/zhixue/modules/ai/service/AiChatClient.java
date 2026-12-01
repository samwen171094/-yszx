package com.yunshu.zhixue.modules.ai.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yunshu.zhixue.modules.ai.config.AiProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * OpenAI 兼容聊天客户端（02 §3.2 AI 能力层）：统一的非流式 / 流式（SSE）调用出口。
 * 未配置或调用失败抛异常，由业务方决定降级。
 */
@Component
public class AiChatClient {

    private final AiProperties properties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public AiChatClient(AiProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(properties.getTimeout())
                .build();
    }

    /** 非流式调用，返回首个 choice 的完整文本。 */
    public String chat(String prompt) {
        ensureConfigured();
        try {
            HttpRequest request = baseRequest()
                    .POST(HttpRequest.BodyPublishers.ofString(
                            objectMapper.writeValueAsString(body(prompt, false))))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            ensureOk(response.statusCode());
            JsonNode node = objectMapper.readTree(response.body());
            return extractContent(node);
        } catch (IOException | InterruptedException ex) {
            if (ex instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            throw new IllegalStateException("AI 服务调用失败", ex);
        }
    }

    /**
     * 流式调用（SSE）：模型每产出一段增量文本回调 onToken。
     * 兼容 OpenAI 兼容协议的 {@code data: {...}} / {@code data: [DONE]} 事件流。
     */
    public void chatStream(String prompt, Consumer<String> onToken) {
        ensureConfigured();
        try {
            HttpRequest request = baseRequest()
                    .POST(HttpRequest.BodyPublishers.ofString(
                            objectMapper.writeValueAsString(body(prompt, true))))
                    .build();
            HttpResponse<java.util.stream.Stream<String>> response =
                    httpClient.send(request, HttpResponse.BodyHandlers.ofLines());
            ensureOk(response.statusCode());
            response.body().forEach(line -> {
                if (!line.startsWith("data:")) {
                    return;
                }
                String payload = line.substring(5).trim();
                if (payload.isEmpty() || "[DONE]".equals(payload)) {
                    return;
                }
                try {
                    JsonNode node = objectMapper.readTree(payload);
                    String delta = node.path("choices").get(0).path("delta").path("content").asText("");
                    if (!delta.isEmpty()) {
                        onToken.accept(delta);
                    }
                } catch (IOException ignored) {
                    // 心跳/非内容帧跳过
                }
            });
        } catch (IOException | InterruptedException ex) {
            if (ex instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            throw new IllegalStateException("AI 服务调用失败", ex);
        }
    }

    private HttpRequest.Builder baseRequest() {
        return HttpRequest.newBuilder()
                .uri(URI.create(properties.getBaseUrl().replaceAll("/$", "") + "/chat/completions"))
                .timeout(Duration.ofSeconds(Math.max(properties.getTimeout().toSeconds(), 60)))
                .header("Authorization", "Bearer " + properties.getApiKey())
                .header("Content-Type", "application/json")
                .header("Accept", "text/event-stream");
    }

    private Map<String, Object> body(String prompt, boolean stream) {
        Map<String, Object> body = new java.util.HashMap<>();
        body.put("model", properties.getModel());
        body.put("messages", List.of(Map.of("role", "user", "content", prompt)));
        body.put("temperature", 0.3);
        if (stream) {
            body.put("stream", true);
        }
        return body;
    }

    private static String extractContent(JsonNode node) {
        if (node == null || !node.has("choices") || node.get("choices").isEmpty()) {
            throw new IllegalStateException("AI 服务返回结构异常");
        }
        return node.get("choices").get(0).path("message").path("content").asText("");
    }

    private void ensureConfigured() {
        if (!properties.isConfigured()) {
            throw new IllegalStateException("AI 服务未配置");
        }
    }

    private static void ensureOk(int statusCode) {
        if (statusCode < 200 || statusCode >= 300) {
            throw new IllegalStateException("AI 服务返回状态异常: " + statusCode);
        }
    }

    /** 提示词模板加载（classpath）。 */
    public static String loadTemplate(String path) {
        try (InputStream stream = new org.springframework.core.io.ClassPathResource(path).getInputStream()) {
            return StreamUtils.copyToString(stream, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalStateException("提示词模板缺失: " + path, ex);
        }
    }

    /** 剥离 ```json 代码块包裹。 */
    public static String stripCodeFence(String text) {
        if (text.startsWith("```")) {
            int firstNewline = text.indexOf('\n');
            int closing = text.lastIndexOf("```");
            if (firstNewline > 0 && closing > firstNewline) {
                return text.substring(firstNewline + 1, closing).trim();
            }
        }
        return text;
    }
}
