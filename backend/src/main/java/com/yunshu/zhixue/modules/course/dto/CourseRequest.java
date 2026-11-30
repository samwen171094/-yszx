package com.yunshu.zhixue.modules.course.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CourseRequest(
        @NotBlank(message = "请输入课程名称")
        @Size(max = 100, message = "课程名称不能超过 100 位")
        String name,

        @Size(max = 500, message = "封面地址不能超过 500 位")
        String coverUrl,

        @NotNull(message = "请输入课程时长")
        @Min(value = 0, message = "课程时长不能小于 0")
        Integer durationMinutes,

        @NotNull(message = "请选择来源")
        @Min(value = 1, message = "来源取值不正确")
        @Max(value = 2, message = "来源取值不正确")
        Integer source,

        @Size(max = 500, message = "课程链接不能超过 500 位")
        String link,

        @Size(max = 20, message = "BV号不能超过 20 位")
        String bvid,

        @Positive(message = "主学科不正确")
        Long subjectId,

        List<@Positive(message = "关联学科不正确") Long> subjectIds
) {
}
