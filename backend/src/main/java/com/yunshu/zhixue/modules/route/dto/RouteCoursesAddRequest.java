package com.yunshu.zhixue.modules.route.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 从课程库批量添加课程（A-R07）。
 */
public record RouteCoursesAddRequest(
        @NotEmpty(message = "请选择要添加的课程")
        @Size(max = 500, message = "单次最多添加 500 门课程")
        List<@Positive(message = "课程不正确") Long> courseIds
) {
}
