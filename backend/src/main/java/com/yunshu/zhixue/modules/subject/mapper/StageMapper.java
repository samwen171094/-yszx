package com.yunshu.zhixue.modules.subject.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yunshu.zhixue.modules.subject.entity.Stage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface StageMapper extends BaseMapper<Stage> {

    @Select("SELECT COUNT(DISTINCT subject_id) FROM stage WHERE delete_flag = 0")
    long countSubjectsWithStages();
}
