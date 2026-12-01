package com.yunshu.zhixue.modules.interview.controller.portal;

import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.response.ApiResponse;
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
import com.yunshu.zhixue.modules.interview.service.InterviewService;
import com.yunshu.zhixue.security.LoginUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * 学员端 AI 模拟面试接口（04 §4.7 P-I01 ~ P-I08）。
 */
@RestController
@RequestMapping("/api/portal/v1/interview")
@Tag(name = "学员端-AI面试")
public class PortalInterviewController {

    private final InterviewService interviewService;

    public PortalInterviewController(InterviewService interviewService) {
        this.interviewService = interviewService;
    }

    @GetMapping("/config")
    @Operation(summary = "面试配置（P-I01）")
    public ApiResponse<InterviewConfigResponse> config(@AuthenticationPrincipal LoginUser current) {
        return ApiResponse.ok(interviewService.config(requireStudentId(current)));
    }

    @PostMapping("/sessions")
    @Operation(summary = "发起面试（P-I02）")
    public ApiResponse<InterviewStartResponse> start(@AuthenticationPrincipal LoginUser current,
                                                     @Valid @RequestBody InterviewStartRequest request) {
        return ApiResponse.ok(interviewService.start(requireStudentId(current), request));
    }

    @PostMapping("/sessions/{id}/answers")
    @Operation(summary = "逐题评分（P-I03，SSE 事件流）")
    public SseEmitter gradeStream(@AuthenticationPrincipal LoginUser current,
                                  @PathVariable("id") String id,
                                  @Valid @RequestBody InterviewAnswersRequest request) {
        return interviewService.gradeStream(requireStudentId(current), id, request);
    }

    @PostMapping("/sessions/{id}/finish")
    @Operation(summary = "结束面试（P-I04）")
    public ApiResponse<InterviewFinishResponse> finish(@AuthenticationPrincipal LoginUser current,
                                                       @PathVariable("id") String id,
                                                       @Valid @RequestBody InterviewFinishRequest request) {
        return ApiResponse.ok(interviewService.finish(requireStudentId(current), id, request));
    }

    @GetMapping("/reports/{id}")
    @Operation(summary = "面试报告详情（P-I05）")
    public ApiResponse<InterviewReportResponse> reportDetail(@AuthenticationPrincipal LoginUser current,
                                                             @PathVariable("id") long id) {
        return ApiResponse.ok(interviewService.reportDetail(requireStudentId(current), id));
    }

    @PostMapping("/reports/{id}/regenerate")
    @Operation(summary = "重新生成报告（P-I06）")
    public ApiResponse<InterviewReportResponse> regenerate(@AuthenticationPrincipal LoginUser current,
                                                           @PathVariable("id") long id) {
        return ApiResponse.ok(interviewService.regenerate(requireStudentId(current), id));
    }

    @GetMapping("/records")
    @Operation(summary = "面试记录（P-I07）")
    public ApiResponse<PageResult<InterviewRecordPageItem>> records(
            @AuthenticationPrincipal LoginUser current,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "pageSize", defaultValue = "10") int pageSize) {
        return ApiResponse.ok(interviewService.records(requireStudentId(current), page, pageSize));
    }

    @GetMapping("/records/stats")
    @Operation(summary = "面试统计（P-I08）")
    public ApiResponse<InterviewStatsResponse> stats(@AuthenticationPrincipal LoginUser current) {
        return ApiResponse.ok(interviewService.stats(requireStudentId(current)));
    }

    private static long requireStudentId(LoginUser current) {
        if (current == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return current.getUserId();
    }
}
