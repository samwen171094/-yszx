package com.yunshu.zhixue.modules.course.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yunshu.zhixue.modules.course.entity.Course;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface CourseMapper extends BaseMapper<Course> {

    @Select("SELECT COALESCE(SUM(duration_minutes), 0) FROM course WHERE delete_flag = 0")
    long sumDurationMinutes();

    @Select("""
            SELECT COUNT(DISTINCT sid)
            FROM (
                SELECT subject_id AS sid
                FROM course
                WHERE subject_id IS NOT NULL AND delete_flag = 0
                UNION
                SELECT cs.subject_id AS sid
                FROM course_subject cs
                JOIN course c ON c.id = cs.course_id AND c.delete_flag = 0
                WHERE cs.delete_flag = 0
            ) t
            """)
    long countRelatedSubjects();

    @Select("SELECT COALESCE(MAX(sort_order), 0) FROM course WHERE delete_flag = 0")
    int maxSortOrder();
}
