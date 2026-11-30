package com.yunshu.zhixue.modules.question.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 新增/编辑题目（A-Q04/A-Q05，全量覆盖语义）。选项规则（2~6 项、正确项数量）按题型在服务端校验。
 */
public record QuestionRequest(
        @NotNull(message = "请选择阶段")
        @Positive(message = "阶段不正确")
        Long stageId,

        @NotNull(message = "请选择题型")
        @Min(value = 1, message = "题型取值不正确")
        @Max(value = 4, message = "题型取值不正确")
        Integer type,

        @NotNull(message = "请选择难度")
        @Min(value = 1, message = "难度取值不正确")
        @Max(value = 3, message = "难度取值不正确")
        Integer difficulty,

        @NotBlank(message = "请输入题干")
        @Size(max = 10000, message = "题干不能超过 10000 位")
        String content,

        @Size(max = 6, message = "选项最多 6 个")
        List<@Valid QuestionOptionInput> options,

        @Size(max = 10000, message = "参考答案不能超过 10000 位")
        String answer,

        @Size(max = 10000, message = "解析不能超过 10000 位")
        String analysis,

        @Size(max = 255, message = "标签不能超过 255 位")
        String tags
) {
}
