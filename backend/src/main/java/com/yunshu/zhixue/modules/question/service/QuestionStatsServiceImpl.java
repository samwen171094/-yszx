package com.yunshu.zhixue.modules.question.service;

import com.yunshu.zhixue.modules.question.mapper.QuestionStatsMapper;
import org.springframework.stereotype.Service;

@Service
public class QuestionStatsServiceImpl implements QuestionStatsService {

    private final QuestionStatsMapper questionStatsMapper;

    public QuestionStatsServiceImpl(QuestionStatsMapper questionStatsMapper) {
        this.questionStatsMapper = questionStatsMapper;
    }

    @Override
    public long countAll() {
        return questionStatsMapper.countAll();
    }

    @Override
    public long countByStage(long stageId) {
        return questionStatsMapper.countByStage(stageId);
    }

    @Override
    public long countBySubject(long subjectId) {
        return questionStatsMapper.countBySubject(subjectId);
    }

    @Override
    public java.util.Map<Long, Long> countOnShelfByStages(java.util.Collection<Long> stageIds) {
        if (stageIds == null || stageIds.isEmpty()) {
            return java.util.Map.of();
        }
        java.util.Map<Long, Long> counts = new java.util.HashMap<>();
        questionStatsMapper.countOnShelfGroupByStage(stageIds)
                .forEach(row -> counts.put(row.getStageId(), row.getCnt()));
        return counts;
    }

    @Override
    public java.util.Map<Long, Long> countGroupBySubject() {
        java.util.Map<Long, Long> counts = new java.util.HashMap<>();
        questionStatsMapper.countGroupBySubject()
                .forEach(row -> counts.put(row.getSubjectId(), row.getCnt()));
        return counts;
    }
}
