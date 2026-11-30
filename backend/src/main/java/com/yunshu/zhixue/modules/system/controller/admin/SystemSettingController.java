package com.yunshu.zhixue.modules.system.controller.admin;

import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.modules.system.dto.SiteSettingsResponse;
import com.yunshu.zhixue.modules.system.dto.SiteSettingsUpdateRequest;
import com.yunshu.zhixue.modules.system.service.SystemSettingService;
import com.yunshu.zhixue.security.RequirePermission;
import com.yunshu.zhixue.support.log.OperationLog;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端-系统设置（A-T01 ~ A-T03）。
 */
@RestController
@RequestMapping("/api/admin/v1/settings")
@Tag(name = "管理端-系统设置")
public class SystemSettingController {

    private final SystemSettingService systemSettingService;

    public SystemSettingController(SystemSettingService systemSettingService) {
        this.systemSettingService = systemSettingService;
    }

    @GetMapping
    @Operation(summary = "获取基本信息设置")
    public ApiResponse<SiteSettingsResponse> get() {
        return ApiResponse.ok(systemSettingService.getSettings());
    }

    @PutMapping
    @RequirePermission("system:setting")
    @OperationLog(action = "修改", targetType = "系统设置", targetName = "'基本信息设置'")
    @Operation(summary = "保存基本信息设置")
    public ApiResponse<SiteSettingsResponse> update(@Valid @RequestBody SiteSettingsUpdateRequest request) {
        return ApiResponse.ok(systemSettingService.updateSettings(request));
    }

    @PostMapping("/reset")
    @RequirePermission("system:setting")
    @OperationLog(action = "修改", targetType = "系统设置", targetName = "'基本信息设置'")
    @Operation(summary = "恢复默认设置")
    public ApiResponse<SiteSettingsResponse> reset() {
        return ApiResponse.ok(systemSettingService.resetSettings());
    }
}
