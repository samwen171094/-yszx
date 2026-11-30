package com.yunshu.zhixue.modules.interview.dto;

/** 学员面试次数批量聚合行（MyBatis 结果映射用 POJO）。 */
public class StudentInterviewCount {

    private Long studentId;
    private long count;

    public Long getStudentId() {
        return studentId;
    }

    public void setStudentId(Long studentId) {
        this.studentId = studentId;
    }

    public long getCount() {
        return count;
    }

    public void setCount(long count) {
        this.count = count;
    }
}
