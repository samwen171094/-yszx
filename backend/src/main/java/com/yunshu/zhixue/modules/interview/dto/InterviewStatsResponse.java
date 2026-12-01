package com.yunshu.zhixue.modules.interview.dto;

import java.math.BigDecimal;

/**
 * 面试统计（P-I08）。
 */
public record InterviewStatsResponse(
        long interviewTotal,
        BigDecimal avgScore,
        BigDecimal maxScore,
        long totalDuration
) {
}
