package com.yunshu.zhixue.modules.question.dto;

import java.util.List;

/**
 * 题库统计卡 7（A-Q01）：总数/已上架/待审核/单选/多选/判断/简答 + 按学科分组的阶段字典。
 */
public record QuestionStatsResponse(
        long total,
        long onShelfCount,
        long pendingCount,
        long singleChoiceCount,
        long multipleChoiceCount,
        long judgeCount,
        long shortAnswerCount,
        List<StageDictGroup> stages
) {
}
