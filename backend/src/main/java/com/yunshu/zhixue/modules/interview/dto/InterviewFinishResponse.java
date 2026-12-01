package com.yunshu.zhixue.modules.interview.dto;

import java.math.BigDecimal;

/**
 * 结束面试响应（P-I04）。报告生成失败时 reportId 为 null（记录仍落库，可 P-I06 重新生成）。
 */
public record InterviewFinishResponse(Long reportId, BigDecimal overallScore) {
}
