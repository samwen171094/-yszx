package com.yunshu.zhixue.modules.question.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 新增/编辑提交的选项（有序数组项）：服务端按数组顺序落 option_key = A、B、C…（选项落库口径）。
 */
public record QuestionOptionInput(
        @NotBlank(message = "选项内容不能为空")
        @Size(max = 500, message = "选项内容不能超过 500 位")
        String optionText,

        Boolean isCorrect
) {
}
