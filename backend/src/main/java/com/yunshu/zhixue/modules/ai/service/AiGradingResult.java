package com.yunshu.zhixue.modules.ai.service;

import java.util.List;

/**
 * 简答 AI 批改结果（P-P02 aiFeedback 口径）。
 *
 * @param score     0~10 分
 * @param feedback  评语
 * @param keyPoints 关键要点（含 ✓/✗ 命中标记）
 */
public record AiGradingResult(int score, String feedback, List<String> keyPoints) {
}
