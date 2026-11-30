package com.yunshu.zhixue.modules.course.service;

public interface CourseStatsService {

    /** 宽口径：主学科或 course_subject 关联该学科的去重课程数。 */
    long countBySubject(long subjectId);
}
