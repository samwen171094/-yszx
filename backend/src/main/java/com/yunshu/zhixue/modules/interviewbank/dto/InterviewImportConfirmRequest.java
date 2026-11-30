package com.yunshu.zhixue.modules.interviewbank.dto;

import jakarta.validation.constraints.NotBlank;

/** 面试题导入确认（A-I08）：入参仅 previewToken，单事务入库并消费 token。 */
public record InterviewImportConfirmRequest(
        @NotBlank(message = "导入预览 token 不能为空")
        String previewToken
) {
}
