package com.yunshu.zhixue.modules.study.dto;

import jakarta.validation.constraints.NotNull;

/**
 * 单题作答（P-P02）。
 *
 * @param questionId     题目 ID
 * @param answer         作答：单选选项键（A）/ 多选键集合（ABD）/ 判断「正确|错误」/ 简答文本
 * @param durationSeconds 该题用时（秒，可空）
 */
public record PracticeAnswerItem(
        @NotNull(message = "缺少题目")
        Long questionId,

        String answer,

        Integer durationSeconds
) {
}
