package com.yunshu.zhixue.modules.course.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 课程库只读统计：供学科管理卡片与删除校验使用。
 */
@Mapper
public interface CourseStatsMapper {

    @Select("""
            SELECT COUNT(DISTINCT c.id)
            FROM course c
            WHERE c.delete_flag = 0
              AND (
                c.subject_id = #{subjectId}
                OR EXISTS (
                    SELECT 1 FROM course_subject cs
                    WHERE cs.course_id = c.id
                      AND cs.subject_id = #{subjectId}
                      AND cs.delete_flag = 0
                )
              )
            """)
    long countBySubject(@Param("subjectId") long subjectId);
}
