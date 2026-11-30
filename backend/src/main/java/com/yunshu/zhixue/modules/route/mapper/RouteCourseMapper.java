package com.yunshu.zhixue.modules.route.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yunshu.zhixue.modules.route.entity.RouteCourse;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface RouteCourseMapper extends BaseMapper<RouteCourse> {

    /** 包含逻辑删除行：用于按 delete_flag 翻转，避免撞 uk_route_course。 */
    @Select("""
            SELECT id, route_id, course_id, sort_order, created_at, updated_at, delete_flag
            FROM route_course
            WHERE route_id = #{routeId}
            """)
    List<RouteCourse> selectAllIncludingDeleted(@Param("routeId") long routeId);

    @Update("""
            UPDATE route_course
            SET delete_flag = #{deleteFlag}, updated_at = #{updatedAt}
            WHERE id = #{id}
            """)
    int updateDeleteFlag(@Param("id") long id,
                         @Param("deleteFlag") int deleteFlag,
                         @Param("updatedAt") LocalDateTime updatedAt);

    /** 生效关联行的最大 sort_order（空路线返回 null）。 */
    @Select("""
            SELECT MAX(sort_order)
            FROM route_course
            WHERE route_id = #{routeId} AND delete_flag = 0
            """)
    Integer selectMaxSortOrder(@Param("routeId") long routeId);

    @Update("""
            UPDATE route_course
            SET sort_order = #{sortOrder}, updated_at = #{updatedAt}
            WHERE id = #{id}
            """)
    int updateSortOrder(@Param("id") long id,
                        @Param("sortOrder") int sortOrder,
                        @Param("updatedAt") LocalDateTime updatedAt);
}
