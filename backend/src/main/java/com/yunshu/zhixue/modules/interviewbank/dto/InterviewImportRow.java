package com.yunshu.zhixue.modules.interviewbank.dto;

/** 导入预览行明细（A-I07 rows，≤200 行；difficulty 为数值枚举，展示文案由前端映射）。 */
public record InterviewImportRow(
        int row,
        String subjectName,
        String content,
        String topic,
        Integer difficulty,
        String tags
) {
}
