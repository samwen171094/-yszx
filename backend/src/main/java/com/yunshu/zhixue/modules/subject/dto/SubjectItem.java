package com.yunshu.zhixue.modules.subject.dto;

import java.util.List;

public record SubjectItem(
        Long id,
        String name,
        String icon,
        String description,
        String themeColor,
        Integer sortOrder,
        long courseCount,
        long routeCount,
        long questionCount,
        List<StageItem> stages
) {
}
