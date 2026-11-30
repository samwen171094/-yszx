package com.yunshu.zhixue.modules.course.dto;

import java.util.List;

public record CourseImportPreviewResponse(
        String token,
        String fileName,
        int totalRows,
        int createCount,
        int updateCount,
        int warningCount,
        long referencedCourseCount,
        long referencedRouteCount,
        boolean truncated,
        List<CourseImportPreviewRow> rows
) {
}
