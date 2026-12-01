package com.yunshu.zhixue.modules.study.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * wrong_question 只读统计（study 模块自有表）。供个人中心错题计数经
 * {@code WrongQuestionReadService} 消费。
 */
@Mapper
public interface WrongQuestionReadMapper {

    @Select("SELECT COUNT(*) FROM wrong_question WHERE student_id = #{studentId} AND delete_flag = 0")
    long countByStudent(@Param("studentId") long studentId);
}
