package com.yunshu.zhixue.modules.subject.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

public record SortRequest(
        @NotNull(message = "缺少排序目标")
        @Positive(message = "排序目标不正确")
        Long id,

        @NotBlank(message = "缺少移动方向")
        @Pattern(regexp = "up|down", message = "移动方向只能为 up 或 down")
        String move
) {
}
