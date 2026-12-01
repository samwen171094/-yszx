package com.yunshu.zhixue.modules.student.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yunshu.zhixue.modules.student.entity.Student;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface StudentMapper extends BaseMapper<Student> {

    /** 用户增长按上海日界聚合（A-D02）。 */
    @org.apache.ibatis.annotations.Select("""
            SELECT DATE(DATE_ADD(created_at, INTERVAL 8 HOUR)) AS day, COUNT(*) AS cnt
            FROM student
            WHERE delete_flag = 0 AND created_at >= #{since}
            GROUP BY day ORDER BY day
            """)
    java.util.List<com.yunshu.zhixue.modules.system.dto.StudentGrowthRow> growthByDay(
            @org.apache.ibatis.annotations.Param("since") java.time.LocalDateTime since);
}
