package com.yunshu.zhixue.modules.system.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 批量删除。
 */
public record BatchIdsRequest(
        @NotEmpty(message = "请选择用户")
        @Size(max = 100, message = "单次最多操作 100 个用户")
        List<@NotNull(message = "用户 ID 不能为空") @Positive(message = "用户 ID 不正确") Long> ids
) {
}
