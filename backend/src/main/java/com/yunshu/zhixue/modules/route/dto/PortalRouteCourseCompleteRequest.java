package com.yunshu.zhixue.modules.route.dto;

import jakarta.validation.constraints.NotNull;

/**
 * 标记课程完成入参（P-R03）。
 *
 * @param courseId 课程 ID（与路线课程记录比对，防误标）
 */
public record PortalRouteCourseCompleteRequest(
        @NotNull(message = "请选择课程")
        Long courseId
) {
}
