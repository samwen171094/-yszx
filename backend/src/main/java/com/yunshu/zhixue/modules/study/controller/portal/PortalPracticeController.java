package com.yunshu.zhixue.modules.study.controller.portal;

import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.modules.study.dto.PracticeStartRequest;
import com.yunshu.zhixue.modules.study.dto.PracticeStartResponse;
import com.yunshu.zhixue.modules.study.dto.PracticeSubmitRequest;
import com.yunshu.zhixue.modules.study.dto.PracticeSubmitResponse;
import com.yunshu.zhixue.modules.study.service.PracticeService;
import com.yunshu.zhixue.security.LoginUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 学员端刷题接口（04 §4.4 P-P01 / P-P02）。
 */
@RestController
@RequestMapping("/api/portal/v1")
@Tag(name = "学员端-刷题")
public class PortalPracticeController {

    private final PracticeService practiceService;

    public PortalPracticeController(PracticeService practiceService) {
        this.practiceService = practiceService;
    }

    @PostMapping("/practice/start")
    @Operation(summary = "开始练习（P-P01）")
    public ApiResponse<PracticeStartResponse> start(@AuthenticationPrincipal LoginUser current,
                                                    @Valid @RequestBody PracticeStartRequest request) {
        return ApiResponse.ok(practiceService.start(requireStudentId(current), request));
    }

    @PostMapping("/practice/{practiceId}/submit")
    @Operation(summary = "提交作答（P-P02）")
    public ApiResponse<PracticeSubmitResponse> submit(@AuthenticationPrincipal LoginUser current,
                                                      @PathVariable("practiceId") String practiceId,
                                                      @Valid @RequestBody PracticeSubmitRequest request) {
        // practiceId 为前端会话标识，服务端仅作路径占位、不校验不存储（阶段 5 评审 A6）
        return ApiResponse.ok(practiceService.submit(requireStudentId(current), practiceId, request));
    }

    private static long requireStudentId(LoginUser current) {
        if (current == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return current.getUserId();
    }
}
