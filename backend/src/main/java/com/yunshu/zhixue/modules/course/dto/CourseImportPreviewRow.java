package com.yunshu.zhixue.modules.course.dto;

import java.util.List;

public record CourseImportPreviewRow(
        int row,
        String name,
        String status,
        String reason,
        Integer durationMinutes,
        List<String> subjectNames,
        String bvid,
        Integer source
) {
}
