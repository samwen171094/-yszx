package com.yunshu.zhixue.modules.student.dto;

import java.time.LocalDateTime;

/**
 * 学员详情 + 学习统计（A-U06）：courseCount = route_course_completion 计数；
 * accuracyRate 为整数百分比（无作答记 0，注 2）。
 */
public record StudentDetailResponse(
        Long id,
        String nickname,
        String avatar,
        String mobile,
        String email,
        Integer gender,
        LocalDateTime createdAt,
        LocalDateTime lastLoginAt,
        Integer status,
        long studyDays,
        long courseCount,
        long practiceCount,
        int accuracyRate,
        long interviewCount
) {
}
