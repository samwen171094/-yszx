package com.yunshu.zhixue.modules.study.service;

import com.yunshu.zhixue.modules.study.dto.PracticeQuestionStats;

/**
 * 刷题只读统计门面：跨模块取数只经本接口返回 DTO，不暴露 Mapper/实体（02 §3.2 依赖规则）。
 */
public interface PracticeStatsService {

    /** 题目答题次数/正确次数（A-Q03 详情答题统计）。 */
    PracticeQuestionStats questionStats(long questionId);
}
