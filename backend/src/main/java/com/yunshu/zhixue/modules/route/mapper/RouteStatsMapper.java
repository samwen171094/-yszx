package com.yunshu.zhixue.modules.route.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface RouteStatsMapper {

    @Select("""
            SELECT COUNT(*)
            FROM learning_route
            WHERE subject_id = #{subjectId}
              AND delete_flag = 0
            """)
    long countBySubject(@Param("subjectId") long subjectId);
}
