package com.yunshu.zhixue.modules.system.dto;

/**
 * 用户增长按日聚合行（A-D02，MyBatis 结果映射用 POJO）。
 */
public class StudentGrowthRow {

    private String day;
    private long cnt;

    public String getDay() {
        return day;
    }

    public void setDay(String day) {
        this.day = day;
    }

    public long getCnt() {
        return cnt;
    }

    public void setCnt(long cnt) {
        this.cnt = cnt;
    }
}
