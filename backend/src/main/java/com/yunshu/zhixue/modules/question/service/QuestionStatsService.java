package com.yunshu.zhixue.modules.question.service;

public interface QuestionStatsService {

    long countAll();

    long countByStage(long stageId);

    long countBySubject(long subjectId);

    /** 已上架题目按阶段批量计数（P-B02 questionCount）。 */
    java.util.Map<Long, Long> countOnShelfByStages(java.util.Collection<Long> stageIds);
}
