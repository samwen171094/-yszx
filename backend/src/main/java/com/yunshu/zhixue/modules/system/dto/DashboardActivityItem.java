package com.yunshu.zhixue.modules.system.dto;

/**
 * 最近活动项（A-D04，来自 operation_log：用户 / 操作 / 详情 / 时间）。
 */
public record DashboardActivityItem(String username, String action, String detail, String time) {
}
