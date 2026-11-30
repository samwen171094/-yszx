package com.yunshu.zhixue.modules.interviewbank.dto;

import java.util.List;

/**
 * 导入预览 Redis 暂存体（键含管理员 id，TTL 30min，同 A-C06/A-Q12）。
 * 行数据已解析定位到 subjectId；sourceSeq 为数据行序号（从 1 开始）。
 */
public record InterviewImportPayload(String fileName, List<InterviewImportDraft> rows) {

    /**
     * @param referenceAnswer 参考答案原文（保留换行，可空）
     * @param topic           主题原文（可空=未分类）
     * @param tags            已按标签口径归一化（半角逗号分隔）或 null
     */
    public record InterviewImportDraft(
            int sourceSeq,
            Long subjectId,
            String content,
            String referenceAnswer,
            String topic,
            Integer difficulty,
            String tags
    ) {
    }
}
