package com.yunshu.zhixue.modules.route.service;

import java.util.Collection;

public interface RouteStatsService {

    long countBySubject(long subjectId);

    /** 给定课程中被学习路线引用的去重课程数。 */
    long countReferencedCourses(Collection<Long> courseIds);

    /** 给定课程被多少条学习路线引用。 */
    long countReferencingRoutes(Collection<Long> courseIds);

    /** 学员已学课程数（A-U06 courseCount，route_course_completion 计数）。 */
    long countCompletedCourses(long studentId);
}
