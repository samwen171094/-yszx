package com.yunshu.zhixue.modules.study.dto;

/**
 * 题目批量答题统计行（practice_record 聚合，MyBatis 结果映射用 POJO）。
 */
public class QuestionPracticeRow {

    private Long questionId;
    private long doneCount;
    private long correctCount;

    public Long getQuestionId() {
        return questionId;
    }

    public void setQuestionId(Long questionId) {
        this.questionId = questionId;
    }

    public long getDoneCount() {
        return doneCount;
    }

    public void setDoneCount(long doneCount) {
        this.doneCount = doneCount;
    }

    public long getCorrectCount() {
        return correctCount;
    }

    public void setCorrectCount(long correctCount) {
        this.correctCount = correctCount;
    }
}
