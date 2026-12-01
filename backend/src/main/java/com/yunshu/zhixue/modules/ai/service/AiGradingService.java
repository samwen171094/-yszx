package com.yunshu.zhixue.modules.ai.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * AI 能力层·简答批改（P-P02 ②）：题干 + 参考答案 + 学员作答 → 0~10 分、评语、关键要点。
 *
 * <p>本服务只负责提示词组织与结果解析；未配置 / 调用失败均抛异常，
 * 由刷题服务决定降级为关键词判分。</p>
 */
@Service
public class AiGradingService {

    private static final Logger log = LoggerFactory.getLogger(AiGradingService.class);
    private static final String PROMPT_PATH = "prompts/grade-short-answer.txt";

    private final AiChatClient chatClient;
    private final ObjectMapper objectMapper;

    public AiGradingService(AiChatClient chatClient, ObjectMapper objectMapper) {
        this.chatClient = chatClient;
        this.objectMapper = objectMapper;
    }

    /**
     * @throws IllegalArgumentException 参考答案为空（调用方转 20010）
     * @throws IllegalStateException    AI 未配置 / 调用失败（调用方降级关键词判分）
     */
    public AiGradingResult gradeShortAnswer(String question, String referenceAnswer, String studentAnswer) {
        if (referenceAnswer == null || referenceAnswer.isBlank()) {
            throw new IllegalArgumentException("简答题缺少参考答案，无法批改");
        }
        String prompt = AiChatClient.loadTemplate(PROMPT_PATH)
                .replace("{question}", question == null ? "" : question)
                .replace("{referenceAnswer}", referenceAnswer)
                .replace("{studentAnswer}", studentAnswer == null ? "" : studentAnswer);
        String content = chatClient.chat(prompt);
        return parseResult(content);
    }

    private AiGradingResult parseResult(String content) {
        try {
            JsonNode node = objectMapper.readTree(AiChatClient.stripCodeFence(content.trim()));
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
}
