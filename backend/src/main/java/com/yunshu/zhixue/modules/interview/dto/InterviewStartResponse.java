package com.yunshu.zhixue.modules.interview.dto;

import java.util.List;

/**
 * 发起面试响应（P-I02）：题目不含答案；source 标记 bank 题库 / ai 快照题。
 */
public record InterviewStartResponse(String sessionId, List<QuestionItem> questions, int questionCount) {

    public record QuestionItem(int order, Long subjectId, Integer difficulty, String content, String source) {
    }
}
