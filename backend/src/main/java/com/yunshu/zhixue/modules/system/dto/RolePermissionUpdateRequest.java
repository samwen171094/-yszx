package com.yunshu.zhixue.modules.system.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 保存角色权限（A-L05）：只提交叶子权限 id，全量覆盖。
 */
public record RolePermissionUpdateRequest(
        @NotNull(message = "权限列表不能为空")
        @Size(max = 100, message = "权限数量不正确")
        List<@NotNull(message = "权限 ID 不能为空") @Positive(message = "权限 ID 不正确") Long> permissionIds
) {
}
