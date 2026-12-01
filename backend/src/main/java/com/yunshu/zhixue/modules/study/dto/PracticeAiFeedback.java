package com.yunshu.zhixue.modules.study.dto;

import java.util.List;

/**
 * 简答 AI 批改结果（P-P02 aiFeedback）。
 *
 * @param score     0~10 分
 * @param feedback  评语
 * @param keyPoints 关键要点（降级判分时以 ✓/✗ 前缀标记命中与否）
 * @param reference 参考答案原文
 */
public record PracticeAiFeedback(int score, String feedback, List<String> keyPoints, String reference) {
}
