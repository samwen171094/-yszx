package com.yunshu.zhixue.modules.course.dto;

import java.util.List;

/**
 * 预览阶段暂存在 Redis 的导入数据（TTL 30min）。
 */
public record CourseImportPayload(
        String fileName,
        List<CourseImportRow> rows
) {
    public record CourseImportRow(
            int row,
            String name,
            String coverUrl,
            Integer durationMinutes,
            Integer source,
            String link,
            String bvid,
            Long subjectId,
            List<Long> subjectIds,
            List<String> warnings
    ) {
    }
}
