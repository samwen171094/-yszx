package com.yunshu.zhixue.modules.interviewbank.dto;

import java.time.LocalDateTime;

/**
 * 面试题详情（A-I02）：参考答案原样文本（保留换行、不渲染 Markdown，Q1 定稿）；来源三字段只讲出处。
 */
public record InterviewQuestionDetailResponse(
        Long id,
        Long subjectId,
        String subjectName,
        String content,
        String referenceAnswer,
        String topic,
        Integer difficulty,
        String tags,
        Integer sourceType,
        String sourceDocName,
        Integer sourceSeq,
        LocalDateTime createdAt
) {
}
