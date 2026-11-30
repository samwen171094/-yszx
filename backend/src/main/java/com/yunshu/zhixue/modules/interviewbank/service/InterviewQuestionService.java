package com.yunshu.zhixue.modules.interviewbank.service;

import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.interviewbank.dto.InterviewQuestionDetailResponse;
import com.yunshu.zhixue.modules.interviewbank.dto.InterviewQuestionListItem;
import com.yunshu.zhixue.modules.interviewbank.dto.InterviewQuestionRequest;

/**
 * 面试题库（A-I01~A-I05）；导入与模板见 InterviewQuestionImportService（A-I07/A-I08/A-I15）。
 * A-I09 检索测试、A-I10~A-I13 主题词表按 D4-21 暂缓，不在本轮。
 */
public interface InterviewQuestionService {

    PageResult<InterviewQuestionListItem> list(String keyword, Long subjectId, String topic,
                                               Integer difficulty, boolean unclassified,
                                               int page, int pageSize);

    InterviewQuestionDetailResponse detail(long id);

    void create(InterviewQuestionRequest request);

    void update(long id, InterviewQuestionRequest request);

    void delete(long id);
}
