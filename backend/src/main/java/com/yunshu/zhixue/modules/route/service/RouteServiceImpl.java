package com.yunshu.zhixue.modules.route.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.util.ShanghaiTime;
import com.yunshu.zhixue.modules.course.entity.Course;
import com.yunshu.zhixue.modules.course.entity.CourseSubject;
import com.yunshu.zhixue.modules.course.mapper.CourseMapper;
import com.yunshu.zhixue.modules.course.mapper.CourseSubjectMapper;
import com.yunshu.zhixue.modules.route.dto.RouteCourseCandidateGroup;
import com.yunshu.zhixue.modules.route.dto.RouteCourseCandidateItem;
import com.yunshu.zhixue.modules.route.dto.RouteCourseCandidatesResponse;
import com.yunshu.zhixue.modules.route.dto.RouteCourseDetailItem;
import com.yunshu.zhixue.modules.route.dto.RouteCoursePreviewItem;
import com.yunshu.zhixue.modules.route.dto.RouteCoursesAddRequest;
import com.yunshu.zhixue.modules.route.dto.RouteCoursesAddResponse;
import com.yunshu.zhixue.modules.route.dto.RouteCoursesSortRequest;
import com.yunshu.zhixue.modules.route.dto.RouteCreateResponse;
import com.yunshu.zhixue.modules.route.dto.RouteDetailResponse;
import com.yunshu.zhixue.modules.route.dto.RouteListItem;
import com.yunshu.zhixue.modules.route.dto.RouteRequest;
import com.yunshu.zhixue.modules.route.dto.RouteStatusRequest;
import com.yunshu.zhixue.modules.route.entity.LearningRoute;
import com.yunshu.zhixue.modules.route.entity.RouteCourse;
import com.yunshu.zhixue.modules.route.mapper.LearningRouteMapper;
import com.yunshu.zhixue.modules.route.mapper.RouteCourseMapper;
import com.yunshu.zhixue.modules.subject.dto.SubjectCard;
import com.yunshu.zhixue.modules.subject.dto.SubjectOption;
import com.yunshu.zhixue.modules.subject.service.SubjectDirectoryService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
public class RouteServiceImpl implements RouteService {

    private static final String STATUS_ENABLED_LABEL = "启用";
    private static final String STATUS_DISABLED_LABEL = "禁用";
    private static final String OTHER_SUBJECT_NAME = "其他学科";
    private static final int COURSE_PREVIEW_LIMIT = 4;

    private final LearningRouteMapper learningRouteMapper;
    private final RouteCourseMapper routeCourseMapper;
    private final CourseMapper courseMapper;
    private final CourseSubjectMapper courseSubjectMapper;
    private final SubjectDirectoryService subjectDirectoryService;

    public RouteServiceImpl(LearningRouteMapper learningRouteMapper,
                            RouteCourseMapper routeCourseMapper,
                            CourseMapper courseMapper,
                            CourseSubjectMapper courseSubjectMapper,
                            SubjectDirectoryService subjectDirectoryService) {
        this.learningRouteMapper = learningRouteMapper;
        this.routeCourseMapper = routeCourseMapper;
        this.courseMapper = courseMapper;
        this.courseSubjectMapper = courseSubjectMapper;
        this.subjectDirectoryService = subjectDirectoryService;
    }

    @Override
    public List<RouteListItem> list() {
        List<LearningRoute> routes = learningRouteMapper.selectList(
                Wrappers.<LearningRoute>lambdaQuery().orderByDesc(LearningRoute::getId));
        if (routes.isEmpty()) {
            return List.of();
        }
        List<Long> routeIds = routes.stream().map(LearningRoute::getId).toList();
        Map<Long, List<RouteCourse>> coursesByRoute = loadActiveRouteCourses(routeIds);
        Map<Long, Course> courseMap = loadCourseMap(collectCourseIds(coursesByRoute));
        Map<Long, SubjectCard> subjectMap = subjectCardMap();

        List<RouteListItem> items = new ArrayList<>(routes.size());
        for (LearningRoute route : routes) {
            RouteAggregation agg = aggregate(coursesByRoute.getOrDefault(route.getId(), List.of()), courseMap);
            items.add(new RouteListItem(
                    route.getId(),
                    route.getName(),
                    route.getIcon(),
                    route.getSubjectId(),
                    subjectName(subjectMap, route.getSubjectId()),
                    subjectIcon(subjectMap, route.getSubjectId()),
                    route.getTargetEducation(),
                    route.getDescription(),
                    route.getStatus(),
                    statusLabel(route.getStatus()),
                    agg.courseCount(),
                    agg.totalDurationMinutes(),
                    agg.coursePreview()
            ));
        }
        return items;
    }

