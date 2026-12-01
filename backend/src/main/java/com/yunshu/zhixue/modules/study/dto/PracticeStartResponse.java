package com.yunshu.zhixue.modules.study.dto;

import java.util.List;

/**
 * 开始练习响应（P-P01）。
 *
 * @param practiceId 前端会话标识原样回传
 * @param title      练习标题（阶段名 / 学科名 / 「综合练习」/「错题重做」）
 * @param questions  题卡列表（不含答案与解析）
 */
public record PracticeStartResponse(String practiceId, String title, List<PracticeQuestionItem> questions) {
}
