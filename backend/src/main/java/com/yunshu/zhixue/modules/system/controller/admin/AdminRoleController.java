package com.yunshu.zhixue.modules.system.controller.admin;

import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.modules.system.dto.PermissionGroup;
import com.yunshu.zhixue.modules.system.dto.RoleCreateRequest;
import com.yunshu.zhixue.modules.system.dto.RoleListItem;
import com.yunshu.zhixue.modules.system.dto.RolePermissionUpdateRequest;
import com.yunshu.zhixue.modules.system.service.RoleService;
import com.yunshu.zhixue.support.log.OperationLog;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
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
 * 管理端-角色权限（A-L01 ~ A-L05），仅超级管理员可用。
 */
@RestController
@RequestMapping("/api/admin/v1")
@PreAuthorize("hasRole('super_admin')")
@Tag(name = "管理端-角色权限")
public class AdminRoleController {

    private final RoleService roleService;

    public AdminRoleController(RoleService roleService) {
        this.roleService = roleService;
    }

    @GetMapping("/roles")
    @Operation(summary = "角色卡片列表")
    public ApiResponse<List<RoleListItem>> list() {
        return ApiResponse.ok(roleService.list());
    }

    @PostMapping("/roles")
    @OperationLog(action = "新增", targetType = "角色", targetName = "#p0.name")
    @Operation(summary = "新增角色")
    public ApiResponse<Void> create(@Valid @RequestBody RoleCreateRequest request) {
        roleService.create(request);
        return ApiResponse.ok();
    }

    @DeleteMapping("/roles/{id}")
    @OperationLog(action = "删除", targetType = "角色", targetName = "#p0")
    @Operation(summary = "删除角色")
    public ApiResponse<Void> delete(@PathVariable long id) {
        roleService.delete(id);
        return ApiResponse.ok();
    }

    @GetMapping("/permissions/tree")
    @Operation(summary = "权限树（9 组 33 项）")
    public ApiResponse<List<PermissionGroup>> permissionTree(
            @RequestParam(required = false) Long roleId) {
        return ApiResponse.ok(roleService.permissionTree(roleId));
    }

    @PutMapping("/roles/{id}/permissions")
    @OperationLog(action = "修改", targetType = "权限", targetName = "#p0")
    @Operation(summary = "保存角色权限（全量覆盖）")
    public ApiResponse<Void> savePermissions(@PathVariable long id,
                                             @Valid @RequestBody RolePermissionUpdateRequest request) {
        roleService.savePermissions(id, request);
        return ApiResponse.ok();
    }
}
