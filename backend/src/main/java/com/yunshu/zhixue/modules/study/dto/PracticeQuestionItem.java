package com.yunshu.zhixue.modules.study.dto;

import java.util.List;

/**
 * 练习题卡（P-P01，不含答案与解析）。
 */
public record PracticeQuestionItem(
        Long id,
        Integer type,
        Integer difficulty,
        String content,
        List<PracticeOptionItem> options
) {
}
