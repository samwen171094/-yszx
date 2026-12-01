package com.yunshu.zhixue.modules.interview.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 面试报告详情（P-I05）。
 *
 * @param overallScore 综合评分（0.0-10.0）
 * @param trendDelta   相比上一条面试的变化（无上一条为 null，前端不展示趋势，Q5）
 * @param dimensions   6 维能力分数
 * @param improveCards 3 张提升卡
 * @param questionReviews 逐题回放（含评分与反馈）
 * @param aiCoverage   AI 快照题占比（0~100 整数百分比）
 */
public record InterviewReportResponse(
        BigDecimal overallScore,
        BigDecimal trendDelta,
        Map<String, Integer> dimensions,
        List<String> strengths,
        List<Weakness> weaknesses,
        List<String> suggestions,
        List<ImproveCard> improveCards,
        List<QuestionReview> questionReviews,
        Integer aiCoverage,
        Long recordId,
        Long subjectId,
        String subjectName,
        Integer difficulty,
        String completedAt
) {

    /** 待提升项 = 问题描述 + 一句指导建议。 */
    public record Weakness(String problem, String advice) {
    }

    /** 能力提升卡。 */
    public record ImproveCard(String type, String content) {
    }

    /** 逐题回放。 */
    public record QuestionReview(int order, String questionText, String studentAnswer,
                                 BigDecimal score, String feedback, boolean answered) {
    }
}
