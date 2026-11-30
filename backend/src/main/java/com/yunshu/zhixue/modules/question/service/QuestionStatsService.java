package com.yunshu.zhixue.modules.question.service;

public interface QuestionStatsService {

    long countAll();

    long countByStage(long stageId);

    long countBySubject(long subjectId);
}
