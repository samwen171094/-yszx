package com.yunshu.zhixue.modules.study.controller.portal;

import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.study.dto.PracticeStartResponse;
import com.yunshu.zhixue.modules.study.dto.WrongQuestionListItem;
import com.yunshu.zhixue.modules.study.dto.WrongQuestionStatsResponse;
import com.yunshu.zhixue.modules.study.dto.WrongRedoStartRequest;
import com.yunshu.zhixue.modules.study.service.WrongQuestionService;
import com.yunshu.zhixue.security.LoginUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 学员端错题本接口（04 §4.5 P-W01 ~ P-W05）。
 */
@RestController
@RequestMapping("/api/portal/v1/wrong-questions")
@Tag(name = "学员端-错题本")
public class PortalWrongQuestionController {

    private final WrongQuestionService wrongQuestionService;

    public PortalWrongQuestionController(WrongQuestionService wrongQuestionService) {
        this.wrongQuestionService = wrongQuestionService;
    }

    @GetMapping("/stats")
    @Operation(summary = "错题统计（P-W01）")
    public ApiResponse<WrongQuestionStatsResponse> stats(@AuthenticationPrincipal LoginUser current) {
        return ApiResponse.ok(wrongQuestionService.stats(requireStudentId(current)));
    }

    @GetMapping
    @Operation(summary = "错题列表（P-W02）")
    public ApiResponse<PageResult<WrongQuestionListItem>> list(
            @AuthenticationPrincipal LoginUser current,
            @RequestParam(value = "status", required = false) Integer status,
            @RequestParam(value = "type", required = false) Integer type,
            @RequestParam(value = "days", required = false) Integer days,
            @RequestParam(value = "sort", required = false) String sort,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "pageSize", defaultValue = "10") int pageSize) {
        return ApiResponse.ok(wrongQuestionService.list(
                requireStudentId(current), status, type, days, sort, page, pageSize));
    }

    @PostMapping("/redo-start")
    @Operation(summary = "错题重做（P-W03，复用 P-P01 组卷）")
    public ApiResponse<PracticeStartResponse> redoStart(
            @AuthenticationPrincipal LoginUser current,
            @Valid @RequestBody WrongRedoStartRequest request) {
        return ApiResponse.ok(wrongQuestionService.redoStart(requireStudentId(current), request.ids()));
    }

    @PostMapping("/{id}/mastered")
    @Operation(summary = "标记已掌握（P-W04）")
    public ApiResponse<Void> markMastered(@AuthenticationPrincipal LoginUser current,
                                          @PathVariable("id") long id) {
        wrongQuestionService.markMastered(requireStudentId(current), id);
        return ApiResponse.ok();
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "移除错题（P-W05）")
    public ApiResponse<Void> remove(@AuthenticationPrincipal LoginUser current,
                                    @PathVariable("id") long id) {
        wrongQuestionService.remove(requireStudentId(current), id);
        return ApiResponse.ok();
    }

    private static long requireStudentId(LoginUser current) {
        if (current == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return current.getUserId();
    }
}
