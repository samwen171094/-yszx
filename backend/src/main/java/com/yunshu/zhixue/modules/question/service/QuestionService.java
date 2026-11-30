package com.yunshu.zhixue.modules.question.service;

import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.question.dto.QuestionAuditRequest;
import com.yunshu.zhixue.modules.question.dto.QuestionBatchIdsRequest;
import com.yunshu.zhixue.modules.question.dto.QuestionBatchStatusRequest;
import com.yunshu.zhixue.modules.question.dto.QuestionDetailResponse;
import com.yunshu.zhixue.modules.question.dto.QuestionListItem;
import com.yunshu.zhixue.modules.question.dto.QuestionRequest;
import com.yunshu.zhixue.modules.question.dto.QuestionStatsResponse;
import com.yunshu.zhixue.modules.question.dto.QuestionStatusRequest;
import com.yunshu.zhixue.security.LoginUser;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 题库管理（A-Q01~A-Q11、A-Q15）；导入导出模板见 QuestionImportService（A-Q12~A-Q14）。
 */
public interface QuestionService {

    QuestionStatsResponse stats();

    PageResult<QuestionListItem> list(String keyword, Long subjectId, Long stageId,
                                      Integer type, Integer difficulty, Integer status,
                                      int page, int pageSize);

    QuestionDetailResponse detail(long id);

    void create(QuestionRequest request);

    void update(long id, QuestionRequest request);

    void delete(long id);

    void audit(long id, QuestionAuditRequest request, LoginUser current, String ip);

    void updateStatus(long id, QuestionStatusRequest request);

    void resubmit(long id);

    void batchStatus(QuestionBatchStatusRequest request);

    void batchDelete(QuestionBatchIdsRequest request);

    /** 按筛选导出（A-Q15）：14 列与导入一致、可回灌，单次上限 1 万行。 */
    void writeExport(String keyword, Long subjectId, Long stageId,
                     Integer type, Integer difficulty, Integer status,
                     HttpServletResponse response);
}
