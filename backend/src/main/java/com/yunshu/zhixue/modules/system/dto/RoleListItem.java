package com.yunshu.zhixue.modules.system.dto;

import java.util.List;

public record RoleListItem(
        Long id,
        String name,
        String code,
        String description,
        long userCount,
        boolean isSuperAdmin,
        List<String> permissions
) {
}
