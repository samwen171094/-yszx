package com.yunshu.zhixue.modules.question.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 题目详情（A-Q03）：answer 随题型（判断=「正确/错误」、简答=参考答案原文、单选/多选=null）；
 * 答题统计 doneCount/correctCount/accuracyRate 由 practice_record 聚合（05 §7.3 口径）。
 */
public record QuestionDetailResponse(
        Long id,
        Long stageId,
        String stageName,
        Long subjectId,
        String subjectName,
        Integer type,
        Integer difficulty,
        String content,
        List<QuestionOptionItem> options,
        String answer,
        String analysis,
        String tags,
        Integer status,
        String rejectReason,
        LocalDateTime createdAt,
        long doneCount,
        long correctCount,
        int accuracyRate
) {
}
