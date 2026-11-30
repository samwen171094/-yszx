package com.yunshu.zhixue.modules.route.service;

import com.yunshu.zhixue.modules.route.mapper.RouteStatsMapper;
import org.springframework.stereotype.Service;

import java.util.Collection;

@Service
public class RouteStatsServiceImpl implements RouteStatsService {

    private final RouteStatsMapper routeStatsMapper;

    public RouteStatsServiceImpl(RouteStatsMapper routeStatsMapper) {
        this.routeStatsMapper = routeStatsMapper;
    }

    @Override
    public long countBySubject(long subjectId) {
        return routeStatsMapper.countBySubject(subjectId);
    }

    @Override
    public long countReferencedCourses(Collection<Long> courseIds) {
        if (courseIds == null || courseIds.isEmpty()) {
            return 0;
        }
        return routeStatsMapper.countReferencedCourses(courseIds);
    }

    @Override
    public long countReferencingRoutes(Collection<Long> courseIds) {
        if (courseIds == null || courseIds.isEmpty()) {
            return 0;
        }
        return routeStatsMapper.countReferencingRoutes(courseIds);
    }

    @Override
    public long countCompletedCourses(long studentId) {
        return routeStatsMapper.countCompletedCourses(studentId);
    }
}
