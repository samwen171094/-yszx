package com.yunshu.zhixue.modules.subject.dto;

public record SubjectStatsResponse(
        long totalSubjects,
        long subjectsWithStages,
        long totalStages,
        long totalQuestions
) {
}
