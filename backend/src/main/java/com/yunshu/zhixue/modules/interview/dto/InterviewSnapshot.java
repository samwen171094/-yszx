package com.yunshu.zhixue.modules.interview.dto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 面试会话快照（Redis {@code interview:temp:{sessionId}}，TTL 24h，D4-4 不写库）：
 * 题目快照（含参考要点）+ 逐题评分暂存 + 作答暂存，finish 时单事务落库后删除。
 */
public class InterviewSnapshot {

    private Long studentId;
    private Long subjectId;
    private String subjectName;
    private Integer difficulty;
    private Integer questionCount;
    /** 开始时间（UTC ISO 字符串，便于 JSON 序列化） */
    private String startedAt;
    private List<Question> questions = new ArrayList<>();
    private List<Grade> grades = new ArrayList<>();
    private List<Answer> answers = new ArrayList<>();

    public static class Question {
        private int order;
        private Long questionId;
        private String content;
        private String referenceAnswer;
        private String source;

        public int getOrder() {
            return order;
        }

        public void setOrder(int order) {
            this.order = order;
        }

        public Long getQuestionId() {
            return questionId;
        }

        public void setQuestionId(Long questionId) {
            this.questionId = questionId;
        }

        public String getContent() {
            return content;
        }

        public void setContent(String content) {
            this.content = content;
        }

        public String getReferenceAnswer() {
            return referenceAnswer;
        }

        public void setReferenceAnswer(String referenceAnswer) {
            this.referenceAnswer = referenceAnswer;
        }

        public String getSource() {
            return source;
        }

        public void setSource(String source) {
            this.source = source;
        }
    }

    public static class Grade {
        private int order;
        private BigDecimal score;
        private String feedback;
        private boolean degraded;
        private List<String> referencePoints = new ArrayList<>();

        public int getOrder() {
            return order;
        }

        public void setOrder(int order) {
            this.order = order;
        }

        public BigDecimal getScore() {
            return score;
        }

        public void setScore(BigDecimal score) {
            this.score = score;
        }

        public String getFeedback() {
            return feedback;
        }

        public void setFeedback(String feedback) {
            this.feedback = feedback;
        }

        public boolean isDegraded() {
            return degraded;
        }

        public void setDegraded(boolean degraded) {
            this.degraded = degraded;
        }

        public List<String> getReferencePoints() {
            return referencePoints;
        }

        public void setReferencePoints(List<String> referencePoints) {
            this.referencePoints = referencePoints;
        }
    }

    public static class Answer {
        private int order;
        private String studentAnswer;
        private Integer durationSeconds;

        public int getOrder() {
            return order;
        }

        public void setOrder(int order) {
            this.order = order;
        }

        public String getStudentAnswer() {
            return studentAnswer;
        }

        public void setStudentAnswer(String studentAnswer) {
            this.studentAnswer = studentAnswer;
        }

        public Integer getDurationSeconds() {
            return durationSeconds;
        }

        public void setDurationSeconds(Integer durationSeconds) {
            this.durationSeconds = durationSeconds;
        }
    }

    public Long getStudentId() {
        return studentId;
    }

    public void setStudentId(Long studentId) {
        this.studentId = studentId;
    }

    public Long getSubjectId() {
        return subjectId;
    }

    public void setSubjectId(Long subjectId) {
        this.subjectId = subjectId;
    }

    public String getSubjectName() {
        return subjectName;
    }

    public void setSubjectName(String subjectName) {
        this.subjectName = subjectName;
    }

    public Integer getDifficulty() {
        return difficulty;
    }

    public void setDifficulty(Integer difficulty) {
        this.difficulty = difficulty;
    }

    public Integer getQuestionCount() {
        return questionCount;
    }

    public void setQuestionCount(Integer questionCount) {
        this.questionCount = questionCount;
    }

    public String getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(String startedAt) {
        this.startedAt = startedAt;
    }

    public List<Question> getQuestions() {
        return questions;
    }

    public void setQuestions(List<Question> questions) {
        this.questions = questions;
    }

    public List<Grade> getGrades() {
        return grades;
    }

    public void setGrades(List<Grade> grades) {
        this.grades = grades;
    }

    public List<Answer> getAnswers() {
        return answers;
    }

    public void setAnswers(List<Answer> answers) {
        this.answers = answers;
    }
}
