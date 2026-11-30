package com.yunshu.zhixue.modules.question.controller.admin;

import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.common.util.ClientIpUtils;
import com.yunshu.zhixue.modules.question.dto.QuestionAuditRequest;
import com.yunshu.zhixue.modules.question.dto.QuestionBatchIdsRequest;
import com.yunshu.zhixue.modules.question.dto.QuestionBatchStatusRequest;
import com.yunshu.zhixue.modules.question.dto.QuestionDetailResponse;
import com.yunshu.zhixue.modules.question.dto.QuestionImportConfirmRequest;
import com.yunshu.zhixue.modules.question.dto.QuestionImportConfirmResponse;
import com.yunshu.zhixue.modules.question.dto.QuestionImportPreviewResponse;
import com.yunshu.zhixue.modules.question.dto.QuestionListItem;
import com.yunshu.zhixue.modules.question.dto.QuestionRequest;
import com.yunshu.zhixue.modules.question.dto.QuestionStatsResponse;
import com.yunshu.zhixue.modules.question.dto.QuestionStatusRequest;
import com.yunshu.zhixue.modules.question.service.QuestionImportService;
import com.yunshu.zhixue.modules.question.service.QuestionService;
import com.yunshu.zhixue.security.LoginUser;
import com.yunshu.zhixue.security.RequirePermission;
import com.yunshu.zhixue.support.log.OperationLog;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 管理端-题库管理（A-Q01 ~ A-Q15）。
 */
@RestController
@RequestMapping("/api/admin/v1/questions")
@Tag(name = "管理端-题库管理")
public class AdminQuestionController {

    /** 日志目标名取题干前 20 字，防止超长文本写入操作日志列。 */
    private static final String TARGET_CONTENT =
            "#p0.content.substring(0, T(java.lang.Math).min(20, #p0.content.length()))";
    private static final String TARGET_CONTENT_UPDATE =
            "#p1.content.substring(0, T(java.lang.Math).min(20, #p1.content.length()))";

    private final QuestionService questionService;
    private final QuestionImportService questionImportService;

    public AdminQuestionController(QuestionService questionService,
                                   QuestionImportService questionImportService) {
        this.questionService = questionService;
        this.questionImportService = questionImportService;
    }

    @GetMapping("/stats")
    @RequirePermission("question:view")
    @Operation(summary = "统计卡 7 与阶段字典")
    public ApiResponse<QuestionStatsResponse> stats() {
        return ApiResponse.ok(questionService.stats());
    }

