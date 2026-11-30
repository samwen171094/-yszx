package com.yunshu.zhixue.modules.system.controller.admin;

import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.system.dto.BatchIdsRequest;
import com.yunshu.zhixue.modules.system.dto.BatchStatusRequest;
import com.yunshu.zhixue.modules.system.dto.ResetPasswordResponse;
import com.yunshu.zhixue.modules.system.dto.RoleOption;
import com.yunshu.zhixue.modules.system.dto.UserCreateRequest;
import com.yunshu.zhixue.modules.system.dto.UserDetailResponse;
import com.yunshu.zhixue.modules.system.dto.UserListItem;
import com.yunshu.zhixue.modules.system.dto.UserUpdateRequest;
import com.yunshu.zhixue.modules.system.service.AdminUserService;
import com.yunshu.zhixue.security.LoginUser;
import com.yunshu.zhixue.security.RequirePermission;
import com.yunshu.zhixue.support.log.OperationLog;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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

import java.util.List;

/**
 * 管理端-用户管理（A-M01 ~ A-M09）。
 */
@RestController
@RequestMapping("/api/admin/v1/users")
@Tag(name = "管理端-用户管理")
public class AdminUserController {

    private final AdminUserService adminUserService;

    public AdminUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    @GetMapping
    @RequirePermission("user:view")
    @Operation(summary = "后台用户列表")
    public ApiResponse<PageResult<UserListItem>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long roleId,
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize) {
        return ApiResponse.ok(adminUserService.list(keyword, roleId, status, page, pageSize));
    }

    @PostMapping
    @RequirePermission("user:add")
    @OperationLog(action = "新增", targetType = "后台用户", targetName = "#p0.username")
    @Operation(summary = "新增后台用户")
    public ApiResponse<Void> create(@Valid @RequestBody UserCreateRequest request) {
        adminUserService.create(request);
        return ApiResponse.ok();
    }

    @PutMapping("/{id}")
    @RequirePermission("user:edit")
    @OperationLog(action = "修改", targetType = "后台用户", targetName = "#p1.username")
    @Operation(summary = "编辑后台用户")
    public ApiResponse<Void> update(@PathVariable long id,
                                    @Valid @RequestBody UserUpdateRequest request,
                                    @AuthenticationPrincipal LoginUser current) {
        adminUserService.update(id, request, current);
        return ApiResponse.ok();
    }

    @PutMapping("/batch-status")
    @RequirePermission("user:edit")
    @OperationLog(action = "禁用启用", targetType = "后台用户", targetName = "#p0.ids.size() + ' 个用户'")
    @Operation(summary = "批量启用/禁用用户")
    public ApiResponse<Void> batchStatus(@Valid @RequestBody BatchStatusRequest request,
                                         @AuthenticationPrincipal LoginUser current) {
        adminUserService.batchStatus(request, current);
        return ApiResponse.ok();
    }

    @DeleteMapping("/{id}")
    @RequirePermission("user:disable")
    @OperationLog(action = "删除", targetType = "后台用户", targetName = "#p0")
    @Operation(summary = "删除后台用户")
    public ApiResponse<Void> delete(@PathVariable long id,
                                    @AuthenticationPrincipal LoginUser current) {
        adminUserService.delete(id, current);
        return ApiResponse.ok();
    }

    @DeleteMapping("/batch")
    @RequirePermission("user:disable")
    @OperationLog(action = "删除", targetType = "后台用户", targetName = "#p0.ids.size() + ' 个用户'")
    @Operation(summary = "批量删除用户")
    public ApiResponse<Void> batchDelete(@Valid @RequestBody BatchIdsRequest request,
                                         @AuthenticationPrincipal LoginUser current) {
        adminUserService.batchDelete(request, current);
        return ApiResponse.ok();
    }

    @PostMapping("/{id}/reset-password")
    @RequirePermission("user:edit")
    @OperationLog(action = "修改", targetType = "后台用户", targetName = "#p0")
    @Operation(summary = "重置用户为默认密码")
    public ApiResponse<ResetPasswordResponse> resetPassword(@PathVariable long id) {
        return ApiResponse.ok(adminUserService.resetPassword(id));
    }

    @GetMapping("/{id}/detail")
    @RequirePermission("user:view")
    @Operation(summary = "后台用户详情")
    public ApiResponse<UserDetailResponse> detail(@PathVariable long id) {
        return ApiResponse.ok(adminUserService.detail(id));
    }

    @GetMapping("/role-options")
    @RequirePermission("user:view")
    @Operation(summary = "角色下拉选项（不含超管）")
    public ApiResponse<List<RoleOption>> roleOptions() {
        return ApiResponse.ok(adminUserService.roleOptions());
    }
}
