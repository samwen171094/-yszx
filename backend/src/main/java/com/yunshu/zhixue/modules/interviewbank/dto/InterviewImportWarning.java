package com.yunshu.zhixue.modules.interviewbank.dto;

/** 导入预览警告行（警告行照常入库；当前仅「难度留空」一种，D4-21 收窄）。 */
public record InterviewImportWarning(int row, String reason) {
}
