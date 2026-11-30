package com.yunshu.zhixue.modules.student.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

/** 批量启用/禁用（A-U03）：ids 最多 100 个。 */
public record StudentBatchStatusRequest(
        @NotEmpty(message = "请选择学员")
        @Size(max = 100, message = "单次最多操作 100 个学员")
        List<@Positive(message = "学员不正确") Long> ids,

        @NotNull(message = "状态不能为空")
        @Min(value = 0, message = "状态取值不正确")
        @Max(value = 1, message = "状态取值不正确")
        Integer status
) {
}
