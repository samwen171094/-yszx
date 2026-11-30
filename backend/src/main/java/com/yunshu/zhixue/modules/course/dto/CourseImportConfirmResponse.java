package com.yunshu.zhixue.modules.course.dto;

public record CourseImportConfirmResponse(
        int createCount,
        int updateCount,
        int totalCount
) {
}
