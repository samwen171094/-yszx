package com.yunshu.zhixue.modules.interview.dto;

import jakarta.validation.constraints.NotNull;

/**
 * 面试单题作答（P-I03 / P-I04 共用）。
 *
 * @param order          第 N 题（从 1 起）
 * @param studentAnswer  作答文本（未作答可为 null）
 * @param durationSeconds 该题用时（秒，可空）
 */
public record InterviewAnswerItem(
        @NotNull(message = "缺少题序")
        Integer order,

        String studentAnswer,

        Integer durationSeconds
) {
}
