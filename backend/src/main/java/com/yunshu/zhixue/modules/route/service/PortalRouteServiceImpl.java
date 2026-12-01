package com.yunshu.zhixue.modules.route.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.util.ShanghaiTime;
import com.yunshu.zhixue.modules.course.entity.Course;
import com.yunshu.zhixue.modules.course.mapper.CourseMapper;
import com.yunshu.zhixue.modules.route.dto.PortalRouteBrief;
import com.yunshu.zhixue.modules.route.dto.PortalRouteCourseItem;
import com.yunshu.zhixue.modules.route.dto.PortalRouteDetailResponse;
import com.yunshu.zhixue.modules.route.dto.PortalRouteProgressResponse;
import com.yunshu.zhixue.modules.route.dto.PortalRouteSubjectItem;
import com.yunshu.zhixue.modules.route.dto.RouteCompletionRow;
import com.yunshu.zhixue.modules.route.entity.LearningRoute;
import com.yunshu.zhixue.modules.route.entity.RouteCourse;
import com.yunshu.zhixue.modules.route.entity.RouteCourseCompletion;
import com.yunshu.zhixue.modules.route.mapper.LearningRouteMapper;
import com.yunshu.zhixue.modules.route.mapper.RouteCourseCompletionMapper;
import com.yunshu.zhixue.modules.route.mapper.RouteCourseMapper;
import com.yunshu.zhixue.modules.subject.dto.SubjectCard;
import com.yunshu.zhixue.modules.subject.service.SubjectDirectoryService;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 学员端学习路线实现（D4-24 R1~R4）：
 * 学科 → 路线 → 课程 三级；全量返回、服务层聚合；完成记录单查询取数避免 N+1。
 */
@Service
public class PortalRouteServiceImpl implements PortalRouteService {

    private final LearningRouteMapper learningRouteMapper;
    private final RouteCourseMapper routeCourseMapper;
    private final RouteCourseCompletionMapper completionMapper;
    private final CourseMapper courseMapper;
    private final SubjectDirectoryService subjectDirectoryService;

    public PortalRouteServiceImpl(LearningRouteMapper learningRouteMapper,
                                  RouteCourseMapper routeCourseMapper,
                                  RouteCourseCompletionMapper completionMapper,
                                  CourseMapper courseMapper,
                                  SubjectDirectoryService subjectDirectoryService) {
        this.learningRouteMapper = learningRouteMapper;
        this.routeCourseMapper = routeCourseMapper;
        this.completionMapper = completionMapper;
        this.courseMapper = courseMapper;
        this.subjectDirectoryService = subjectDirectoryService;
    }

