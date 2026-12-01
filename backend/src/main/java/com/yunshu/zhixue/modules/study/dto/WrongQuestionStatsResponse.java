package com.yunshu.zhixue.modules.study.dto;

import java.util.List;

/**
 * 错题统计（P-W01）。
 *
 * @param total          错题总数
 * @param toReviewCount  待复习数
 * @param masteredCount  已掌握数
 * @param masteryRate    掌握率（0~100 整数百分比，total=0 时为 0）
 * @param top3           高频错题 Top3（待复习中错误次数降序）
 */
public record WrongQuestionStatsResponse(
        long total,
        long toReviewCount,
        long masteredCount,
        int masteryRate,
        List<Top3Item> top3
) {

    /** 高频错题 Top3 项。 */
    public record Top3Item(Long questionId, String content, long errorCount) {
    }
}
