package com.yunshu.zhixue.modules.interviewbank.dto;

import java.util.List;

/**
 * 面试题导入预览（A-I07）：全部行有效才返回预览 token；rows 明细 ≤200 行（超出置 truncated），
 * warnings ≤200 行（超出由 warningCount 体现）。
 */
public record InterviewImportPreviewResponse(
        String fileName,
        long fileSize,
        int totalCount,
        List<InterviewImportSubjectSummary> subjectSummary,
        int warningCount,
        List<InterviewImportWarning> warnings,
        List<InterviewImportRow> rows,
        boolean truncated,
        String previewToken
) {
}
