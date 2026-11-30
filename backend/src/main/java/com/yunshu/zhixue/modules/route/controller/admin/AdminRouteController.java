package com.yunshu.zhixue.modules.route.controller.admin;

import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.modules.route.dto.RouteCourseCandidatesResponse;
import com.yunshu.zhixue.modules.route.dto.RouteCoursePreviewItem;
import com.yunshu.zhixue.modules.route.dto.RouteCoursesAddRequest;
import com.yunshu.zhixue.modules.route.dto.RouteCoursesAddResponse;
import com.yunshu.zhixue.modules.route.dto.RouteCoursesSortRequest;
import com.yunshu.zhixue.modules.route.dto.RouteCreateResponse;
import com.yunshu.zhixue.modules.route.dto.RouteDetailResponse;
import com.yunshu.zhixue.modules.route.dto.RouteListItem;
import com.yunshu.zhixue.modules.route.dto.RouteRequest;
import com.yunshu.zhixue.modules.route.dto.RouteStatusRequest;
import com.yunshu.zhixue.modules.route.service.RouteService;
import com.yunshu.zhixue.modules.subject.dto.SubjectOption;
import com.yunshu.zhixue.security.RequirePermission;
import com.yunshu.zhixue.support.log.OperationLog;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理端-学习路线管理（A-R01 ~ A-R12）。
 */
@RestController
@RequestMapping("/api/admin/v1/routes")
@Tag(name = "管理端-学习路线")
public class AdminRouteController {

    private final RouteService routeService;

    public AdminRouteController(RouteService routeService) {
        this.routeService = routeService;
    }

    @GetMapping
    @RequirePermission("route:view")
    @Operation(summary = "路线卡片列表（全量）")
    public ApiResponse<List<RouteListItem>> list() {
        return ApiResponse.ok(routeService.list());
    }

    @PostMapping
    @RequirePermission("route:add")
    @OperationLog(action = "新增", targetType = "学习路线", targetName = "#p0.name")
    @Operation(summary = "新建路线基本信息")
    public ApiResponse<RouteCreateResponse> create(@Valid @RequestBody RouteRequest request) {
        return ApiResponse.ok(routeService.create(request));
    }

    @PutMapping("/{id}")
    @RequirePermission("route:edit")
    @OperationLog(action = "修改", targetType = "学习路线", targetName = "#p1.name")
    @Operation(summary = "编辑路线基本信息")
    public ApiResponse<Void> update(@PathVariable long id, @Valid @RequestBody RouteRequest request) {
        routeService.update(id, request);
        return ApiResponse.ok();
    }

    @PutMapping("/{id}/status")
    @RequirePermission("route:edit")
    @OperationLog(action = "禁用启用", targetType = "学习路线", targetName = "#p0")
    @Operation(summary = "启用/禁用路线")
    public ApiResponse<Void> updateStatus(@PathVariable long id, @Valid @RequestBody RouteStatusRequest request) {
        routeService.updateStatus(id, request);
        return ApiResponse.ok();
    }

    @DeleteMapping("/{id}")
    @RequirePermission("route:delete")
    @OperationLog(action = "删除", targetType = "学习路线", targetName = "#p0")
    @Operation(summary = "删除路线（级联逻辑删除路线课程）")
    public ApiResponse<Void> delete(@PathVariable long id) {
        routeService.delete(id);
        return ApiResponse.ok();
    }

    @GetMapping("/{id}/detail")
    @RequirePermission("route:view")
    @Operation(summary = "路线详情与课程管理数据")
    public ApiResponse<RouteDetailResponse> detail(@PathVariable long id) {
        return ApiResponse.ok(routeService.detail(id));
    }

    @PostMapping("/{id}/courses")
    @RequirePermission("route:edit")
    @OperationLog(action = "修改", targetType = "学习路线", targetName = "#p0")
    @Operation(summary = "从课程库批量添加课程")
    public ApiResponse<RouteCoursesAddResponse> addCourses(
            @PathVariable long id,
            @Valid @RequestBody RouteCoursesAddRequest request) {
        return ApiResponse.ok(routeService.addCourses(id, request));
    }

    @DeleteMapping("/{id}/courses/{courseId}")
    @RequirePermission("route:edit")
    @OperationLog(action = "修改", targetType = "学习路线", targetName = "#p0")
    @Operation(summary = "从路线移除课程")
    public ApiResponse<Void> removeCourse(@PathVariable long id, @PathVariable long courseId) {
        routeService.removeCourse(id, courseId);
        return ApiResponse.ok();
    }

    @PutMapping("/{id}/courses/sort")
    @RequirePermission("route:edit")
    @OperationLog(action = "修改", targetType = "学习路线", targetName = "#p0")
    @Operation(summary = "学习顺序全量重排")
    public ApiResponse<Void> sortCourses(
            @PathVariable long id,
            @Valid @RequestBody RouteCoursesSortRequest request) {
        routeService.sortCourses(id, request);
        return ApiResponse.ok();
    }

    @GetMapping("/subject-options")
    @RequirePermission("route:view")
    @Operation(summary = "学科字典")
    public ApiResponse<List<SubjectOption>> subjectOptions() {
        return ApiResponse.ok(routeService.subjectOptions());
    }

    @GetMapping("/{id}/course-candidates")
    @RequirePermission("route:view")
    @Operation(summary = "「从课程库添加」候选课程（按本学科/其他学科分组）")
    public ApiResponse<RouteCourseCandidatesResponse> courseCandidates(
            @PathVariable long id,
            @RequestParam(required = false) String keyword) {
        return ApiResponse.ok(routeService.courseCandidates(id, keyword));
    }

    @GetMapping("/course-candidates")
    @RequirePermission("route:view")
    @Operation(summary = "学科课程清单（新建/编辑弹窗勾选数据源）")
    public ApiResponse<List<RouteCoursePreviewItem>> subjectCourses(
            @RequestParam long subjectId,
            @RequestParam(required = false) String keyword) {
        return ApiResponse.ok(routeService.subjectCourses(subjectId, keyword));
    }
}
