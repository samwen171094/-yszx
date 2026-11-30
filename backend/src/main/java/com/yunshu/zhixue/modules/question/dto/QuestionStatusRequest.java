package com.yunshu.zhixue.modules.question.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 题目上架/下架（A-Q08）：action = "on"（上架/重新上架）| "off"（下架），非法流转 30006。
 */
public record QuestionStatusRequest(
        @NotBlank(message = "操作类型不能为空")
        String action
) {
}
