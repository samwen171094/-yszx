package com.yunshu.zhixue.modules.ai.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * AI 能力层·模拟面试（P-I02 补生成题目 / P-I03 逐题评分 / P-I04 报告生成）。
 * 未配置或调用失败抛异常，由面试服务决定降级（评分降级关键词判分；出题/报告无降级）。
 */
@Service
public class AiInterviewService {

    private static final Logger log = LoggerFactory.getLogger(AiInterviewService.class);
    private static final String GEN_QUESTIONS_PATH = "prompts/generate-interview-questions.txt";
    private static final String GRADE_ANSWER_PATH = "prompts/grade-interview-answer.txt";
    private static final String REPORT_PATH = "prompts/generate-interview-report.txt";

    /** 面试六维能力（报告雷达固定维度）。 */
    public static final List<String> REPORT_DIMENSIONS =
            List.of("专业知识", "逻辑思维", "沟通表达", "问题解决", "岗位匹配", "应变能力");

    private final AiChatClient chatClient;
    private final ObjectMapper objectMapper;

    public AiInterviewService(AiChatClient chatClient, ObjectMapper objectMapper) {
        this.chatClient = chatClient;
        this.objectMapper = objectMapper;
    }

    /** P-I02 补生成快照题（含参考回答要点）。 */
    public List<GeneratedQuestion> generateQuestions(String subjectName, int difficulty, int count) {
        String prompt = AiChatClient.loadTemplate(GEN_QUESTIONS_PATH)
                .replace("{subjectName}", subjectName)
                .replace("{difficultyLabel}", difficultyLabel(difficulty))
                .replace("{count}", String.valueOf(count));
        try {
            JsonNode node = objectMapper.readTree(AiChatClient.stripCodeFence(chatClient.chat(prompt).trim()));
            List<GeneratedQuestion> questions = new ArrayList<>();
            node.path("questions").forEach(item -> questions.add(new GeneratedQuestion(
                    item.path("content").asText(""),
                    item.path("referenceAnswer").asText("")
            )));
            questions.removeIf(question -> question.content().isBlank());
            return questions;
        } catch (IOException ex) {
            log.warn("AI 面试题生成解析失败", ex);
            throw new IllegalStateException("AI 面试题生成失败", ex);
        }
    }

    /** P-I03 单题评分（非流式，降级判分时用）。 */
    public InterviewGrade gradeAnswer(String subjectName, String question, String referenceAnswer,
                                      String studentAnswer) {
        String prompt = buildGradePrompt(subjectName, question, referenceAnswer, studentAnswer);
        return parseGrade(chatClient.chat(prompt));
    }

    /**
     * P-I03 单题评分（流式）：仅把「评语」增量经 onToken 回调（模型输出为结构化 JSON，
     * 需过滤出 feedback 字段的文本流），最终返回结构化评分。流式失败抛异常（调用方决定降级）。
     */
    public InterviewGrade gradeAnswerStreaming(String subjectName, String question, String referenceAnswer,
                                               String studentAnswer, Consumer<String> onToken) {
        String prompt = buildGradePrompt(subjectName, question, referenceAnswer, studentAnswer);
        StringBuilder collected = new StringBuilder();
        StringBuilder emitted = new StringBuilder();
        chatClient.chatStream(prompt, token -> {
            collected.append(token);
            String feedbackSoFar = extractFeedback(collected.toString());
            if (feedbackSoFar.length() > emitted.length()) {
                onToken.accept(feedbackSoFar.substring(emitted.length()));
                emitted.setLength(0);
                emitted.append(feedbackSoFar);
            }
        });
        return parseGrade(collected.toString());
    }

    /** 从模型结构化输出中提取 feedback 字段当前已产出的文本（含转义还原）。 */
    private static String extractFeedback(String raw) {
        int keyIndex = raw.indexOf("\"feedback\"");
        if (keyIndex < 0) {
            return "";
        }
        int colon = raw.indexOf(':', keyIndex);
        int quote = raw.indexOf('"', colon + 1);
        if (colon < 0 || quote < 0) {
            return "";
        }
        int end = raw.length();
        for (int i = quote + 1; i < raw.length(); i++) {
            if (raw.charAt(i) == '"' && raw.charAt(i - 1) != '\\') {
                end = i;
                break;
            }
        }
        return raw.substring(quote + 1, end)
                .replace("\\n", "\n")
                .replace("\\\"", "\"")
                .replace("\\\\", "\\");
    }

