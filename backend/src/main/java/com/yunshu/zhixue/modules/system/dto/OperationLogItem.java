package com.yunshu.zhixue.modules.system.dto;

import java.time.LocalDateTime;

public record OperationLogItem(
        Long id,
        Long userId,
        String username,
        String action,
        String targetType,
        String targetName,
        String ip,
        LocalDateTime createdAt
) {
}