    @Override
    @Transactional
    public RouteCreateResponse create(RouteRequest request) {
        ensureSubjectExists(request.subjectId());
        LearningRoute route = new LearningRoute();
        route.setName(request.name().trim());
        route.setSubjectId(request.subjectId());
        route.setTargetEducation(trimToNull(request.targetEducation()));
        route.setIcon(trimToNull(request.icon()));
        route.setDescription(trimToNull(request.description()));
        route.setStatus(request.status() != null ? request.status() : 1);
        route.setDeleteFlag(0);
        learningRouteMapper.insert(route);
        return new RouteCreateResponse(route.getId());
    }

    @Override
    @Transactional
    public void update(long id, RouteRequest request) {
        LearningRoute existing = requireRoute(id);
        ensureSubjectExists(request.subjectId());
        learningRouteMapper.update(null, Wrappers.<LearningRoute>lambdaUpdate()
                .eq(LearningRoute::getId, id)
                .set(LearningRoute::getName, request.name().trim())
                .set(LearningRoute::getSubjectId, request.subjectId())
                .set(LearningRoute::getTargetEducation, trimToNull(request.targetEducation()))
                .set(LearningRoute::getIcon, trimToNull(request.icon()))
                .set(LearningRoute::getDescription, trimToNull(request.description()))
                .set(LearningRoute::getStatus, request.status() != null ? request.status() : existing.getStatus())
                .set(LearningRoute::getUpdatedAt, ShanghaiTime.nowUtc()));
    }

    @Override
    @Transactional
    public void updateStatus(long id, RouteStatusRequest request) {
        requireRoute(id);
        learningRouteMapper.update(null, Wrappers.<LearningRoute>lambdaUpdate()
                .eq(LearningRoute::getId, id)
                .set(LearningRoute::getStatus, request.status())
                .set(LearningRoute::getUpdatedAt, ShanghaiTime.nowUtc()));
    }

    @Override
    @Transactional
    public void delete(long id) {
        requireRoute(id);
        // 级联逻辑删除路线课程（保留行、翻转 delete_flag，D4-12⑤）；学员完成记录不动
        routeCourseMapper.delete(Wrappers.<RouteCourse>lambdaQuery().eq(RouteCourse::getRouteId, id));
        learningRouteMapper.deleteById(id);
    }

    @Override
    public RouteDetailResponse detail(long id) {
        LearningRoute route = requireRoute(id);
        List<RouteCourse> relations = loadActiveRouteCourses(List.of(id)).getOrDefault(id, List.of());
        Map<Long, Course> courseMap = loadCourseMap(collectCourseIds(Map.of(id, relations)));
        Map<Long, SubjectCard> subjectMap = subjectCardMap();
        RouteAggregation agg = aggregate(relations, courseMap);

        List<RouteCourseDetailItem> courses = new ArrayList<>();
        for (RouteCourse relation : relations) {
            Course course = courseMap.get(relation.getCourseId());
            if (course == null) {
                continue;
            }
            courses.add(new RouteCourseDetailItem(
                    course.getId(), course.getName(), course.getBvid(), course.getDurationMinutes(), relation.getSortOrder()));
        }

        return new RouteDetailResponse(
                route.getId(),
                route.getName(),
                route.getIcon(),
                route.getSubjectId(),
                subjectName(subjectMap, route.getSubjectId()),
                subjectIcon(subjectMap, route.getSubjectId()),
                route.getTargetEducation(),
                route.getDescription(),
                route.getStatus(),
                statusLabel(route.getStatus()),
                agg.courseCount(),
                agg.totalDurationMinutes(),
                agg.coursePreview(),
                courses
        );
    }