    @Override
    public List<PortalRouteSubjectItem> listSubjects(long studentId) {
        List<SubjectCard> subjects = subjectDirectoryService.listCards();
        // 只含启用路线（status=1；delete_flag 由逻辑删除过滤）
        List<LearningRoute> routes = learningRouteMapper.selectList(
                Wrappers.<LearningRoute>lambdaQuery().eq(LearningRoute::getStatus, 1));

        Map<Long, List<RouteCourse>> coursesByRoute = loadRouteCoursesByRoute(routes);
        Map<Long, Course> courseById = loadCourses(coursesByRoute);
        Map<Long, LocalDateTime> completedAtByRouteCourse = loadCompletions(studentId);

        Map<Long, List<LearningRoute>> routesBySubject = routes.stream()
                .collect(Collectors.groupingBy(LearningRoute::getSubjectId));

        List<PortalRouteSubjectItem> result = new ArrayList<>(subjects.size());
        for (SubjectCard subject : subjects) {
            List<LearningRoute> subjectRoutes = routesBySubject.getOrDefault(subject.id(), List.of());

            // 路线级统计与摘要
            List<PortalRouteBrief> briefs = new ArrayList<>(subjectRoutes.size());
            Set<Long> subjectCourseIds = new LinkedHashSet<>();
            Set<Long> subjectCompletedCourseIds = new HashSet<>();
            for (LearningRoute route : subjectRoutes) {
                List<RouteCourse> validLinks = validLinks(coursesByRoute.get(route.getId()), courseById);
                long completed = validLinks.stream()
                        .filter(link -> completedAtByRouteCourse.containsKey(link.getId()))
                        .count();
                LocalDateTime lastCompletedAt = validLinks.stream()
                        .map(link -> completedAtByRouteCourse.get(link.getId()))
                        .filter(java.util.Objects::nonNull)
                        .max(LocalDateTime::compareTo)
                        .orElse(null);

                Set<Long> routeCourseIds = validLinks.stream()
                        .map(RouteCourse::getCourseId)
                        .collect(Collectors.toCollection(LinkedHashSet::new));
                subjectCourseIds.addAll(routeCourseIds);
                validLinks.stream()
                        .filter(link -> completedAtByRouteCourse.containsKey(link.getId()))
                        .map(RouteCourse::getCourseId)
                        .forEach(subjectCompletedCourseIds::add);

                briefs.add(new PortalRouteBrief(
                        route.getId(),
                        route.getName(),
                        route.getTargetEducation(),
                        route.getDescription(),
                        routeCourseIds.size(),
                        (int) completed,
                        percent(completed, routeCourseIds.size()),
                        lastCompletedAt
                ));
            }
            // 智能默认：最近学习优先（lastCompletedAt 倒序，null 视为最早），id 升序兜底
            briefs.sort(Comparator
                    .comparing(PortalRouteBrief::lastCompletedAt,
                            Comparator.nullsLast(Comparator.reverseOrder()))
                    .thenComparing(PortalRouteBrief::id));

            int subjectCourseCount = subjectCourseIds.size();
            int subjectCompletedCount = (int) subjectCourseIds.stream()
                    .filter(subjectCompletedCourseIds::contains)
                    .count();

            result.add(new PortalRouteSubjectItem(
                    subject.id(),
                    subject.name(),
                    subject.icon(),
                    subjectRoutes.size(),
                    subjectCourseCount,
                    subjectCompletedCount,
                    percent(subjectCompletedCount, subjectCourseCount),
                    briefs
            ));
        }
        return result;
    }

    @Override
    public PortalRouteDetailResponse getRouteDetail(long studentId, long routeId) {
        LearningRoute route = learningRouteMapper.selectById(routeId);
        // 已软删除由逻辑删除过滤（返回 null）；未启用按不存在处理（10003）
        if (route == null || !Integer.valueOf(1).equals(route.getStatus())) {
            throw new BizException(ErrorCode.NOT_FOUND, "学习路线不存在或已下线");
        }

        Map<Long, List<RouteCourse>> coursesByRoute = loadRouteCoursesByRoute(List.of(route));
        Map<Long, Course> courseById = loadCourses(coursesByRoute);
        Map<Long, LocalDateTime> completedAtByRouteCourse = loadCompletions(studentId);

        // Stream.toList() 不可变，复制为可变列表后再排序
        List<RouteCourse> validLinks = new ArrayList<>(validLinks(coursesByRoute.get(route.getId()), courseById));
        validLinks.sort(Comparator.comparing(RouteCourse::getSortOrder)
                .thenComparing(RouteCourse::getId));

        List<PortalRouteCourseItem> items = validLinks.stream().map(link -> {
            Course course = courseById.get(link.getCourseId());
            return new PortalRouteCourseItem(
                    link.getId(),
                    course.getId(),
                    course.getName(),
                    course.getBvid(),
                    course.getDurationMinutes(),
                    course.getSource(),
                    course.getCoverUrl(),
                    completedAtByRouteCourse.containsKey(link.getId()),
                    link.getSortOrder()
            );
        }).toList();

        return new PortalRouteDetailResponse(
                route.getId(),
                route.getName(),
                route.getSubjectId(),
                route.getTargetEducation(),
                route.getDescription(),
                items
        );
    }