    @GetMapping
    @RequirePermission("question:view")
    @Operation(summary = "题目列表")
    public ApiResponse<PageResult<QuestionListItem>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long subjectId,
            @RequestParam(required = false) Long stageId,
            @RequestParam(required = false) Integer type,
            @RequestParam(required = false) Integer difficulty,
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize) {
        return ApiResponse.ok(questionService.list(
                keyword, subjectId, stageId, type, difficulty, status, page, pageSize));
    }

    @GetMapping("/{id}")
    @RequirePermission("question:view")
    @Operation(summary = "题目详情（含答题统计）")
    public ApiResponse<QuestionDetailResponse> detail(@PathVariable long id) {
        return ApiResponse.ok(questionService.detail(id));
    }

    @PostMapping
    @RequirePermission("question:add")
    @OperationLog(action = "新增", targetType = "题目", targetName = TARGET_CONTENT)
    @Operation(summary = "新增题目（初始状态待审核）")
    public ApiResponse<Void> create(@Valid @RequestBody QuestionRequest request) {
        questionService.create(request);
        return ApiResponse.ok();
    }

    @PutMapping("/{id}")
    @RequirePermission("question:edit")
    @OperationLog(action = "修改", targetType = "题目", targetName = TARGET_CONTENT_UPDATE)
    @Operation(summary = "编辑题目（全量覆盖，状态保持原状态）")
    public ApiResponse<Void> update(@PathVariable long id, @Valid @RequestBody QuestionRequest request) {
        questionService.update(id, request);
        return ApiResponse.ok();
    }

    @DeleteMapping("/{id}")
    @RequirePermission("question:delete")
    @OperationLog(action = "删除", targetType = "题目", targetName = "#p0")
    @Operation(summary = "删除题目（逻辑删除，不因引用阻断）")
    public ApiResponse<Void> delete(@PathVariable long id) {
        questionService.delete(id);
        return ApiResponse.ok();
    }

    @PostMapping("/{id}/audit")
    @RequirePermission("question:audit")
    @Operation(summary = "审核：通过→已上架 / 不通过→已驳回")
    public ApiResponse<Void> audit(
            @PathVariable long id,
            @Valid @RequestBody QuestionAuditRequest request,
            @AuthenticationPrincipal LoginUser current,
            HttpServletRequest servletRequest) {
        questionService.audit(id, request, current, ClientIpUtils.resolve(servletRequest));
        return ApiResponse.ok();
    }

    @PostMapping("/{id}/status")
    @RequirePermission("question:edit")
    @OperationLog(action = "禁用启用", targetType = "题目", targetName = "#p0")
    @Operation(summary = "上架/下架（on=上架/重新上架，off=下架）")
    public ApiResponse<Void> updateStatus(
            @PathVariable long id, @Valid @RequestBody QuestionStatusRequest request) {
        questionService.updateStatus(id, request);
        return ApiResponse.ok();
    }

    @PostMapping("/{id}/resubmit")
    @RequirePermission("question:edit")
    @OperationLog(action = "修改", targetType = "题目", targetName = "#p0")
    @Operation(summary = "已驳回→重新提交→待审核")
    public ApiResponse<Void> resubmit(@PathVariable long id) {
        questionService.resubmit(id);
        return ApiResponse.ok();
    }

    @PostMapping("/batch-status")
    @RequirePermission("question:edit")
    @OperationLog(action = "禁用启用", targetType = "题目", targetName = "'批量操作'")
    @Operation(summary = "批量上架/下架")
    public ApiResponse<Void> batchStatus(@Valid @RequestBody QuestionBatchStatusRequest request) {
        questionService.batchStatus(request);
        return ApiResponse.ok();
    }

    @PostMapping("/batch-delete")
    @RequirePermission("question:delete")
    @OperationLog(action = "删除", targetType = "题目", targetName = "'批量操作'")
    @Operation(summary = "批量删除")
    public ApiResponse<Void> batchDelete(@Valid @RequestBody QuestionBatchIdsRequest request) {
        questionService.batchDelete(request);
        return ApiResponse.ok();
    }

    @PostMapping("/import/preview")
    @RequirePermission("question:import")
    @Operation(summary = "Excel 批量导入预览（两段式①）")
    public ApiResponse<QuestionImportPreviewResponse> previewImport(
            @RequestParam(value = "file", required = false) MultipartFile file,
            @AuthenticationPrincipal LoginUser current) {
        return ApiResponse.ok(questionImportService.previewImport(file, current));
    }

    @PostMapping("/import/confirm")
    @RequirePermission("question:import")
    @Operation(summary = "确认批量导入（两段式②）")
    public ApiResponse<QuestionImportConfirmResponse> confirmImport(
            @Valid @RequestBody QuestionImportConfirmRequest request,
            @AuthenticationPrincipal LoginUser current,
            HttpServletRequest servletRequest) {
        return ApiResponse.ok(questionImportService.confirmImport(
                request, current, ClientIpUtils.resolve(servletRequest)));
    }

    @GetMapping("/import/template")
    @RequirePermission("question:import")
    @Operation(summary = "下载题库导入模板")
    public void template(HttpServletResponse response) {
        questionImportService.writeImportTemplate(response);
    }

    @GetMapping("/export")
    @RequirePermission("question:export")
    @OperationLog(action = "导出", targetType = "题目", targetName = "'筛选结果'")
    @Operation(summary = "按筛选导出（与导入 14 列一致、可回灌）")
    public void export(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long subjectId,
            @RequestParam(required = false) Long stageId,
            @RequestParam(required = false) Integer type,
            @RequestParam(required = false) Integer difficulty,
            @RequestParam(required = false) Integer status,
            HttpServletResponse response) {
        questionService.writeExport(keyword, subjectId, stageId, type, difficulty, status, response);
    }
}
