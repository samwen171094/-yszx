package com.yunshu.zhixue.modules.question.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yunshu.zhixue.modules.question.entity.QuestionOption;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface QuestionOptionMapper extends BaseMapper<QuestionOption> {

    /**
     * 含逻辑删除行：编辑按 option_key 差量对齐时用于复活（置 delete_flag=0），
     * 避免「先全删再全插」撞 uk_question_option（口径同 route_course/course_subject）。
     */
    @Select("""
            SELECT id, question_id, option_key, option_text, is_correct, sort_order,
                   created_at, updated_at, delete_flag
            FROM question_option
            WHERE question_id = #{questionId}
            ORDER BY sort_order ASC, id ASC
            """)
    List<QuestionOption> selectAllIncludingDeleted(@Param("questionId") long questionId);

    /** 差量对齐：命中 option_key 的行更新内容并复活（delete_flag=0）。 */
    @Update("""
            UPDATE question_option
            SET option_text = #{optionText}, is_correct = #{isCorrect}, sort_order = #{sortOrder},
                delete_flag = 0, updated_at = #{updatedAt}
            WHERE id = #{id}
            """)
    int updateAligned(@Param("id") long id,
                      @Param("optionText") String optionText,
                      @Param("isCorrect") int isCorrect,
                      @Param("sortOrder") int sortOrder,
                      @Param("updatedAt") LocalDateTime updatedAt);

    /** 差量对齐：库中多出的 key 逻辑删除。 */
    @Update("""
            UPDATE question_option
            SET delete_flag = 1, updated_at = #{updatedAt}
            WHERE id = #{id} AND delete_flag = 0
            """)
    int logicalDelete(@Param("id") long id, @Param("updatedAt") LocalDateTime updatedAt);
}
