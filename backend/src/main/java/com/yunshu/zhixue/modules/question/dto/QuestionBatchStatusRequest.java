package com.yunshu.zhixue.modules.question.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

/** 批量上架/下架（A-Q10）。 */
public record QuestionBatchStatusRequest(
        @NotEmpty(message = "请选择题目")
        @Size(max = 500, message = "单次最多操作 500 道题")
        List<@Positive(message = "题目不正确") Long> ids,

        @NotBlank(message = "操作类型不能为空")
        String action
) {
}
