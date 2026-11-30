package com.yunshu.zhixue.modules.interviewbank.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * 手工录入 / 编辑全字段覆盖（A-I03/A-I04，D4-19）：编辑须回填全部字段，未填即清空；
 * 来源三字段由服务端在录入时填写、编辑不改变。
 */
public record InterviewQuestionRequest(
        @NotNull(message = "请选择所属学科")
        @Positive(message = "所属学科不正确")
        Long subjectId,

        @NotBlank(message = "请输入题干")
        @Size(max = 2000, message = "题干不能超过 2000 字符")
        String content,

        @Size(max = 20000, message = "参考答案不能超过 20000 字符")
        String referenceAnswer,

        @Size(max = 50, message = "主题不能超过 50 字符")
        String topic,

        @Min(value = 1, message = "难度取值不正确")
        @Max(value = 3, message = "难度取值不正确")
        Integer difficulty,

        @Size(max = 255, message = "标签不能超过 255 位")
        String tags
) {
}
