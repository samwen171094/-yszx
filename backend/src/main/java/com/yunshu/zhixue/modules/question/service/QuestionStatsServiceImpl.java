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
}
