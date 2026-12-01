package com.yunshu.zhixue.modules.ai.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yunshu.zhixue.modules.ai.config.AiProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StreamUtils;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * AI 能力层·简答批改（02 §3.2）：OpenAI 兼容协议 /chat/completions，结构化 JSON 输出。
 *
 * <p>本服务只负责模型调用与结果解析；未配置 / 调用失败均抛异常，
 * 由业务方（刷题服务）决定降级为关键词判分（P-P02 ②）。</p>
 */
@Service
public class AiGradingService {

    private static final Logger log = LoggerFactory.getLogger(AiGradingService.class);
    private static final String PROMPT_PATH = "prompts/grade-short-answer.txt";

    private final AiProperties properties;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public AiGradingService(AiProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) properties.getTimeout().toMillis());
        factory.setReadTimeout((int) properties.getTimeout().toMillis());
        this.restClient = RestClient.builder().requestFactory(factory).build();
    }

    /**
     * 简答批改：题干 + 参考答案 + 学员作答 → 0~10 分、评语、关键要点。
     *
     * @throws IllegalArgumentException 参考答案为空（调用方转 20010）
     * @throws IllegalStateException    AI 未配置（调用方降级关键词判分）
     * @throws RuntimeException         模型调用/解析失败（调用方降级关键词判分）
     */
    public AiGradingResult gradeShortAnswer(String question, String referenceAnswer, String studentAnswer) {
        if (referenceAnswer == null || referenceAnswer.isBlank()) {
            throw new IllegalArgumentException("简答题缺少参考答案，无法批改");
        }
        if (!properties.isConfigured()) {
            throw new IllegalStateException("AI 批改服务未配置");
        }

        String prompt = buildPrompt(question, referenceAnswer, studentAnswer);
        String content = callModel(prompt);
        return parseResult(content);
    }

    private String buildPrompt(String question, String referenceAnswer, String studentAnswer) {
        String template = loadTemplate();
        return template
                .replace("{question}", question == null ? "" : question)
                .replace("{referenceAnswer}", referenceAnswer)
                .replace("{studentAnswer}", studentAnswer == null ? "" : studentAnswer);
    }

    private String callModel(String prompt) {
        Map<String, Object> body = Map.of(
                "model", properties.getModel(),
                "messages", List.of(Map.of("role", "user", "content", prompt)),
                "temperature", 0.2
        );
        JsonNode response = restClient.post()
                .uri(properties.getBaseUrl().replaceAll("/$", "") + "/chat/completions")
                .header("Authorization", "Bearer " + properties.getApiKey())
                .header("Content-Type", "application/json")
                .body(body)
                .retrieve()
                .body(JsonNode.class);
        if (response == null
                || !response.has("choices")
                || response.get("choices").isEmpty()
                || !response.get("choices").get(0).has("message")) {
            throw new IllegalStateException("AI 批改服务返回结构异常");
        }
        return response.get("choices").get(0).get("message").path("content").asText("");
    }

    private AiGradingResult parseResult(String content) {
        try {
            String json = stripCodeFence(content.trim());
            JsonNode node = objectMapper.readTree(json);
            int score = Math.max(0, Math.min(10, node.path("score").asInt(0)));
            String feedback = node.path("feedback").asText("暂无评语");
            List<String> keyPoints = new ArrayList<>();
            if (node.has("keyPoints") && node.get("keyPoints").isArray()) {
                node.get("keyPoints").forEach(point -> keyPoints.add(point.asText()));
            }
            return new AiGradingResult(score, feedback, keyPoints);
        } catch (IOException ex) {
            log.warn("AI 批改结果解析失败 content={}", content, ex);
            throw new IllegalStateException("AI 批改结果解析失败", ex);
        }
    }

    /** 模型可能用 ```json 代码块包裹输出 */
    private static String stripCodeFence(String text) {
        if (text.startsWith("```")) {
            int firstNewline = text.indexOf('\n');
            int closing = text.lastIndexOf("```");
            if (firstNewline > 0 && closing > firstNewline) {
                return text.substring(firstNewline + 1, closing).trim();
            }
        }
        return text;
    }

    private static String loadTemplate() {
        try (InputStream stream = new ClassPathResource(PROMPT_PATH).getInputStream()) {
            return StreamUtils.copyToString(stream, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalStateException("批改提示词模板缺失: " + PROMPT_PATH, ex);
        }
    }
}
