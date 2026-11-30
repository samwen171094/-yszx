package com.yunshu.zhixue.modules.interviewbank.dto;

import java.time.LocalDateTime;

/**
 * 面试题列表行（A-I01，原型表格列：题目/来源/难度/主题/操作 + 所属学科）。
 */
public record InterviewQuestionListItem(
        Long id,
        Long subjectId,
        String subjectName,
        String content,
        String topic,
        Integer difficulty,
        Integer sourceType,
        String sourceDocName,
        Integer sourceSeq,
        LocalDateTime createdAt
) {
}
