package com.yunshu.zhixue.modules.course.dto;

import java.util.List;

public record CourseItem(
        Long id,
        String name,
        String coverUrl,
        Integer durationMinutes,
        Integer source,
        String link,
        String bvid,
        Long subjectId,
        Integer sortOrder,
        List<Long> subjectIds,
        List<String> subjectNames
) {
}
