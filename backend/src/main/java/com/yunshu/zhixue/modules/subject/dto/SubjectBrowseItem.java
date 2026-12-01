package com.yunshu.zhixue.modules.subject.dto;

/**
 * 学科浏览项（P-B01）。
 */
public record SubjectBrowseItem(Long id, String name, String description, long stageCount, Integer sortOrder) {
}
