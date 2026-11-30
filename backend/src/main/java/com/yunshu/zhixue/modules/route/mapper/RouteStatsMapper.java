package com.yunshu.zhixue.modules.route.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Collection;

@Mapper
public interface RouteStatsMapper {

    @Select("""
            SELECT COUNT(*)
            FROM learning_route
            WHERE subject_id = #{subjectId}
              AND delete_flag = 0
            """)
    long countBySubject(@Param("subjectId") long subjectId);

    @Select("""
            <script>
            SELECT COUNT(DISTINCT rc.course_id)
            FROM route_course rc
            JOIN learning_route r ON r.id = rc.route_id AND r.delete_flag = 0
            WHERE rc.delete_flag = 0
              AND rc.course_id IN
              <foreach collection="courseIds" item="courseId" open="(" separator="," close=")">
                #{courseId}
              </foreach>
            </script>
            """)
    long countReferencedCourses(@Param("courseIds") Collection<Long> courseIds);

    @Select("""
            <script>
            SELECT COUNT(DISTINCT rc.route_id)
            FROM route_course rc
            JOIN learning_route r ON r.id = rc.route_id AND r.delete_flag = 0
            WHERE rc.delete_flag = 0
              AND rc.course_id IN
              <foreach collection="courseIds" item="courseId" open="(" separator="," close=")">
                #{courseId}
              </foreach>
            </script>
            """)
    long countReferencingRoutes(@Param("courseIds") Collection<Long> courseIds);

    /** 学员已学课程数（A-U06 courseCount）：route_course_completion 计数。 */
    @Select("""
            SELECT COUNT(*)
            FROM route_course_completion
            WHERE student_id = #{studentId}
              AND delete_flag = 0
            """)
    long countCompletedCourses(@Param("studentId") long studentId);
}
