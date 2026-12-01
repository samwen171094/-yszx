package com.yunshu.zhixue.modules.subject.dto;

/**
 * 阶段浏览项（P-B02，questionCount 为已上架题目数）。
 */
public record StageBrowseItem(Long id, String name, long questionCount, Integer sortOrder) {
}
