package com.yunshu.zhixue.modules.study.dto;

/**
 * 题目答题统计（practice_record 聚合，03 §6：明细流水为事实来源，不冗余存储）。
 */
public record PracticeQuestionStats(long doneCount, long correctCount) {
}
