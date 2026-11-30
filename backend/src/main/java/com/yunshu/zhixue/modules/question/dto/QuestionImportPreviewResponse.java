package com.yunshu.zhixue.modules.question.dto;

import java.util.List;

/**
 * 题库导入预览（A-Q12）：全部行有效才返回；行分「有效/警告」两类，警告行照常入库。
 * warnings 最多 200 行，超出置 truncated。
 */
public record QuestionImportPreviewResponse(
        String token,
        String fileName,
        int totalRows,
        int validCount,
        int warningCount,
        List<QuestionImportWarning> warnings,
        boolean truncated
) {
}