    @Override
    @Transactional
    public RouteCoursesAddResponse addCourses(long id, RouteCoursesAddRequest request) {
        requireRoute(id);
        LinkedHashSet<Long> requested = new LinkedHashSet<>(request.courseIds());
        List<Course> courses = courseMapper.selectList(
                Wrappers.<Course>lambdaQuery().in(Course::getId, requested));
        if (courses.size() != requested.size()) {
            throw new BizException(ErrorCode.NOT_FOUND, "课程不存在或已删除");
        }

        Map<Long, RouteCourse> existingByCourse = new HashMap<>();
        for (RouteCourse relation : routeCourseMapper.selectAllIncludingDeleted(id)) {
            existingByCourse.put(relation.getCourseId(), relation);
        }

        LocalDateTime now = ShanghaiTime.nowUtc();
        Integer maxSort = routeCourseMapper.selectMaxSortOrder(id);
        int nextSort = (maxSort == null ? 0 : maxSort) + 1;
        int addedCount = 0;
        int skippedCount = 0;
        for (Long courseId : requested) {
            RouteCourse existing = existingByCourse.get(courseId);
            if (existing != null && Integer.valueOf(0).equals(existing.getDeleteFlag())) {
                skippedCount++;
                continue;
            }
            if (existing != null) {
                // 曾移除的关联行按 delete_flag 翻转复活，避免撞 uk_route_course
                routeCourseMapper.updateDeleteFlag(existing.getId(), 0, now);
                routeCourseMapper.updateSortOrder(existing.getId(), nextSort++, now);
            } else {
                RouteCourse relation = new RouteCourse();
                relation.setRouteId(id);
                relation.setCourseId(courseId);
                relation.setSortOrder(nextSort++);
                relation.setDeleteFlag(0);
                routeCourseMapper.insert(relation);
            }
            addedCount++;
        }
        return new RouteCoursesAddResponse(addedCount, skippedCount);
    }

    @Override
    @Transactional
    public void removeCourse(long id, long courseId) {
        requireRoute(id);
        for (RouteCourse relation : routeCourseMapper.selectAllIncludingDeleted(id)) {
            if (relation.getCourseId() == courseId) {
                if (!Integer.valueOf(0).equals(relation.getDeleteFlag())) {
                    break;
                }
                // 移除后 sort_order 不重排（A-R08）
                routeCourseMapper.updateDeleteFlag(relation.getId(), 1, ShanghaiTime.nowUtc());
                return;
            }
        }
        throw new BizException(ErrorCode.NOT_FOUND, "课程不在该路线中");
    }

