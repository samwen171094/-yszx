package com.yunshu.zhixue.modules.student.controller.admin;

import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.interview.dto.InterviewRecordItem;
import com.yunshu.zhixue.modules.student.dto.StudentBatchIdsRequest;
import com.yunshu.zhixue.modules.student.dto.StudentBatchStatusRequest;
import com.yunshu.zhixue.modules.student.dto.StudentDetailResponse;
import com.yunshu.zhixue.modules.student.dto.StudentListItem;
import com.yunshu.zhixue.modules.student.dto.StudentStatusRequest;
import com.yunshu.zhixue.modules.student.service.StudentService;
import com.yunshu.zhixue.security.RequirePermission;
import com.yunshu.zhixue.support.log.OperationLog;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端-学员管理（A-U01 ~ A-U08）。禁用走 edit、导出走 view（D4-5）；埋点口径见 04 注 4。
 */
@RestController
@RequestMapping("/api/admin/v1/students")
@Tag(name = "管理端-学员管理")
public class AdminStudentController {

    private final StudentService studentService;

    public AdminStudentController(StudentService studentService) {
        this.studentService = studentService;
    }

    @GetMapping
    @RequirePermission("student:view")
    @Operation(summary = "学员列表（行内含批量聚合学习统计）")
    public ApiResponse<PageResult<StudentListItem>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize) {
        return ApiResponse.ok(studentService.list(keyword, status, page, pageSize));
    }

    @PutMapping("/{id}/status")
    @RequirePermission("student:edit")
    @OperationLog(action = "禁用启用", targetType = "学员", targetName = "#p0")
    @Operation(summary = "启用/禁用学员")
    public ApiResponse<Void> updateStatus(
            @PathVariable long id, @Valid @RequestBody StudentStatusRequest request) {
        studentService.updateStatus(id, request);
        return ApiResponse.ok();
    }

    @PutMapping("/batch-status")
    @RequirePermission("student:edit")
    @OperationLog(action = "禁用启用", targetType = "学员", targetName = "#request.ids().size() + ' 个学员'")
    @Operation(summary = "批量启用/禁用")
    public ApiResponse<Void> batchStatus(@Valid @RequestBody StudentBatchStatusRequest request) {
        studentService.batchStatus(request);
        return ApiResponse.ok();
    }

    @DeleteMapping("/{id}")
    @RequirePermission("student:delete")
    @OperationLog(action = "删除", targetType = "学员", targetName = "#p0")
    @Operation(summary = "删除学员（逻辑删除，明细保留）")
    public ApiResponse<Void> delete(@PathVariable long id) {
        studentService.delete(id);
        return ApiResponse.ok();
    }

    @DeleteMapping("/batch")
    @RequirePermission("student:delete")
    @OperationLog(action = "删除", targetType = "学员", targetName = "#request.ids().size() + ' 个学员'")
    @Operation(summary = "批量删除")
    public ApiResponse<Void> batchDelete(@Valid @RequestBody StudentBatchIdsRequest request) {
        studentService.batchDelete(request);
        return ApiResponse.ok();
    }

    @GetMapping("/{id}/detail")
    @RequirePermission("student:view")
    @Operation(summary = "学员详情（资料 + 学习统计）")
    public ApiResponse<StudentDetailResponse> detail(@PathVariable long id) {
        return ApiResponse.ok(studentService.detail(id));
    }

    @GetMapping("/{id}/interviews")
    @RequirePermission("student:view")
    @Operation(summary = "学员 AI 面试记录（弹窗内分页，默认 5 条/页）")
    public ApiResponse<PageResult<InterviewRecordItem>> interviews(
            @PathVariable long id,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "5") int pageSize) {
        return ApiResponse.ok(studentService.interviewRecords(id, page, pageSize));
    }

    @GetMapping("/export")
    @RequirePermission("student:view")
    @OperationLog(action = "导出", targetType = "学员", targetName = "'全部学员'")
    @Operation(summary = "按筛选导出学员列表 Excel（10 列，上限 1 万行）")
    public void export(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer status,
            HttpServletResponse response) {
        studentService.writeExport(keyword, status, response);
    }
}
