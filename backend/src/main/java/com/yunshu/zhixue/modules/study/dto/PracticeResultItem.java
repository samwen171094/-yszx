package com.yunshu.zhixue.modules.study.dto;

/**
 * 单题判分结果（P-P02 results[] 项）。
 *
 * @param questionId 题目 ID
 * @param type       题型（前端定位题目用）
 * @param isCorrect  客观题为判定结果、简答为 score&gt;=6
 * @param score      客观题 10/0，简答为批改得分
 * @param answer     正确答案展示值（单选标识 / 多选标识集合 / 判断·简答原文）
 * @param analysis   题目解析
 * @param aiFeedback 仅简答返回
 * @param degraded   仅简答可能为 true（降级关键词判分）
 */
public record PracticeResultItem(
        Long questionId,
        Integer type,
        boolean isCorrect,
        int score,
        String answer,
        String analysis,
        PracticeAiFeedback aiFeedback,
        Boolean degraded
) {
}
