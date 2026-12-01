package com.yunshu.zhixue.modules.study.service;

import com.yunshu.zhixue.modules.study.mapper.WrongQuestionReadMapper;
import org.springframework.stereotype.Service;

@Service
public class WrongQuestionReadServiceImpl implements WrongQuestionReadService {

    private final WrongQuestionReadMapper wrongQuestionReadMapper;

    public WrongQuestionReadServiceImpl(WrongQuestionReadMapper wrongQuestionReadMapper) {
        this.wrongQuestionReadMapper = wrongQuestionReadMapper;
    }

    @Override
    public long countByStudent(long studentId) {
        return wrongQuestionReadMapper.countByStudent(studentId);
    }

    @Override
    public boolean existsByStudentAndQuestion(long studentId, long questionId) {
        return wrongQuestionReadMapper.countByStudentAndQuestion(studentId, questionId) > 0;
    }
}
