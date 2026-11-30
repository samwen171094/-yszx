package com.yunshu.zhixue.modules.system.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 批量启用/禁用。
 */
public record BatchStatusRequest(
        @NotEmpty(message = "请选择用户")
        @Size(max = 100, message = "单次最多操作 100 个用户")
        List<@NotNull(message = "用户 ID 不能为空") @Positive(message = "用户 ID 不正确") Long> ids,

        @NotNull(message = "请选择状态")
        @Min(value = 0, message = "状态取值不正确")
        @Max(value = 1, message = "状态取值不正确")
        Integer status
) {
}
