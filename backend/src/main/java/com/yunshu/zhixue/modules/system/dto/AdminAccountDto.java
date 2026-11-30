package com.yunshu.zhixue.modules.system.dto;

/**
 * 登录校验所需的账号信息（不包含角色权限，权限按请求装载）。
 */
public record AdminAccountDto(
        Long id,
        String username,
        String passwordHash,
        Long roleId,
        Integer status,
        Integer isBuiltin
) {
}
