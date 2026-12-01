package com.yunshu.zhixue.modules.system.controller.admin;

import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.system.dto.DashboardActivityItem;
import com.yunshu.zhixue.modules.system.dto.DashboardDistributionItem;
import com.yunshu.zhixue.modules.system.dto.DashboardGrowthPoint;
import com.yunshu.zhixue.modules.system.dto.DashboardOverviewResponse;
import com.yunshu.zhixue.modules.system.service.DashboardService;
import com.yunshu.zhixue.security.RequirePermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理端数据看板（04 §5.2 A-D01 ~ A-D04，dashboard:view）。
 */
@RestController
@RequestMapping("/api/admin/v1/dashboard")
@Tag(name = "管理端-数据看板")
public class AdminDashboardController {

    private final DashboardService dashboardService;

    public AdminDashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/overview")
    @RequirePermission("dashboard:view")
    @Operation(summary = "统计卡与趋势（A-D01）")
    public ApiResponse<DashboardOverviewResponse> overview() {
        return ApiResponse.ok(dashboardService.overview());
    }

    @GetMapping("/user-growth")
    @RequirePermission("dashboard:view")
    @Operation(summary = "用户增长曲线（A-D02）")
    public ApiResponse<List<DashboardGrowthPoint>> userGrowth(
            @RequestParam(value = "range", defaultValue = "7") int range) {
        return ApiResponse.ok(dashboardService.userGrowth(range));
    }

    @GetMapping("/question-distribution")
    @RequirePermission("dashboard:view")
    @Operation(summary = "题目学科分布（A-D03）")
    public ApiResponse<List<DashboardDistributionItem>> questionDistribution() {
        return ApiResponse.ok(dashboardService.questionDistribution());
    }

    @GetMapping("/recent-activities")
    @RequirePermission("dashboard:view")
    @Operation(summary = "最近活动（A-D04）")
    public ApiResponse<PageResult<DashboardActivityItem>> recentActivities(
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "pageSize", defaultValue = "8") int pageSize) {
        return ApiResponse.ok(dashboardService.recentActivities(page, pageSize));
    }
}
