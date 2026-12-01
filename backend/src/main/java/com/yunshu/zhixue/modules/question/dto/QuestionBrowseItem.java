package com.yunshu.zhixue.modules.question.dto;

/**
 * 题目浏览列表项（P-B03，不含选项、解析与答案，D4-2）。
 *
 * @param doneCount    答题人数（practice_record 聚合）
 * @param accuracyRate 正确率（整数百分比；无作答为 null）
 */
public record QuestionBrowseItem(
        Long id,
        Integer type,
        Integer difficulty,
        String content,
        String subjectName,
        String stageName,
        String tags,
        Long doneCount,
        Integer accuracyRate
) {
}
