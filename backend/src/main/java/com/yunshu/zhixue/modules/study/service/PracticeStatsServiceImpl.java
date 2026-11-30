package com.yunshu.zhixue.modules.study.service;

import com.yunshu.zhixue.modules.study.dto.PracticeQuestionStats;
import com.yunshu.zhixue.modules.study.mapper.PracticeStatsMapper;
import org.springframework.stereotype.Service;

@Service
public class PracticeStatsServiceImpl implements PracticeStatsService {

    private final PracticeStatsMapper practiceStatsMapper;

    public PracticeStatsServiceImpl(PracticeStatsMapper practiceStatsMapper) {
        this.practiceStatsMapper = practiceStatsMapper;
    }

    @Override
    public PracticeQuestionStats questionStats(long questionId) {
        return new PracticeQuestionStats(
                practiceStatsMapper.countByQuestion(questionId),
                practiceStatsMapper.countCorrectByQuestion(questionId));
    }
}
