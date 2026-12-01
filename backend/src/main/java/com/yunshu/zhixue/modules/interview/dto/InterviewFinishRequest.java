package com.yunshu.zhixue.modules.interview.dto;

import jakarta.validation.Valid;

import java.util.List;

/**
 * 结束面试入参（P-I04）：全量题作答（未作答题 studentAnswer=null、score=0，保证回放完整）。
 */
public record InterviewFinishRequest(
        @Valid
        List<InterviewAnswerItem> answers
) {
}
