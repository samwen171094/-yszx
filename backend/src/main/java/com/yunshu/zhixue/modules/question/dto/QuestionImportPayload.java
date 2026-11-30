package com.yunshu.zhixue.modules.question.dto;

import java.util.List;

/**
 * 导入预览 Redis 暂存体（键含管理员 id，TTL 30min，同 A-C06）。行数据已解析定位到 stageId。
 */
public record QuestionImportPayload(String fileName, List<QuestionImportRow> rows) {

    /**
     * @param optionTexts    单选/多选压缩后的选项文本（判断/简答为空列表）
     * @param correctIndexes 压缩后选项中正确项下标（判断/简答为空列表）
     * @param answer         判断=「正确/错误」文本、简答=参考答案原文（可空）、单选/多选=null
     * @param tags           已按标签口径归一化（半角逗号分隔）或 null
     */
    public record QuestionImportRow(
            int row,
            Long stageId,
            Integer type,
            Integer difficulty,
            String content,
            List<String> optionTexts,
            List<Integer> correctIndexes,
            String answer,
            String analysis,
            String tags
    ) {
    }
}
