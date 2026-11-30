package com.yunshu.zhixue.modules.auth.dto;

import java.util.List;

/**
 * 当前管理员信息（A-A04），用于前端菜单过滤与 v-permission。
 */
public record AdminProfileResponse(
        long id,
        String account,
        Long roleId,
        String roleName,
        String roleCode,
        List<String> permissions
) {
}
