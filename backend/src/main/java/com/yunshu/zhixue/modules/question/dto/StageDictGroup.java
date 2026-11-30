package com.yunshu.zhixue.modules.question.dto;

import java.util.List;

/** 按学科分组的阶段字典（仅含未删除且有阶段的学科）。 */
public record StageDictGroup(Long subjectId, String subjectName, List<StageDictItem> stages) {
}
