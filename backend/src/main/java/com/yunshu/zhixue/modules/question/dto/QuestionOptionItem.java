package com.yunshu.zhixue.modules.question.dto;

/** 题目选项展示项（详情用，按学习顺序 A~F）。 */
public record QuestionOptionItem(String optionKey, String optionText, Boolean isCorrect) {
}
