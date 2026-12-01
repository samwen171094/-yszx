package com.yunshu.zhixue.modules.question.service;

import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.question.dto.QuestionBrowseDetail;
import com.yunshu.zhixue.modules.question.dto.QuestionBrowseItem;

/**
 * 学员端题库浏览（04 §4.3 P-B03 / P-B04）：仅已上架题目公开浏览。
 */
public interface QuestionBrowseService {

    /** P-B03 题目分页列表（doneCount/正确率经刷题统计门面批量聚合）。 */
    PageResult<QuestionBrowseItem> list(Long subjectId, Long stageId, Integer type, Integer difficulty,
                                        String keyword, int page, int pageSize);

    /** P-B04 题目详情；includeAnswer=true 且未登录由调用方返回 10001。 */
    QuestionBrowseDetail detail(long questionId, Long studentId, boolean includeAnswer);
}
