package com.yunshu.zhixue.modules.route.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yunshu.zhixue.modules.route.dto.RouteCompletionRow;
import com.yunshu.zhixue.modules.route.entity.RouteCourseCompletion;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 学员课程完成记录。P-R01/P-R02 均按「单查询取全量完成记录、服务层内存关联」取数，
 * 避免逐路线/逐课程的 N+1（D4-24 R7）。
 */
@Mapper
public interface RouteCourseCompletionMapper extends BaseMapper<RouteCourseCompletion> {

    /** 学员全部完成记录（含完成时间，供 lastCompletedAt 与进度统计）。 */
    @Select("""
            SELECT route_course_id AS routeCourseId, completed_at AS completedAt
            FROM route_course_completion
            WHERE student_id = #{studentId}
              AND delete_flag = 0
            """)
    List<RouteCompletionRow> listByStudent(@Param("studentId") long studentId);
}
