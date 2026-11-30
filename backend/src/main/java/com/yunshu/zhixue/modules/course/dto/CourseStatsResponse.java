package com.yunshu.zhixue.modules.course.dto;

import com.yunshu.zhixue.modules.subject.dto.SubjectOption;

import java.math.BigDecimal;
import java.util.List;

public record CourseStatsResponse(
        long totalCourses,
        BigDecimal totalHours,
        long relatedSubjectCount,
        List<SubjectOption> subjects
) {
}
