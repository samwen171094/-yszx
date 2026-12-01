package com.yunshu.zhixue.modules.system.service;

import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.system.dto.DashboardActivityItem;
import com.yunshu.zhixue.modules.system.dto.DashboardDistributionItem;
import com.yunshu.zhixue.modules.system.dto.DashboardGrowthPoint;
import com.yunshu.zhixue.modules.system.dto.DashboardOverviewResponse;

import java.util.List;

/**
 * 数据看板（04 §5.2 A-D01 ~ A-D04，dashboard:view）。
 */
public interface DashboardService {

    /** A-D01 统计卡 4 + 环比趋势（热点缓存 5min）。 */
    DashboardOverviewResponse overview();

    /** A-D02 用户增长曲线（range = 7 / 30 / 90 天，日粒度）。 */
    List<DashboardGrowthPoint> userGrowth(int range);

    /** A-D03 题目学科分布。 */
    List<DashboardDistributionItem> questionDistribution();

    /** A-D04 最近活动（operation_log，不缓存）。 */
    PageResult<DashboardActivityItem> recentActivities(int page, int pageSize);
}
