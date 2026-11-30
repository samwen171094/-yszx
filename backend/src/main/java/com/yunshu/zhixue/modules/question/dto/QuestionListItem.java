package com.yunshu.zhixue.modules.question.dto;

import java.time.LocalDateTime;

/**
 * 题目列表行（A-Q02，原型表格列所需字段；答题统计只在详情返回）。
 */
public record QuestionListItem(
        Long id,
        String content,
        Long stageId,
        String stageName,
        Long subjectId,
        String subjectName,
        Integer type,
        Integer difficulty,
        Integer status,
        LocalDateTime createdAt
) {
}