    @Override
    @Transactional
    public void sortCourses(long id, RouteCoursesSortRequest request) {
        requireRoute(id);
        LinkedHashSet<Long> requested = new LinkedHashSet<>(request.courseIds());
        if (requested.size() != request.courseIds().size()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "排序列表存在重复课程");
        }
        Map<Long, RouteCourse> activeByCourse = new LinkedHashMap<>();
        for (RouteCourse relation : routeCourseMapper.selectList(Wrappers.<RouteCourse>lambdaQuery()
                .eq(RouteCourse::getRouteId, id)
                .orderByAsc(RouteCourse::getSortOrder)
                .orderByAsc(RouteCourse::getCourseId))) {
            activeByCourse.put(relation.getCourseId(), relation);
        }
        // 必须与库中生效课程集合完全一致，避免前端在脏数据上静默错排
        if (requested.size() != activeByCourse.size() || !requested.containsAll(activeByCourse.keySet())) {
            throw new BizException(ErrorCode.PARAM_INVALID, "排序列表与路线当前课程不一致，请刷新后重试");
        }
        LocalDateTime now = ShanghaiTime.nowUtc();
        int order = 1;
        for (Long courseId : requested) {
            routeCourseMapper.updateSortOrder(activeByCourse.get(courseId).getId(), order++, now);
        }
    }

    @Override
    public List<SubjectOption> subjectOptions() {
        return subjectDirectoryService.listOptions();
    }

    @Override
    public RouteCourseCandidatesResponse courseCandidates(long id, String keyword) {
        LearningRoute route = requireRoute(id);
        Map<Long, SubjectCard> subjectMap = subjectCardMap();

        List<Course> allCourses = courseMapper.selectList(courseQuery(keyword));
        // 本学科课程 = 宽口径命中路线学科（主学科或 course_subject 关联）
        Set<Long> linkedCourseIds = new HashSet<>();
        for (CourseSubject relation : courseSubjectMapper.selectList(Wrappers.<CourseSubject>lambdaQuery()
                .eq(CourseSubject::getSubjectId, route.getSubjectId()))) {
            linkedCourseIds.add(relation.getCourseId());
        }
        Set<Long> addedCourseIds = new HashSet<>();
        for (RouteCourse relation : routeCourseMapper.selectList(Wrappers.<RouteCourse>lambdaQuery()
                .eq(RouteCourse::getRouteId, id))) {
            addedCourseIds.add(relation.getCourseId());
        }

        List<RouteCourseCandidateItem> mainCourses = new ArrayList<>();
        Map<Long, List<RouteCourseCandidateItem>> otherGroups = new LinkedHashMap<>();
        List<RouteCourseCandidateItem> nullSubjectGroup = new ArrayList<>();
        for (Course course : allCourses) {
            RouteCourseCandidateItem item = toCandidateItem(course, addedCourseIds);
            boolean main = Objects.equals(course.getSubjectId(), route.getSubjectId())
                    || linkedCourseIds.contains(course.getId());
            if (main) {
                mainCourses.add(item);
            } else if (course.getSubjectId() == null) {
                nullSubjectGroup.add(item);
            } else {
                otherGroups.computeIfAbsent(course.getSubjectId(), key -> new ArrayList<>()).add(item);
            }
        }

        List<RouteCourseCandidateGroup> groups = new ArrayList<>();
        groups.add(new RouteCourseCandidateGroup(
                route.getSubjectId(),
                subjectName(subjectMap, route.getSubjectId()),
                true,
                mainCourses));
        // 其他学科课程按主学科归组，顺序对齐学科字典，主学科为空的兜底组置后
        Map<Long, Integer> subjectOrderMap = subjectOrderMap();
        otherGroups.entrySet().stream()
                .sorted(Comparator.comparingInt(entry -> subjectOrderMap.getOrDefault(entry.getKey(), Integer.MAX_VALUE)))
                .forEach(entry -> groups.add(new RouteCourseCandidateGroup(
                        entry.getKey(),
                        subjectName(subjectMap, entry.getKey()),
                        false,
                        entry.getValue())));
        if (!nullSubjectGroup.isEmpty()) {
            groups.add(new RouteCourseCandidateGroup(null, OTHER_SUBJECT_NAME, false, nullSubjectGroup));
        }
        return new RouteCourseCandidatesResponse(id, groups);
    }

    @Override
    public List<RouteCoursePreviewItem> subjectCourses(long subjectId, String keyword) {
        ensureSubjectExists(subjectId);
        LambdaQueryWrapper<Course> wrapper = courseQuery(keyword);
        // 宽口径：主学科命中或 course_subject 关联（口径同 A-R11 本学科课程 / A-C02 学科筛选）
        wrapper.and(w -> w.eq(Course::getSubjectId, subjectId)
                .or().apply("EXISTS (SELECT 1 FROM course_subject cs "
                        + "WHERE cs.course_id = course.id AND cs.subject_id = {0} AND cs.delete_flag = 0)", subjectId));
        return courseMapper.selectList(wrapper).stream()
                .map(course -> new RouteCoursePreviewItem(
                        course.getId(), course.getName(), course.getBvid(), course.getDurationMinutes()))
                .toList();
    }

    private LambdaQueryWrapper<Course> courseQuery(String keyword) {
        LambdaQueryWrapper<Course> wrapper = Wrappers.lambdaQuery();
        String normalizedKeyword = trimToNull(keyword);
        if (normalizedKeyword != null) {
            wrapper.like(Course::getName, normalizedKeyword);
        }
        wrapper.last("ORDER BY (sort_order IS NULL) ASC, sort_order ASC, id DESC");
        return wrapper;
    }

    private RouteCourseCandidateItem toCandidateItem(Course course, Set<Long> addedCourseIds) {
        return new RouteCourseCandidateItem(
                course.getId(),
                course.getName(),
                course.getBvid(),
                course.getDurationMinutes(),
                addedCourseIds.contains(course.getId()));
    }

    /** 生效关联行按学习顺序（sort_order 升序、course_id 升序兜底）批量加载，避免 N+1。 */
    private Map<Long, List<RouteCourse>> loadActiveRouteCourses(List<Long> routeIds) {
        Map<Long, List<RouteCourse>> result = new HashMap<>();
        List<RouteCourse> relations = routeCourseMapper.selectList(Wrappers.<RouteCourse>lambdaQuery()
                .in(RouteCourse::getRouteId, routeIds)
                .orderByAsc(RouteCourse::getSortOrder)
                .orderByAsc(RouteCourse::getCourseId));
        for (RouteCourse relation : relations) {
            result.computeIfAbsent(relation.getRouteId(), key -> new ArrayList<>()).add(relation);
        }
        return result;
    }

    private Set<Long> collectCourseIds(Map<Long, List<RouteCourse>> coursesByRoute) {
        Set<Long> courseIds = new HashSet<>();
        for (List<RouteCourse> relations : coursesByRoute.values()) {
            for (RouteCourse relation : relations) {
                courseIds.add(relation.getCourseId());
            }
        }
        return courseIds;
    }

    /** 仅保留未删除课程，供计数与预览统计（口径同 A-R01「按未删除关联课程统计」）。 */
    private Map<Long, Course> loadCourseMap(Set<Long> courseIds) {
        if (courseIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, Course> result = new HashMap<>();
        for (Course course : courseMapper.selectList(Wrappers.<Course>lambdaQuery().in(Course::getId, courseIds))) {
            result.put(course.getId(), course);
        }
        return result;
    }

    private RouteAggregation aggregate(List<RouteCourse> relations, Map<Long, Course> courseMap) {
        List<RouteCoursePreviewItem> preview = new ArrayList<>();
        long count = 0;
        long totalMinutes = 0;
        for (RouteCourse relation : relations) {
            Course course = courseMap.get(relation.getCourseId());
            if (course == null) {
                continue;
            }
            count++;
            totalMinutes += course.getDurationMinutes() != null ? course.getDurationMinutes() : 0;
            if (preview.size() < COURSE_PREVIEW_LIMIT) {
                preview.add(new RouteCoursePreviewItem(
                        course.getId(), course.getName(), course.getBvid(), course.getDurationMinutes()));
            }
        }
        return new RouteAggregation(count, (int) totalMinutes, preview);
    }

    private Map<Long, SubjectCard> subjectCardMap() {
        Map<Long, SubjectCard> result = new HashMap<>();
        for (SubjectCard card : subjectDirectoryService.listCards()) {
            result.put(card.id(), card);
        }
        return result;
    }

    private String subjectName(Map<Long, SubjectCard> subjectMap, Long subjectId) {
        SubjectCard card = subjectMap.get(subjectId);
        return card != null ? card.name() : "未知学科";
    }

    private String subjectIcon(Map<Long, SubjectCard> subjectMap, Long subjectId) {
        SubjectCard card = subjectMap.get(subjectId);
        return card != null ? card.icon() : null;
    }

    /** 学科字典顺序（sort_order、id 升序）映射，供其他学科分组排序。 */
    private Map<Long, Integer> subjectOrderMap() {
        Map<Long, Integer> result = new HashMap<>();
        List<SubjectCard> cards = subjectDirectoryService.listCards();
        for (int i = 0; i < cards.size(); i++) {
            result.put(cards.get(i).id(), i);
        }
        return result;
    }

    private void ensureSubjectExists(Long subjectId) {
        if (subjectId == null || !subjectCardMap().containsKey(subjectId)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "关联学科不存在或已删除");
        }
    }

    private LearningRoute requireRoute(long id) {
        LearningRoute route = learningRouteMapper.selectById(id);
        if (route == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "学习路线不存在或已删除");
        }
        return route;
    }

    private String statusLabel(Integer status) {
        return Integer.valueOf(1).equals(status) ? STATUS_ENABLED_LABEL : STATUS_DISABLED_LABEL;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private record RouteAggregation(long courseCount, int totalDurationMinutes, List<RouteCoursePreviewItem> coursePreview) {
    }
}
