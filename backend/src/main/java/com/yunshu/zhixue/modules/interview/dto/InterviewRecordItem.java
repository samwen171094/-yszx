package com.yunshu.zhixue.modules.interview.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * AI 面试记录展示项（A-U07）：overallScore 满分 10.0 可空；difficulty 为数值枚举由前端映射。
 */
public record InterviewRecordItem(
        Long id,
        LocalDateTime completedAt,
        String subjectName,
        Integer difficulty,
        Integer questionCount,
        BigDecimal overallScore
) {
}
