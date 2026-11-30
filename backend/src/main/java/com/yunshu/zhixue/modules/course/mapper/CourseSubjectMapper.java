package com.yunshu.zhixue.modules.course.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yunshu.zhixue.modules.course.entity.CourseSubject;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface CourseSubjectMapper extends BaseMapper<CourseSubject> {

    /** 包含逻辑删除行：用于按 delete_flag 翻转，避免撞 uk_course_subject。 */
    @Select("""
            SELECT id, course_id, subject_id, created_at, updated_at, delete_flag
            FROM course_subject
            WHERE course_id = #{courseId}
            """)
    List<CourseSubject> selectAllIncludingDeleted(@Param("courseId") long courseId);

    @Update("""
            UPDATE course_subject
            SET delete_flag = #{deleteFlag}, updated_at = #{updatedAt}
            WHERE id = #{id}
            """)
    int updateDeleteFlag(@Param("id") long id,
                         @Param("deleteFlag") int deleteFlag,
                         @Param("updatedAt") LocalDateTime updatedAt);
}
