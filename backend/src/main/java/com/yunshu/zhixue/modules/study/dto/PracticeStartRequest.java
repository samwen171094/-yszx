package com.yunshu.zhixue.modules.study.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;

/**
 * 开始练习入参（P-P01）。
 *
 * @param source     出题来源：question 单题 / subject 学科阶段 / wrong_redo 错题重做
 * @param questionId source=question 时必填
 * @param subjectId  限定学科
 * @param stageId    限定阶段
 * @param type       题型筛选 1 单选 / 2 多选 / 3 判断 / 4 简答
 * @param difficulty 难度筛选 1 简单 / 2 中等 / 3 困难
 * @param count      题量上限（1~50，不传按 50）
 * @param mode       练习模式 1 顺序 / 2 随机（前端持有并决定题序，随 P-P02 回传）
 * @param practiceId 前端生成的会话标识（服务端原样回传，不存储）
 */
public record PracticeStartRequest(
        @jakarta.validation.constraints.NotBlank(message = "请选择练习来源")
        @Pattern(regexp = "^(question|subject|wrong_redo)$", message = "练习来源不合法")
        String source,

        Long questionId,
        Long subjectId,
        Long stageId,

        @Min(value = 1, message = "题型不合法")
        @Max(value = 4, message = "题型不合法")
        Integer type,

        @Min(value = 1, message = "难度不合法")
        @Max(value = 3, message = "难度不合法")
        Integer difficulty,

        @Min(value = 1, message = "题量不合法")
        @Max(value = 50, message = "题量上限为 50")
        Integer count,

        @Min(value = 1, message = "练习模式不合法")
        @Max(value = 2, message = "练习模式不合法")
        Integer mode,

        String practiceId
) {
}
