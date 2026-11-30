package com.yunshu.zhixue.modules.system.dto;

/**
 * 操作日志筛选条件。
 */
public record LogQuery(
        String keyword,
        String operationType,
        String startDate,
        String endDate,
        int page,
        int pageSize
) {
}
