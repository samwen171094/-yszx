package com.yunshu.zhixue.modules.student.dto;

import java.time.LocalDateTime;

/**
 * 学员列表行（A-U01）：mobile 为完整 11 位手机号（注 1，管理端不脱敏）；
 * studyDays/practiceCount/interviewCount 按当前页批量聚合（注 2，避免 N+1）。
 */
public record StudentListItem(
        Long id,
        String nickname,
        String avatar,
        String mobile,
        LocalDateTime createdAt,
        LocalDateTime lastLoginAt,
        Integer status,
        long studyDays,
        long practiceCount,
        long interviewCount
) {
}
