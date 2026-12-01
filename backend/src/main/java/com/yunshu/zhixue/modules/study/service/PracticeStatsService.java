package com.yunshu.zhixue.modules.study.service;

import com.yunshu.zhixue.modules.study.dto.PracticeQuestionStats;
import com.yunshu.zhixue.modules.study.dto.QuestionPracticeRow;
import com.yunshu.zhixue.modules.study.dto.StudentPracticeStats;

import java.util.Collection;
import java.util.List;

/**
 * 刷题只读统计门面：跨模块取数只经本接口返回 DTO，不暴露 Mapper/实体（02 §3.2 依赖规则）。
 */
public interface PracticeStatsService {

    /** 题目答题次数/正确次数（A-Q03 详情答题统计）。 */
    PracticeQuestionStats questionStats(long questionId);

    /** 学员批量刷题统计（A-U01/A-U06/A-U08 注 2）：学习天数/作答数/正确数，GROUP BY 聚合。 */
    List<StudentPracticeStats> statsByStudents(Collection<Long> studentIds);

    /** 题目批量答题统计（P-B03 doneCount/正确率），GROUP BY 聚合。 */
    List<QuestionPracticeRow> statsByQuestions(Collection<Long> questionIds);
}
