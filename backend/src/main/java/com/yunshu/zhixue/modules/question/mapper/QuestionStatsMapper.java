package com.yunshu.zhixue.modules.question.mapper;

import com.yunshu.zhixue.modules.question.dto.StageCountRow;
import com.yunshu.zhixue.modules.question.dto.SubjectCountRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Collection;
import java.util.List;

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

    /** 已上架题目按阶段批量计数（P-B02 questionCount），GROUP BY 避免 N+1。 */
    @Select("""
            <script>
            SELECT stage_id AS stageId, COUNT(*) AS cnt
            FROM question
            WHERE delete_flag = 0
              AND status = 1
              AND stage_id IN
              <foreach collection="stageIds" item="id" open="(" separator="," close=")">#{id}</foreach>
            GROUP BY stage_id
            </script>
            """)
    List<StageCountRow> countOnShelfGroupByStage(@Param("stageIds") Collection<Long> stageIds);

    /** 题目按学科分布（A-D03，JOIN stage 归属学科）。 */
    @Select("""
            SELECT s.subject_id AS subjectId, COUNT(*) AS cnt
            FROM question q
            JOIN stage s ON s.id = q.stage_id AND s.delete_flag = 0
            WHERE q.delete_flag = 0
            GROUP BY s.subject_id
            """)
    List<SubjectCountRow> countGroupBySubject();
}
