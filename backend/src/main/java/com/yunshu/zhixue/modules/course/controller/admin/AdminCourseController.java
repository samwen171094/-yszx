package com.yunshu.zhixue.modules.course.controller.admin;

import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.common.util.ClientIpUtils;
import com.yunshu.zhixue.modules.course.dto.CourseImportConfirmRequest;
import com.yunshu.zhixue.modules.course.dto.CourseImportConfirmResponse;
import com.yunshu.zhixue.modules.course.dto.CourseImportPreviewResponse;
import com.yunshu.zhixue.modules.course.dto.CourseItem;
import com.yunshu.zhixue.modules.course.dto.CourseRequest;
import com.yunshu.zhixue.modules.course.dto.CourseStatsResponse;
import com.yunshu.zhixue.modules.course.service.CourseService;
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
 * 管理端-B站课程库（A-C01 ~ A-C08）。
 */
@RestController
@RequestMapping("/api/admin/v1/courses")
@Tag(name = "管理端-课程库")
public class AdminCourseController {

    private final CourseService courseService;

    public AdminCourseController(CourseService courseService) {
        this.courseService = courseService;
    }

    @GetMapping("/stats")
    @RequirePermission("course:view")
    @Operation(summary = "课程统计卡与学科字典")
    public ApiResponse<CourseStatsResponse> stats() {
        return ApiResponse.ok(courseService.stats());
    }

    @GetMapping
    @RequirePermission("course:view")
    @Operation(summary = "课程列表")
    public ApiResponse<PageResult<CourseItem>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long subjectId,
            @RequestParam(required = false) Integer source,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize) {
        return ApiResponse.ok(courseService.list(keyword, subjectId, source, page, pageSize));
    }

    @PostMapping
    @RequirePermission("course:add")
    @OperationLog(action = "新增", targetType = "课程", targetName = "#p0.name")
    @Operation(summary = "新增课程")
    public ApiResponse<Void> create(@Valid @RequestBody CourseRequest request) {
        courseService.create(request);
        return ApiResponse.ok();
    }

    @PutMapping("/{id}")
    @RequirePermission("course:edit")
    @OperationLog(action = "修改", targetType = "课程", targetName = "#p1.name")
    @Operation(summary = "编辑课程")
    public ApiResponse<Void> update(@PathVariable long id, @Valid @RequestBody CourseRequest request) {
        courseService.update(id, request);
        return ApiResponse.ok();
    }

    @DeleteMapping("/{id}")
    @RequirePermission("course:delete")
    @OperationLog(action = "删除", targetType = "课程", targetName = "#p0")
    @Operation(summary = "删除课程")
    public ApiResponse<Void> delete(@PathVariable long id) {
        courseService.delete(id);
        return ApiResponse.ok();
    }

    @PostMapping("/import/preview")
    @RequirePermission("course:add")
    @Operation(summary = "Excel 批量导入预览")
    public ApiResponse<CourseImportPreviewResponse> previewImport(
            @RequestParam(value = "file", required = false) MultipartFile file,
            @AuthenticationPrincipal LoginUser current) {
        return ApiResponse.ok(courseService.previewImport(file, current));
    }

    @PostMapping("/import/confirm")
    @RequirePermission("course:add")
    @Operation(summary = "确认批量导入")
    public ApiResponse<CourseImportConfirmResponse> confirmImport(
            @Valid @RequestBody CourseImportConfirmRequest request,
            @AuthenticationPrincipal LoginUser current,
            HttpServletRequest servletRequest) {
        return ApiResponse.ok(courseService.confirmImport(
                request, current, ClientIpUtils.resolve(servletRequest)));
    }

    @GetMapping("/import/template")
    @RequirePermission("course:add")
    @Operation(summary = "下载课程导入模板")
    public void template(HttpServletResponse response) {
        courseService.writeImportTemplate(response);
    }
}
