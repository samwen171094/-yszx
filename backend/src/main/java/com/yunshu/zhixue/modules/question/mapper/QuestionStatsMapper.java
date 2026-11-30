package com.yunshu.zhixue.modules.question.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface QuestionStatsMapper {

    @Select("SELECT COUNT(*) FROM question WHERE delete_flag = 0")
    long countAll();

    @Select("SELECT COUNT(*) FROM question WHERE stage_id = #{stageId} AND delete_flag = 0")
    long countByStage(@Param("stageId") long stageId);

    @Select("""
            SELECT COUNT(*)
            FROM question q
            JOIN stage s ON s.id = q.stage_id
            WHERE q.delete_flag = 0
              AND s.delete_flag = 0
              AND s.subject_id = #{subjectId}
            """)
    long countBySubject(@Param("subjectId") long subjectId);
}
