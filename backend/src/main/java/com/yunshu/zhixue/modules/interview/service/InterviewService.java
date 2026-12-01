package com.yunshu.zhixue.modules.interview.service;

import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.interview.dto.InterviewAnswersRequest;
import com.yunshu.zhixue.modules.interview.dto.InterviewConfigResponse;
import com.yunshu.zhixue.modules.interview.dto.InterviewFinishRequest;
import com.yunshu.zhixue.modules.interview.dto.InterviewFinishResponse;
import com.yunshu.zhixue.modules.interview.dto.InterviewRecordPageItem;
import com.yunshu.zhixue.modules.interview.dto.InterviewReportResponse;
import com.yunshu.zhixue.modules.interview.dto.InterviewStartRequest;
import com.yunshu.zhixue.modules.interview.dto.InterviewStartResponse;
import com.yunshu.zhixue.modules.interview.dto.InterviewStatsResponse;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * AI 模拟面试（04 §4.7 P-I01 ~ P-I08）：配置、出题、SSE 逐题评分、报告与记录。
 */
public interface InterviewService {

    /** P-I01 面试配置（含今日剩余配额）。 */
    InterviewConfigResponse config(long studentId);

    /** P-I02 发起面试：扣配额、题库抽取 + AI 补生成、快照入 Redis。 */
    InterviewStartResponse start(long studentId, InterviewStartRequest request);

    /** P-I03 逐题评分（SSE：status → token → grade 事件流）。 */
    SseEmitter gradeStream(long studentId, String sessionId, InterviewAnswersRequest request);

    /** P-I04 结束面试：单事务落库（记录 + 逐题分 + 报告），删除快照。 */
    InterviewFinishResponse finish(long studentId, String sessionId, InterviewFinishRequest request);

    /** P-I05 报告详情（含趋势、六维、逐题回放、AI 覆盖率）。 */
    InterviewReportResponse reportDetail(long studentId, long reportId);

    /** P-I06 重新生成报告（覆盖原报告）。 */
    InterviewReportResponse regenerate(long studentId, long reportId);

    /** P-I07 面试记录分页。 */
    PageResult<InterviewRecordPageItem> records(long studentId, int page, int pageSize);

    /** P-I08 面试统计。 */
    InterviewStatsResponse stats(long studentId);
}
