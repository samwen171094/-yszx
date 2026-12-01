package com.yunshu.zhixue.modules.interview.dto;

import java.math.BigDecimal;

/**
 * 学员端面试记录列表项（P-I07）。
 */
public record InterviewRecordPageItem(
        Long recordId,
        Long subjectId,
        String subjectName,
        Integer difficulty,
        Integer questionCount,
        BigDecimal overallScore,
        Integer totalDuration,
        String completedAt,
        boolean hasReport
) {
}
