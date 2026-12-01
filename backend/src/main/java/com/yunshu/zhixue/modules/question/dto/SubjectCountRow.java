package com.yunshu.zhixue.modules.question.dto;

/**
 * 学科题目计数行（MyBatis 结果映射用 POJO）。
 */
public class SubjectCountRow {

    private Long subjectId;
    private long cnt;

    public Long getSubjectId() {
        return subjectId;
    }

    public void setSubjectId(Long subjectId) {
        this.subjectId = subjectId;
    }

    public long getCnt() {
        return cnt;
    }

    public void setCnt(long cnt) {
        this.cnt = cnt;
    }
}