    @Override
    public PortalRouteProgressResponse markCourseComplete(long studentId, long routeCourseId, Long courseId) {
        RouteCourse link = routeCourseMapper.selectById(routeCourseId);
        if (link == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "路线课程不存在或已删除");
        }
        if (courseId == null || !courseId.equals(link.getCourseId())) {
            throw new BizException(ErrorCode.CONFLICT, "课程不属于该路线");
        }
        LearningRoute route = learningRouteMapper.selectById(link.getRouteId());
        if (route == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "学习路线不存在或已删除");
        }
        if (!Integer.valueOf(1).equals(route.getStatus())) {
            throw new BizException(ErrorCode.CONFLICT, "学习路线未启用");
        }

        // 幂等：已有完成记录时直接返回，不重复插入、不改 completed_at（uk_route_course_completion 兜底）
        RouteCourseCompletion completion = new RouteCourseCompletion();
        completion.setStudentId(studentId);
        completion.setRouteCourseId(routeCourseId);
        completion.setCompletedAt(ShanghaiTime.nowUtc());
        try {
            completionMapper.insert(completion);
        } catch (DuplicateKeyException ex) {
            // 重复标记：视为已完成
        }

        // 返回该路线最新进度（供前端同步刷新路线 Tab 与路线头部）
        Map<Long, List<RouteCourse>> coursesByRoute = loadRouteCoursesByRoute(List.of(route));
        Map<Long, Course> courseById = loadCourses(coursesByRoute);
        Map<Long, LocalDateTime> completedAtByRouteCourse = loadCompletions(studentId);

        List<RouteCourse> validLinks = validLinks(coursesByRoute.get(route.getId()), courseById);
        long completed = validLinks.stream()
                .filter(l -> completedAtByRouteCourse.containsKey(l.getId()))
                .count();
        return new PortalRouteProgressResponse(
                validLinks.size(),
                (int) completed,
                percent(completed, validLinks.size())
        );
    }

    // ===== 内部取数（批量，避免 N+1） =====

    private Map<Long, List<RouteCourse>> loadRouteCoursesByRoute(List<LearningRoute> routes) {
        if (routes.isEmpty()) {
            return Map.of();
        }
        List<Long> routeIds = routes.stream().map(LearningRoute::getId).toList();
        return routeCourseMapper.selectList(Wrappers.<RouteCourse>lambdaQuery()
                        .in(RouteCourse::getRouteId, routeIds))
                .stream()
                .collect(Collectors.groupingBy(RouteCourse::getRouteId));
    }

    private Map<Long, Course> loadCourses(Map<Long, List<RouteCourse>> coursesByRoute) {
        Set<Long> courseIds = coursesByRoute.values().stream()
                .flatMap(List::stream)
                .map(RouteCourse::getCourseId)
                .collect(Collectors.toSet());
        if (courseIds.isEmpty()) {
            return Map.of();
        }
        return courseMapper.selectBatchIds(courseIds).stream()
                .collect(Collectors.toMap(Course::getId, Function.identity()));
    }

    private Map<Long, LocalDateTime> loadCompletions(long studentId) {
        Map<Long, LocalDateTime> map = new HashMap<>();
        for (RouteCompletionRow row : completionMapper.listByStudent(studentId)) {
            map.put(row.getRouteCourseId(), row.getCompletedAt());
        }
        return map;
    }

    /** 过滤掉课程已不存在的关联行（管理端有删除保护，正常不会出现）；返回可变列表。 */
    private static List<RouteCourse> validLinks(List<RouteCourse> links, Map<Long, Course> courseById) {
        if (links == null) {
            return new ArrayList<>();
        }
        return links.stream()
                .filter(link -> courseById.containsKey(link.getCourseId()))
                .collect(Collectors.toCollection(ArrayList::new));
    }

    private static int percent(long completed, int total) {
        return total == 0 ? 0 : (int) Math.round(completed * 100.0 / total);
    }
}
