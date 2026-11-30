package com.yunshu.zhixue.modules.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RoleCreateRequest(
        @NotBlank(message = "请输入角色名称")
        @Size(max = 50, message = "角色名称长度不能超过 50 位")
        String name,

        @NotBlank(message = "请输入角色编码")
        @Size(max = 50, message = "角色编码长度不能超过 50 位")
        String code,

        @Size(max = 255, message = "角色描述长度不能超过 255 位")
        String description
) {
}
