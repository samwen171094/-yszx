package com.yunshu.zhixue.modules.study.dto;

import java.time.LocalDateTime;

/**
 * 错题列表联查行（wrong_question JOIN question，MyBatis 结果映射用 POJO）。
 */
public class WrongQuestionRow {

    private Long id;
    private Long questionId;
    private Integer type;
    private String content;
    private String analysis;
    private String userAnswer;
    private long errorCount;
    private long correctedCount;
    private Integer status;
    private LocalDateTime lastWrongAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getQuestionId() {
        return questionId;
    }

    public void setQuestionId(Long questionId) {
        this.questionId = questionId;
    }

    public Integer getType() {
        return type;
    }

    public void setType(Integer type) {
        this.type = type;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getAnalysis() {
        return analysis;
    }

    public void setAnalysis(String analysis) {
        this.analysis = analysis;
    }

    public String getUserAnswer() {
        return userAnswer;
    }

    public void setUserAnswer(String userAnswer) {
        this.userAnswer = userAnswer;
    }

    public long getErrorCount() {
        return errorCount;
    }

    public void setErrorCount(long errorCount) {
        this.errorCount = errorCount;
    }

    public long getCorrectedCount() {
        return correctedCount;
    }

    public void setCorrectedCount(long correctedCount) {
        this.correctedCount = correctedCount;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public LocalDateTime getLastWrongAt() {
        return lastWrongAt;
    }

    public void setLastWrongAt(LocalDateTime lastWrongAt) {
        this.lastWrongAt = lastWrongAt;
    }
}
