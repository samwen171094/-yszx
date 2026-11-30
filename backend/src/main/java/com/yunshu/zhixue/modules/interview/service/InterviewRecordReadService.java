package com.yunshu.zhixue.modules.interview.service;

import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.interview.dto.InterviewRecordItem;

import java.util.Collection;
import java.util.Map;

/**
 * 面试记录只读门面：跨模块取数只经本接口返回 DTO，不暴露 Mapper/实体（02 §3.2 依赖规则）。
 * 供学员管理（A-U01/A-U06/A-U07/A-U08）消费；interview 模块本轮仅落该门面，AI 面试业务后续在此扩展。
 */
public interface InterviewRecordReadService {

    /** 学员批量面试次数（GROUP BY 聚合，避免 N+1）。 */
    Map<Long, Long> countByStudents(Collection<Long> studentIds);

    /** 单学员面试次数（A-U06）。 */
    long countByStudent(long studentId);

    /** 学员面试记录分页（A-U07，completed_at DESC）。 */
    PageResult<InterviewRecordItem> pageByStudent(long studentId, int page, int pageSize);
}
