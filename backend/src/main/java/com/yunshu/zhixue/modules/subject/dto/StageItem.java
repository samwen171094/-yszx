package com.yunshu.zhixue.modules.subject.dto;

public record StageItem(
        Long id,
        String name,
        String icon,
        Integer sortOrder,
        Integer status,
        long questionCount
) {
}
