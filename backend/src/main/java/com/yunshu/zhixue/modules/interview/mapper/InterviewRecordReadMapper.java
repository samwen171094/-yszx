package com.yunshu.zhixue.modules.interview.mapper;

import com.yunshu.zhixue.modules.interview.dto.StudentInterviewCount;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * interview_record 只读查询（interview 模块自有表）。供学员管理经 InterviewRecordReadService 消费。
 */
@Mapper
public interface InterviewRecordReadMapper {

    @Select("""
            <script>
            SELECT student_id AS studentId, COUNT(*) AS count
            FROM interview_record
            WHERE delete_flag = 0
              AND student_id IN
              <foreach collection="studentIds" item="id" open="(" separator="," close=")">#{id}</foreach>
            GROUP BY student_id
            </script>
            """)
    List<StudentInterviewCount> countByStudents(@Param("studentIds") Collection<Long> studentIds);

    @Select("""
            SELECT COUNT(*)
            FROM interview_record
            WHERE student_id = #{studentId} AND delete_flag = 0
            """)
    long countByStudent(@Param("studentId") long studentId);

    /** 面试记录分页（A-U07）：completed_at DESC, id DESC。 */
    @Select("""
            SELECT id, completed_at AS completedAt, subject_id AS subjectId,
                   difficulty, question_count AS questionCount, overall_score AS overallScore
            FROM interview_record
            WHERE student_id = #{studentId} AND delete_flag = 0
            ORDER BY completed_at DESC, id DESC
            LIMIT #{offset}, #{size}
            """)
    List<InterviewRecordRow> pageByStudent(@Param("studentId") long studentId,
                                           @Param("offset") int offset,
                                           @Param("size") int size);

    /** 分页行中间结构（含 subjectId 供名称解析）。 */
    class InterviewRecordRow {
        private Long id;
        private LocalDateTime completedAt;
        private Long subjectId;
        private Integer difficulty;
        private Integer questionCount;
        private BigDecimal overallScore;

        public Long getId() {
            return id;
        }

        public void setId(Long id) {
            this.id = id;
        }

        public LocalDateTime getCompletedAt() {
            return completedAt;
        }

        public void setCompletedAt(LocalDateTime completedAt) {
            this.completedAt = completedAt;
        }

        public Long getSubjectId() {
            return subjectId;
        }

        public void setSubjectId(Long subjectId) {
            this.subjectId = subjectId;
        }

        public Integer getDifficulty() {
            return difficulty;
        }

        public void setDifficulty(Integer difficulty) {
            this.difficulty = difficulty;
        }

        public Integer getQuestionCount() {
            return questionCount;
        }

        public void setQuestionCount(Integer questionCount) {
            this.questionCount = questionCount;
        }

        public BigDecimal getOverallScore() {
            return overallScore;
        }

        public void setOverallScore(BigDecimal overallScore) {
            this.overallScore = overallScore;
        }
    }
}
