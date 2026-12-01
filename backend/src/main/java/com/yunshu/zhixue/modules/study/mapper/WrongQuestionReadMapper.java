package com.yunshu.zhixue.modules.study.mapper;

import com.yunshu.zhixue.modules.study.dto.WrongQuestionRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * wrong_question 只读统计（study 模块自有表）。供个人中心错题计数经
 * {@code WrongQuestionReadService} 消费；P-W01/P-W02 联查 question 表。
 */
@Mapper
public interface WrongQuestionReadMapper {

    @Select("SELECT COUNT(*) FROM wrong_question WHERE student_id = #{studentId} AND delete_flag = 0")
    long countByStudent(@Param("studentId") long studentId);

    /** 学员全部错题对应的题目 ID（错题重做组卷用）。 */
    @Select("SELECT question_id FROM wrong_question WHERE student_id = #{studentId} AND delete_flag = 0")
    List<Long> listQuestionIdsByStudent(@Param("studentId") long studentId);

    /** 题目是否已进入该学员错题本（P-B04 inWrongBook）。 */
    @Select("SELECT COUNT(*) FROM wrong_question WHERE student_id = #{studentId} AND question_id = #{questionId} AND delete_flag = 0")
    long countByStudentAndQuestion(@Param("studentId") long studentId, @Param("questionId") long questionId);

    @Select("SELECT COUNT(*) FROM wrong_question WHERE student_id = #{studentId} AND status = #{status} AND delete_flag = 0")
    long countByStudentAndStatus(@Param("studentId") long studentId, @Param("status") int status);

    /** P-W01 top3：待复习中错误次数降序。 */
    @Select("""
            SELECT w.question_id AS questionId, q.content, w.error_count AS errorCount
            FROM wrong_question w
            JOIN question q ON q.id = w.question_id AND q.delete_flag = 0
            WHERE w.student_id = #{studentId} AND w.status = 1 AND w.delete_flag = 0
            ORDER BY w.error_count DESC, w.id ASC
            LIMIT 3
            """)
    List<com.yunshu.zhixue.modules.study.dto.WrongQuestionStatsResponse.Top3Item> top3Pending(
            @Param("studentId") long studentId);

    /** P-W02 列表联查（状态/题型/时间筛选 + 排序），分页由调用方 LIMIT 控制。 */
    @Select("""
            <script>
            SELECT w.id, w.question_id AS questionId, q.type, q.content, q.analysis,
                   w.last_answer AS userAnswer, w.error_count AS errorCount,
                   w.corrected_count AS correctedCount, w.status, w.last_wrong_at AS lastWrongAt
            FROM wrong_question w
            JOIN question q ON q.id = w.question_id AND q.delete_flag = 0
            WHERE w.student_id = #{studentId} AND w.delete_flag = 0
            <if test="status != null"> AND w.status = #{status}</if>
            <if test="type != null"> AND q.type = #{type}</if>
            <if test="since != null"> AND w.last_wrong_at &gt;= #{since}</if>
            ORDER BY
              <choose>
                <when test='sort == "count"'>w.error_count DESC, w.id DESC</when>
                <otherwise>w.last_wrong_at DESC, w.id DESC</otherwise>
              </choose>
            LIMIT #{offset}, #{limit}
            </script>
            """)
    List<WrongQuestionRow> pageJoinQuestions(@Param("studentId") long studentId,
                                             @Param("status") Integer status,
                                             @Param("type") Integer type,
                                             @Param("since") LocalDateTime since,
                                             @Param("sort") String sort,
                                             @Param("offset") long offset,
                                             @Param("limit") long limit);

    /** P-W02 计数（筛选条件同 pageJoinQuestions）。 */
    @Select("""
            <script>
            SELECT COUNT(*)
            FROM wrong_question w
            JOIN question q ON q.id = w.question_id AND q.delete_flag = 0
            WHERE w.student_id = #{studentId} AND w.delete_flag = 0
            <if test="status != null"> AND w.status = #{status}</if>
            <if test="type != null"> AND q.type = #{type}</if>
            <if test="since != null"> AND w.last_wrong_at &gt;= #{since}</if>
            </script>
            """)
    long countJoinQuestions(@Param("studentId") long studentId,
                            @Param("status") Integer status,
                            @Param("type") Integer type,
                            @Param("since") LocalDateTime since);

    /** 重做模式：全部待复习错题按最近答错倒序返回题目 ID。 */
    @Select("""
            SELECT w.question_id
            FROM wrong_question w
            JOIN question q ON q.id = w.question_id AND q.delete_flag = 0
            WHERE w.student_id = #{studentId} AND w.status = 1 AND w.delete_flag = 0
            ORDER BY w.last_wrong_at DESC, w.id DESC
            """)
    List<Long> listPendingQuestionIds(@Param("studentId") long studentId);
}
