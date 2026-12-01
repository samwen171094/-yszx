package com.yunshu.zhixue.modules.study.mapper;

import com.yunshu.zhixue.modules.study.dto.QuestionPracticeRow;
import com.yunshu.zhixue.modules.study.dto.StudentPracticeStats;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Collection;
import java.util.List;

/**
 * practice_record 只读统计（study 模块自有表）。供题库详情答题统计与学员管理学习统计
 * 经 PracticeStatsService 消费。
 */
@Mapper
public interface PracticeStatsMapper {

    @Select("SELECT COUNT(*) FROM practice_record WHERE question_id = #{questionId}")
    long countByQuestion(@Param("questionId") long questionId);

    @Select("SELECT COALESCE(SUM(is_correct), 0) FROM practice_record WHERE question_id = #{questionId}")
    long countCorrectByQuestion(@Param("questionId") long questionId);

    /** 学员批量聚合（A-U01 注 2）：GROUP BY student_id 避免 N+1；学习天数按上海日界去重。 */
    @Select("""
            <script>
            SELECT student_id AS studentId,
                   COUNT(DISTINCT DATE(DATE_ADD(practiced_at, INTERVAL 8 HOUR))) AS studyDays,
                   COUNT(*) AS practiceCount,
                   COALESCE(SUM(is_correct), 0) AS correctCount
            FROM practice_record
            WHERE delete_flag = 0
              AND student_id IN
              <foreach collection="studentIds" item="id" open="(" separator="," close=")">#{id}</foreach>
            GROUP BY student_id
            </script>
            """)
    List<StudentPracticeStats> statsByStudents(@Param("studentIds") Collection<Long> studentIds);

    /** 题目批量聚合（P-B03 doneCount/正确率）：GROUP BY question_id 避免 N+1。 */
    @Select("""
            <script>
            SELECT question_id AS questionId,
                   COUNT(*) AS doneCount,
                   COALESCE(SUM(is_correct), 0) AS correctCount
            FROM practice_record
            WHERE delete_flag = 0
              AND question_id IN
              <foreach collection="questionIds" item="id" open="(" separator="," close=")">#{id}</foreach>
            GROUP BY question_id
            </script>
            """)
    List<QuestionPracticeRow> statsByQuestions(@Param("questionIds") Collection<Long> questionIds);
}
