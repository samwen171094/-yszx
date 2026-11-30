package com.yunshu.zhixue.modules.study.dto;

/**
 * 学员刷题统计（A-U01/A-U06/A-U08 注 2 口径）：学习天数 = practice_record 按 Asia/Shanghai
 * 日界对作答日期去重计数；practiceCount/correctCount 为明细计数。MyBatis 结果映射用 POJO。
 */
public class StudentPracticeStats {

    private Long studentId;
    private long studyDays;
    private long practiceCount;
    private long correctCount;

    public Long getStudentId() {
        return studentId;
    }

    public void setStudentId(Long studentId) {
        this.studentId = studentId;
    }

    public long getStudyDays() {
        return studyDays;
    }

    public void setStudyDays(long studyDays) {
        this.studyDays = studyDays;
    }

    public long getPracticeCount() {
        return practiceCount;
    }

    public void setPracticeCount(long practiceCount) {
        this.practiceCount = practiceCount;
    }

    public long getCorrectCount() {
        return correctCount;
    }

    public void setCorrectCount(long correctCount) {
        this.correctCount = correctCount;
    }
}
