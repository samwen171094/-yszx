package com.yunshu.zhixue.modules.student.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

/** 批量删除（A-U05）：ids 最多 100 个。 */
public record StudentBatchIdsRequest(
        @NotEmpty(message = "请选择学员")
        @Size(max = 100, message = "单次最多操作 100 个学员")
        List<@Positive(message = "学员不正确") Long> ids
) {
}
