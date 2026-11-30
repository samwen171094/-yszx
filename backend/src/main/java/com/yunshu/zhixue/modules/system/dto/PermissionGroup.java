package com.yunshu.zhixue.modules.system.dto;

import java.util.List;

public record PermissionGroup(
        Long id,
        String name,
        String code,
        List<PermissionNode> permissions
) {
}