    /** P-I04/P-I06 报告生成（6 维评估 + 优缺点 + 建议 + 提升卡）。 */
    public InterviewReportData generateReport(String subjectName, int difficulty, int questionCount,
                                              String questionReviewsText) {
        String prompt = AiChatClient.loadTemplate(REPORT_PATH)
                .replace("{subjectName}", subjectName)
                .replace("{difficultyLabel}", difficultyLabel(difficulty))
                .replace("{questionCount}", String.valueOf(questionCount))
                .replace("{questionReviews}", questionReviewsText);
        try {
            JsonNode node = objectMapper.readTree(AiChatClient.stripCodeFence(chatClient.chat(prompt).trim()));

            Map<String, Integer> dimensions = new LinkedHashMap<>();
            JsonNode dims = node.path("dimensions");
            for (String key : REPORT_DIMENSIONS) {
                dimensions.put(key, Math.max(0, Math.min(10, dims.path(key).asInt(6))));
            }
            List<String> strengths = readStringArray(node.path("strengths"));
            List<WeaknessItem> weaknesses = new ArrayList<>();
            node.path("weaknesses").forEach(item -> weaknesses.add(new WeaknessItem(
                    item.path("problem").asText(""), item.path("advice").asText(""))));
            List<String> suggestions = readStringArray(node.path("suggestions"));
            List<CardItem> cards = new ArrayList<>();
            node.path("improvementCards").forEach(item -> cards.add(new CardItem(
                    item.path("type").asText(""), item.path("content").asText(""))));
            return new InterviewReportData(dimensions, strengths, weaknesses, suggestions, cards);
        } catch (IOException ex) {
            log.warn("AI 面试报告生成解析失败", ex);
            throw new IllegalStateException("AI 面试报告生成失败", ex);
        }
    }

    private static String buildGradePrompt(String subjectName, String question, String referenceAnswer,
                                           String studentAnswer) {
        return AiChatClient.loadTemplate(GRADE_ANSWER_PATH)
                .replace("{subjectName}", subjectName)
                .replace("{question}", question == null ? "" : question)
                .replace("{referenceAnswer}", referenceAnswer == null ? "（无参考要点，按通用技术标准评判）" : referenceAnswer)
                .replace("{studentAnswer}", studentAnswer == null ? "" : studentAnswer);
    }

    private InterviewGrade parseGrade(String content) {
        try {
            JsonNode node = objectMapper.readTree(AiChatClient.stripCodeFence(content.trim()));
            int score = Math.max(0, Math.min(10, node.path("score").asInt(0)));
            String feedback = node.path("feedback").asText("暂无点评");
            List<String> points = readStringArray(node.path("referencePoints"));
            return new InterviewGrade(score, feedback, points);
        } catch (IOException ex) {
            log.warn("AI 面试评分解析失败 content={}", content, ex);
            throw new IllegalStateException("AI 面试评分解析失败", ex);
        }
    }

    private static List<String> readStringArray(JsonNode node) {
        List<String> values = new ArrayList<>();
        if (node != null && node.isArray()) {
            node.forEach(item -> values.add(item.asText()));
        }
        return values;
    }

    public static String difficultyLabel(int difficulty) {
        return switch (difficulty) {
            case 1 -> "简单";
            case 3 -> "困难";
            default -> "中等";
        };
    }

    // ===== 结构化结果 =====

    public record GeneratedQuestion(String content, String referenceAnswer) {
    }

    public record InterviewGrade(int score, String feedback, List<String> referencePoints) {
    }

    public record WeaknessItem(String problem, String advice) {
    }

    public record CardItem(String type, String content) {
    }

    public record InterviewReportData(
            Map<String, Integer> dimensions,
            List<String> strengths,
            List<WeaknessItem> weaknesses,
            List<String> suggestions,
            List<CardItem> improvementCards
    ) {
    }
}
