package com.yunshu.zhixue.modules.question.dto;

/** 题库导入确认结果（A-Q13）：不产出导入结果报告，只返回入库题数。 */
public record QuestionImportConfirmResponse(int totalCount) {
}
