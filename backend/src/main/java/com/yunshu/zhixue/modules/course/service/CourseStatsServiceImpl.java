package com.yunshu.zhixue.modules.course.service;

import com.yunshu.zhixue.modules.course.mapper.CourseStatsMapper;
import org.springframework.stereotype.Service;

@Service
public class CourseStatsServiceImpl implements CourseStatsService {

    private final CourseStatsMapper courseStatsMapper;

    public CourseStatsServiceImpl(CourseStatsMapper courseStatsMapper) {
        this.courseStatsMapper = courseStatsMapper;
    }

    @Override
    public long countBySubject(long subjectId) {
        return courseStatsMapper.countBySubject(subjectId);
    }
}
