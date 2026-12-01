package com.yunshu.zhixue.modules.question.dto;

/**
 * 阶段题目计数行（MyBatis 结果映射用 POJO）。
 */
public class StageCountRow {

    private Long stageId;
    private long cnt;

    public Long getStageId() {
        return stageId;
    }

    public void setStageId(Long stageId) {
        this.stageId = stageId;
    }

    public long getCnt() {
        return cnt;
    }

    public void setCnt(long cnt) {
        this.cnt = cnt;
    }
}
