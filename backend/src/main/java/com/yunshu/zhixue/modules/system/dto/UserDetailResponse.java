package com.yunshu.zhixue.modules.system.dto;

import java.time.LocalDateTime;
import java.util.List;

public record UserDetailResponse(
        Long id,
        String username,
        String avatarUrl,
        String mobile,
        String email,
        Long roleId,
        String roleName,
        String roleCode,
        Integer status,
        Integer isBuiltin,
        LocalDateTime createdAt,
        LocalDateTime lastLoginAt,
        List<OperationLogBrief> recentOperations
) {
}
