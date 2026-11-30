package com.yunshu.zhixue.modules.route.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 学习顺序全量重排（A-R09）：courseIds 为该路线当前课程的全量有序数组。
 */
public record RouteCoursesSortRequest(
        @NotEmpty(message = "排序课程列表不能为空")
        @Size(max = 500, message = "单次最多排序 500 门课程")
        List<@Positive(message = "课程不正确") Long> courseIds
) {
}
