package com.yunshu.zhixue.modules.study.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * wrong_question 只读统计（study 模块自有表）。供个人中心错题计数经
 * {@code WrongQuestionReadService} 消费。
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
}
