package com.yunshu.zhixue.modules.interview.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/**
 * 逐题评分入参（P-I03）：按 order 顺序逐题评分并流式返回。
 */
public record InterviewAnswersRequest(
        @NotEmpty(message = "作答不能为空")
        @Valid
        List<InterviewAnswerItem> answers
) {
}
