package com.yunshu.zhixue.modules.system.dto;

import java.time.LocalDateTime;

public record UserListItem(
        Long id,
        String username,
        String mobile,
        String email,
        Long roleId,
        String roleName,
        String roleCode,
        Integer status,
        Integer isBuiltin,
        String avatarUrl,
        LocalDateTime lastLoginAt,
        LocalDateTime createdAt
) {
}
