package com.yunshu.zhixue.modules.system.dto;

import java.time.LocalDateTime;

public record OperationLogBrief(
        Long id,
        String action,
        String targetType,
        String targetName,
        LocalDateTime createdAt
) {
}
