package com.yunshu.zhixue.modules.system.dto;

/**
 * 数据看板总览（A-D01）：统计卡 4 + 环比趋势文案。
 */
public record DashboardOverviewResponse(
        long subjectCount,
        long questionCount,
        long studentCount,
        long interviewCount,
        String subjectTrend,
        String questionTrend,
        String studentTrend,
        String interviewTrend
) {
}
