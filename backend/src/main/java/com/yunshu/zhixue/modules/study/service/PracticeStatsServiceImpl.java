package com.yunshu.zhixue.modules.study.service;

import com.yunshu.zhixue.modules.study.dto.PracticeQuestionStats;
import com.yunshu.zhixue.modules.study.dto.QuestionPracticeRow;
import com.yunshu.zhixue.modules.study.dto.StudentPracticeStats;
import com.yunshu.zhixue.modules.study.mapper.PracticeStatsMapper;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;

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

    @Override
    public List<StudentPracticeStats> statsByStudents(Collection<Long> studentIds) {
        if (studentIds == null || studentIds.isEmpty()) {
            return List.of();
        }
        return practiceStatsMapper.statsByStudents(studentIds);
    }

    @Override
    public List<QuestionPracticeRow> statsByQuestions(Collection<Long> questionIds) {
        if (questionIds == null || questionIds.isEmpty()) {
            return List.of();
        }
        return practiceStatsMapper.statsByQuestions(questionIds);
    }
}
