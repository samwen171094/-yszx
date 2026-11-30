package com.yunshu.zhixue.modules.question.dto;

import jakarta.validation.constraints.NotBlank;

/** 题库导入确认（A-Q13）：凭预览 token 单事务入库并消费 token。 */
public record QuestionImportConfirmRequest(
        @NotBlank(message = "导入预览 token 不能为空")
        String token
) {
}
