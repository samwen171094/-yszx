package com.yunshu.zhixue.modules.route.dto;

import java.util.List;

/**
 * 「从课程库添加」候选课程（A-R11）。
 */
public record RouteCourseCandidatesResponse(
        Long routeId,
        List<RouteCourseCandidateGroup> groups
) {
}
