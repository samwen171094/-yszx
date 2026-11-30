package com.yunshu.zhixue.modules.interviewbank.controller.admin;

import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.common.util.ClientIpUtils;
import com.yunshu.zhixue.modules.interviewbank.dto.InterviewImportConfirmRequest;
import com.yunshu.zhixue.modules.interviewbank.dto.InterviewImportConfirmResponse;
import com.yunshu.zhixue.modules.interviewbank.dto.InterviewImportPreviewResponse;
import com.yunshu.zhixue.modules.interviewbank.dto.InterviewQuestionDetailResponse;
import com.yunshu.zhixue.modules.interviewbank.dto.InterviewQuestionListItem;
import com.yunshu.zhixue.modules.interviewbank.dto.InterviewQuestionRequest;
import com.yunshu.zhixue.modules.interviewbank.service.InterviewQuestionImportService;
import com.yunshu.zhixue.modules.interviewbank.service.InterviewQuestionService;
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
 * 管理端-面试题库（A-I01~A-I05、A-I07/A-I08/A-I15）。
 * A-I09 检索测试、A-I10~A-I13 主题词表按 D4-21 暂缓不实现；导入沿用 interviewbank:edit（A-I15 注）。
 */
@RestController
@RequestMapping("/api/admin/v1/interview-questions")
@Tag(name = "管理端-面试题库")
public class AdminInterviewQuestionController {

    /** 日志目标名取题干前 20 字，防止超长文本写入操作日志列。 */
    private static final String TARGET_CONTENT =
            "#p0.content.substring(0, T(java.lang.Math).min(20, #p0.content.length()))";
    private static final String TARGET_CONTENT_UPDATE =
            "#p1.content.substring(0, T(java.lang.Math).min(20, #p1.content.length()))";

    private final InterviewQuestionService interviewQuestionService;
    private final InterviewQuestionImportService interviewQuestionImportService;

    public AdminInterviewQuestionController(InterviewQuestionService interviewQuestionService,
                                            InterviewQuestionImportService interviewQuestionImportService) {
        this.interviewQuestionService = interviewQuestionService;
        this.interviewQuestionImportService = interviewQuestionImportService;
    }

    @GetMapping
    @RequirePermission("interviewbank:view")
    @Operation(summary = "面试题列表")
    public ApiResponse<PageResult<InterviewQuestionListItem>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long subjectId,
            @RequestParam(required = false) String topic,
            @RequestParam(required = false) Integer difficulty,
            @RequestParam(required = false) Boolean unclassified,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize) {
        return ApiResponse.ok(interviewQuestionService.list(
                keyword, subjectId, topic, difficulty,
                Boolean.TRUE.equals(unclassified), page, pageSize));
    }

    @GetMapping("/{id}")
    @RequirePermission("interviewbank:view")
    @Operation(summary = "面试题详情")
    public ApiResponse<InterviewQuestionDetailResponse> detail(@PathVariable long id) {
        return ApiResponse.ok(interviewQuestionService.detail(id));
    }

    @PostMapping
    @RequirePermission("interviewbank:edit")
    @OperationLog(action = "新增", targetType = "面试题", targetName = TARGET_CONTENT)
    @Operation(summary = "手工录入题目")
    public ApiResponse<Void> create(@Valid @RequestBody InterviewQuestionRequest request) {
        interviewQuestionService.create(request);
        return ApiResponse.ok();
    }

    @PutMapping("/{id}")
    @RequirePermission("interviewbank:edit")
    @OperationLog(action = "修改", targetType = "面试题", targetName = TARGET_CONTENT_UPDATE)
    @Operation(summary = "编辑题目（全字段覆盖，来源三字段不变）")
    public ApiResponse<Void> update(@PathVariable long id,
                                    @Valid @RequestBody InterviewQuestionRequest request) {
        interviewQuestionService.update(id, request);
        return ApiResponse.ok();
    }

    @DeleteMapping("/{id}")
    @RequirePermission("interviewbank:delete")
    @OperationLog(action = "删除", targetType = "面试题", targetName = "#p0")
    @Operation(summary = "删除题目（逻辑删除）")
    public ApiResponse<Void> delete(@PathVariable long id) {
        interviewQuestionService.delete(id);
        return ApiResponse.ok();
    }

    @PostMapping("/import/preview")
    @RequirePermission("interviewbank:edit")
    @Operation(summary = "Excel 批量导入预览（两段式①）")
    public ApiResponse<InterviewImportPreviewResponse> previewImport(
            @RequestParam(value = "file", required = false) MultipartFile file,
            @AuthenticationPrincipal LoginUser current) {
        return ApiResponse.ok(interviewQuestionImportService.previewImport(file, current));
    }

    @PostMapping("/import/confirm")
    @RequirePermission("interviewbank:edit")
    @Operation(summary = "确认批量导入（两段式②）")
    public ApiResponse<InterviewImportConfirmResponse> confirmImport(
            @Valid @RequestBody InterviewImportConfirmRequest request,
            @AuthenticationPrincipal LoginUser current,
            HttpServletRequest servletRequest) {
        return ApiResponse.ok(interviewQuestionImportService.confirmImport(
                request, current, ClientIpUtils.resolve(servletRequest)));
    }

    @GetMapping("/import/template")
    @RequirePermission("interviewbank:edit")
    @Operation(summary = "下载面试题导入模板")
    public void template(HttpServletResponse response) {
        interviewQuestionImportService.writeImportTemplate(response);
    }
}
