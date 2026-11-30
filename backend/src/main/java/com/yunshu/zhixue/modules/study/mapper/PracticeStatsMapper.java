package com.yunshu.zhixue.modules.study.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * practice_record 只读统计（study 模块自有表）。供题库详情答题统计经 PracticeStatsService 消费。
 */
@Mapper
public interface PracticeStatsMapper {

    @Select("SELECT COUNT(*) FROM practice_record WHERE question_id = #{questionId}")
    long countByQuestion(@Param("questionId") long questionId);

    @Select("SELECT COALESCE(SUM(is_correct), 0) FROM practice_record WHERE question_id = #{questionId}")
    long countCorrectByQuestion(@Param("questionId") long questionId);
}
