package com.yunshu.zhixue.modules.route.dto;

import java.util.List;

/**
 * 候选课程分组（A-R11）：mainSubject=true 为「本学科课程」（宽口径），其余为「其他学科课程」按主学科归组。
 */
public record RouteCourseCandidateGroup(
        Long subjectId,
        String subjectName,
        Boolean mainSubject,
        List<RouteCourseCandidateItem> courses
) {
}
