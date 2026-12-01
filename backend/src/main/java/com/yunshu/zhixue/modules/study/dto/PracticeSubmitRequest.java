package com.yunshu.zhixue.modules.study.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/**
 * 提交作答（P-P02）：只提交已作答的题目，未作答不判分不落库。
 *
 * @param answers 作答列表
 * @param mode    练习模式 1 顺序 / 2 随机（落 practice_record.mode，不传按 1）
 */
public record PracticeSubmitRequest(
        @NotEmpty(message = "作答不能为空")
        @Valid
        List<PracticeAnswerItem> answers,

        @Min(value = 1, message = "练习模式不合法")
        @Max(value = 2, message = "练习模式不合法")
        Integer mode
) {
}
