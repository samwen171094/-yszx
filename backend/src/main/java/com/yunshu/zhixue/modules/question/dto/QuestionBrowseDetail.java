package com.yunshu.zhixue.modules.question.dto;

import java.util.List;

/**
 * 题目详情（P-B04）：未登录仅题干 + 选项；登录后追加 answer / analysis / inWrongBook。
 */
public record QuestionBrowseDetail(
        Long id,
        Integer type,
        Integer difficulty,
        String content,
        List<QuestionBrowseOption> options,
        String tags,
        String subjectName,
        String stageName,
        String answer,
        String analysis,
        Boolean inWrongBook
) {

    /** 选项（仅键与文本，不含正确性）。 */
    public record QuestionBrowseOption(String key, String text) {
    }
}
