package com.yunshu.zhixue.modules.course.dto;

import jakarta.validation.constraints.NotBlank;

public record CourseImportConfirmRequest(
        @NotBlank(message = "缺少导入预览 token")
        String token
) {
}
