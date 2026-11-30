package com.yunshu.zhixue.modules.route.dto;

/**
 * 批量添加课程结果（A-R07）：已在路线中的课程幂等跳过。
 */
public record RouteCoursesAddResponse(int addedCount, int skippedCount) {
}
