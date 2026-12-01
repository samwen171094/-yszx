package com.yunshu.zhixue.modules.study.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 错题列表项（P-W02）。
 *
 * @param id            错题记录 ID（P-W04 / P-W05 用）
 * @param questionId    题目 ID
 * @param options       选项（键值对；判断/简答为空）
 * @param correctAnswer 组装字段：单选=正确项标识 / 多选=标识集合 / 判断=正确·错误 / 简答=参考答案
 * @param userAnswer    最近一次错误作答快照（last_answer 原样，D4-8）
 * @param subjectName   所属学科（展示字段，P-W02 口径补充）
 * @param stageName     所属分类·阶段（展示字段，P-W02 口径补充）
 */
public record WrongQuestionListItem(
        Long id,
        Long questionId,
        Integer type,
        String content,
        List<QuestionOptionPair> options,
        String correctAnswer,
        String userAnswer,
        String analysis,
        long errorCount,
        long correctedCount,
        Integer status,
        LocalDateTime lastWrongAt,
        String subjectName,
        String stageName
) {

    /** 选项键值对。 */
    public record QuestionOptionPair(String key, String text) {
    }
}
