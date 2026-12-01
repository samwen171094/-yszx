package com.yunshu.zhixue.modules.interview.dto;

import java.util.List;

/**
 * 面试配置（P-I01）。
 *
 * @param remainingCount 今日剩余 AI 面试次数（每日 5 次，上海日界重置）
 */
public record InterviewConfigResponse(
        List<SubjectOption> subjects,
        List<Integer> difficulties,
        List<Integer> questionCountOptions,
        int defaultCount,
        long remainingCount,
        int timeoutMinutes
) {

    public record SubjectOption(Long subjectId, String subjectName) {
    }
}
