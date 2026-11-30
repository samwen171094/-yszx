package com.yunshu.zhixue.modules.course.service;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.context.AnalysisContext;
import com.alibaba.excel.event.AnalysisEventListener;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yunshu.zhixue.common.constant.RedisKeys;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.exception.ImportValidationException;
import com.yunshu.zhixue.common.response.FileErrorItem;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.common.util.ShanghaiTime;
import com.yunshu.zhixue.modules.course.dto.CourseImportConfirmRequest;
import com.yunshu.zhixue.modules.course.dto.CourseImportConfirmResponse;
import com.yunshu.zhixue.modules.course.dto.CourseImportPayload;
import com.yunshu.zhixue.modules.course.dto.CourseImportPreviewResponse;
import com.yunshu.zhixue.modules.course.dto.CourseImportPreviewRow;
import com.yunshu.zhixue.modules.course.dto.CourseItem;
import com.yunshu.zhixue.modules.course.dto.CourseRequest;
import com.yunshu.zhixue.modules.course.dto.CourseStatsResponse;
import com.yunshu.zhixue.modules.course.entity.Course;
import com.yunshu.zhixue.modules.course.entity.CourseSubject;
import com.yunshu.zhixue.modules.course.mapper.CourseMapper;
import com.yunshu.zhixue.modules.course.mapper.CourseSubjectMapper;
import com.yunshu.zhixue.modules.route.service.RouteStatsService;
import com.yunshu.zhixue.modules.subject.dto.SubjectOption;
import com.yunshu.zhixue.modules.subject.service.SubjectDirectoryService;
import com.yunshu.zhixue.modules.system.service.OperationLogService;
import com.yunshu.zhixue.security.LoginUser;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
public class CourseServiceImpl implements CourseService {

    private static final Logger log = LoggerFactory.getLogger(CourseServiceImpl.class);
    private static final long MAX_IMPORT_SIZE = 5L * 1024 * 1024;
    private static final int MAX_IMPORT_ROWS = 2000;
    private static final int PREVIEW_ROW_LIMIT = 200;
    private static final Duration PREVIEW_TTL = Duration.ofMinutes(30);

    private static final String COL_NAME = "课程名称";
    private static final String COL_SUBJECTS = "所属学科";
    private static final String COL_SOURCE = "来源";
    private static final String COL_DURATION = "时长（分钟）";
    private static final String COL_BVID = "BV号";
    private static final String COL_COVER = "封面";
    private static final String COL_LINK = "播放链接";

    private final CourseMapper courseMapper;
    private final CourseSubjectMapper courseSubjectMapper;
    private final SubjectDirectoryService subjectDirectoryService;
    private final RouteStatsService routeStatsService;
    private final OperationLogService operationLogService;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public CourseServiceImpl(CourseMapper courseMapper,
                             CourseSubjectMapper courseSubjectMapper,
                             SubjectDirectoryService subjectDirectoryService,
                             RouteStatsService routeStatsService,
                             OperationLogService operationLogService,
                             StringRedisTemplate redisTemplate,
                             ObjectMapper objectMapper) {
        this.courseMapper = courseMapper;
        this.courseSubjectMapper = courseSubjectMapper;
        this.subjectDirectoryService = subjectDirectoryService;
        this.routeStatsService = routeStatsService;
        this.operationLogService = operationLogService;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public CourseStatsResponse stats() {
        long total = courseMapper.selectCount(null);
        long minutes = courseMapper.sumDurationMinutes();
        BigDecimal hours = BigDecimal.valueOf(minutes)
                .divide(BigDecimal.valueOf(60), 1, RoundingMode.HALF_UP);
        return new CourseStatsResponse(
                total,
                hours,
                courseMapper.countRelatedSubjects(),
                subjectDirectoryService.listOptions()
        );
    }

    @Override
    public PageResult<CourseItem> list(String keyword, Long subjectId, Integer source, int page, int pageSize) {
        int safePage = Math.max(page, 1);
        int safeSize = pageSize <= 0 ? 10 : Math.min(pageSize, 100);

        LambdaQueryWrapper<Course> wrapper = Wrappers.lambdaQuery();
        String normalizedKeyword = trimToNull(keyword);
        if (normalizedKeyword != null) {
            wrapper.like(Course::getName, normalizedKeyword);
        }
        if (subjectId != null) {
            if (subjectId == 0L) {
                wrapper.isNull(Course::getSubjectId);
            } else {
                wrapper.and(w -> w.eq(Course::getSubjectId, subjectId)
                        .or().apply("EXISTS (SELECT 1 FROM course_subject cs "
                                + "WHERE cs.course_id = course.id AND cs.subject_id = {0} AND cs.delete_flag = 0)", subjectId));
            }
        }
        if (source != null) {
            wrapper.eq(Course::getSource, source);
        }
        wrapper.last("ORDER BY (sort_order IS NULL) ASC, sort_order ASC, id DESC");

        Page<Course> result = courseMapper.selectPage(new Page<>(safePage, safeSize), wrapper);
        List<Long> courseIds = result.getRecords().stream().map(Course::getId).toList();
        Map<Long, List<Long>> extras = loadExtraSubjectIds(courseIds);
        Map<Long, String> subjectNames = subjectNameMap();

        return PageResult.of(result, course -> toItem(course, extras, subjectNames));
    }

    @Override
    @Transactional
    public void create(CourseRequest request) {
        SubjectSelection selection = normalizeSubjects(request.subjectId(), request.subjectIds());
        String bvid = trimToNull(request.bvid());
        ensureBvidAvailable(bvid, null);

        Course course = new Course();
        applyCourseFields(course, request, selection.primary(), bvid);
        course.setSortOrder(null);
        course.setDeleteFlag(0);
        try {
            courseMapper.insert(course);
        } catch (DataIntegrityViolationException ex) {
            throw new BizException(ErrorCode.ADMIN_NAME_EXISTS, "BV号已存在");
        }
        replaceCourseSubjects(course.getId(), selection.extras());
    }

    @Override
    @Transactional
    public void update(long id, CourseRequest request) {
        Course existing = requireCourse(id);
        List<Long> extrasInput = request.subjectIds() != null
                ? request.subjectIds()
                : loadExtraSubjectIds(id);
        SubjectSelection selection = normalizeSubjects(request.subjectId(), extrasInput);
        String bvid = trimToNull(request.bvid());
        ensureBvidAvailable(bvid, id);

        try {
            courseMapper.update(null, Wrappers.<Course>lambdaUpdate()
                    .eq(Course::getId, id)
                    .set(Course::getName, request.name().trim())
                    .set(Course::getCoverUrl, normalizeCoverUrl(trimToNull(request.coverUrl())))
                    .set(Course::getDurationMinutes, request.durationMinutes())
                    .set(Course::getSource, request.source())
                    .set(Course::getLink, trimToNull(request.link()))
                    .set(Course::getBvid, bvid)
                    .set(Course::getSubjectId, selection.primary())
                    .set(Course::getUpdatedAt, ShanghaiTime.nowUtc()));
        } catch (DataIntegrityViolationException ex) {
            throw new BizException(ErrorCode.ADMIN_NAME_EXISTS, "BV号已存在");
        }
        replaceCourseSubjects(id, selection.extras());
    }

    @Override
    @Transactional
    public void delete(long id) {
        requireCourse(id);
        long referencedRoutes = routeStatsService.countReferencingRoutes(List.of(id));
        if (referencedRoutes > 0) {
            throw new BizException(ErrorCode.CONTENT_IN_USE,
                    "该课程已被 " + referencedRoutes + " 条学习路线引用，无法删除");
        }
        replaceCourseSubjects(id, List.of());
        courseMapper.deleteById(id);
    }

    @Override
    public CourseImportPreviewResponse previewImport(MultipartFile file, LoginUser current) {
        ParsedExcel parsed = parseExcel(file);
        List<SubjectOption> subjects = subjectDirectoryService.listOptions();
        Map<String, Long> subjectIdByName = new HashMap<>();
        Map<Long, String> subjectNameById = new HashMap<>();
        for (SubjectOption subject : subjects) {
            subjectIdByName.put(subject.name(), subject.id());
            subjectNameById.put(subject.id(), subject.name());
        }

        Map<String, Course> existingByBvid = new HashMap<>();
        Map<String, Course> existingByNameSource = new HashMap<>();
        for (Course course : courseMapper.selectList(null)) {
            if (StringUtils.hasText(course.getBvid())) {
                existingByBvid.put(course.getBvid(), course);
            }
            existingByNameSource.put(nameSourceKey(course.getName(), course.getSource()), course);
        }

        List<FileErrorItem> rowErrors = new ArrayList<>();
        Map<String, ImportDraft> unique = new LinkedHashMap<>();

        for (RawRow rawRow : parsed.rows()) {
            Map<String, String> values = rawRow.values();
            String name = value(values, COL_NAME);
            String durationText = value(values, COL_DURATION);
            String cover = value(values, COL_COVER);
            String link = value(values, COL_LINK);
            String bvid = trimToNull(value(values, COL_BVID));

            boolean rowValid = true;
            if (!StringUtils.hasText(name)) {
                rowErrors.add(new FileErrorItem(rawRow.row(), COL_NAME, "课程名称不能为空"));
                rowValid = false;
            } else if (name.length() > 100) {
                rowErrors.add(new FileErrorItem(rawRow.row(), COL_NAME, "课程名称不能超过 100 位"));
                rowValid = false;
            }
            Integer durationMinutes = parseDuration(durationText);
            if (durationMinutes == null) {
                rowErrors.add(new FileErrorItem(rawRow.row(), COL_DURATION, "时长必须为非负整数分钟"));
                rowValid = false;
            }
            if (cover != null && cover.length() > 500) {
                rowErrors.add(new FileErrorItem(rawRow.row(), COL_COVER, "封面地址不能超过 500 位"));
                rowValid = false;
            }
            if (link != null && link.length() > 500) {
                rowErrors.add(new FileErrorItem(rawRow.row(), COL_LINK, "播放链接不能超过 500 位"));
                rowValid = false;
            }
            if (bvid != null && bvid.length() > 20) {
                rowErrors.add(new FileErrorItem(rawRow.row(), COL_BVID, "BV号不能超过 20 位"));
                rowValid = false;
            }
            if (!rowValid) {
                continue;
            }

            List<String> warnings = new ArrayList<>();
            List<Long> subjectIds = new ArrayList<>();
            String subjectText = value(values, COL_SUBJECTS);
            if (StringUtils.hasText(subjectText)) {
                for (String subjectName : splitSubjects(subjectText)) {
                    Long subjectId = subjectIdByName.get(subjectName);
                    if (subjectId == null) {
                        warnings.add("学科「" + subjectName + "」不存在，已忽略");
                    } else if (!subjectIds.contains(subjectId)) {
                        subjectIds.add(subjectId);
                    }
                }
            }
            int source = parseSource(value(values, COL_SOURCE), warnings);

            Long primary = subjectIds.isEmpty() ? null : subjectIds.get(0);
            List<Long> extras = subjectIds.size() <= 1
                    ? List.of()
                    : List.copyOf(subjectIds.subList(1, subjectIds.size()));

            String key = bvid != null
                    ? "bvid:" + bvid
                    : nameSourceKey(name, source);
            if (unique.containsKey(key)) {
                warnings.add("同一文件内课程重复，后行覆盖前行");
            }
            unique.put(key, new ImportDraft(
                    rawRow.row(),
                    name,
                    normalizeCoverUrl(trimToNull(cover)),
                    durationMinutes,
                    source,
                    trimToNull(link),
                    bvid,
                    primary,
                    extras,
                    subjectIds,
                    warnings,
                    key
            ));
        }

        if (!rowErrors.isEmpty()) {
            throw new ImportValidationException(rowErrors);
        }
        if (unique.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "Excel 中没有有效数据行");
        }

        int createCount = 0;
        int updateCount = 0;
        int warningCount = 0;
        List<CourseImportPreviewRow> previewRows = new ArrayList<>();
        Set<Long> referencedIds = new LinkedHashSet<>();

        for (ImportDraft draft : unique.values()) {
            Course existing = findExisting(draft, existingByBvid, existingByNameSource);
            String status;
            if (!draft.warnings().isEmpty()) {
                status = "警告";
                warningCount++;
            } else if (existing != null) {
                status = "覆盖更新";
                updateCount++;
            } else {
                status = "新增";
                createCount++;
            }
            if (existing != null) {
                referencedIds.add(existing.getId());
            }
            if (previewRows.size() < PREVIEW_ROW_LIMIT) {
                previewRows.add(new CourseImportPreviewRow(
                        draft.row(),
                        draft.name(),
                        status,
                        String.join("；", draft.warnings()),
                        draft.durationMinutes(),
                        draft.subjectIds().stream().map(subjectNameById::get).filter(Objects::nonNull).toList(),
                        draft.bvid(),
                        draft.source()
                ));
            }
        }

        String token = UUID.randomUUID().toString().replace("-", "");
        CourseImportPayload payload = new CourseImportPayload(
                parsed.fileName(),
                unique.values().stream().map(draft -> new CourseImportPayload.CourseImportRow(
                        draft.row(),
                        draft.name(),
                        draft.coverUrl(),
                        draft.durationMinutes(),
                        draft.source(),
                        draft.link(),
                        draft.bvid(),
                        draft.primary(),
                        draft.extras(),
                        draft.warnings()
                )).toList()
        );
        try {
            redisTemplate.opsForValue().set(
                    RedisKeys.courseImportPreview(current.getUserId(), token),
                    objectMapper.writeValueAsString(payload),
                    PREVIEW_TTL
            );
        } catch (JsonProcessingException ex) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "导入预览暂存失败");
        }

        return new CourseImportPreviewResponse(
                token,
                parsed.fileName(),
                unique.size(),
                createCount,
                updateCount,
                warningCount,
                routeStatsService.countReferencedCourses(referencedIds),
                routeStatsService.countReferencingRoutes(referencedIds),
                unique.size() > PREVIEW_ROW_LIMIT,
                previewRows
        );
    }

    @Override
    @Transactional
    public CourseImportConfirmResponse confirmImport(CourseImportConfirmRequest request,
                                                     LoginUser current,
                                                     String ip) {
        String key = RedisKeys.courseImportPreview(current.getUserId(), request.token());
        String json = redisTemplate.opsForValue().get(key);
        if (json == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "导入预览 token 已失效，请重新上传");
        }

        CourseImportPayload payload;
        try {
            payload = objectMapper.readValue(json, CourseImportPayload.class);
        } catch (JsonProcessingException ex) {
            throw new BizException(ErrorCode.NOT_FOUND, "导入预览 token 已失效，请重新上传");
        }
        if (payload.rows().isEmpty()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "预览数据为空，请重新上传");
        }

        Map<String, Course> existingByBvid = new HashMap<>();
        Map<String, Course> existingByNameSource = new HashMap<>();
        for (Course course : courseMapper.selectList(null)) {
            if (StringUtils.hasText(course.getBvid())) {
                existingByBvid.put(course.getBvid(), course);
            }
            existingByNameSource.put(nameSourceKey(course.getName(), course.getSource()), course);
        }

        int batchBase = courseMapper.maxSortOrder();
        int createCount = 0;
        int updateCount = 0;

        try {
            for (CourseImportPayload.CourseImportRow row : payload.rows()) {
                Course existing = findExisting(row, existingByBvid, existingByNameSource);
                int sortOrder = batchBase + row.row();
                if (existing != null) {
                    courseMapper.update(null, Wrappers.<Course>lambdaUpdate()
                            .eq(Course::getId, existing.getId())
                            .set(Course::getName, row.name())
                            .set(Course::getCoverUrl, row.coverUrl())
                            .set(Course::getDurationMinutes, row.durationMinutes())
                            .set(Course::getSource, row.source())
                            .set(Course::getLink, row.link())
                            .set(Course::getBvid, row.bvid())
                            .set(Course::getSubjectId, row.subjectId())
                            .set(Course::getSortOrder, sortOrder)
                            .set(Course::getUpdatedAt, ShanghaiTime.nowUtc()));
                    replaceCourseSubjects(existing.getId(), row.subjectIds());
                    updateCount++;
                } else {
                    Course course = new Course();
                    course.setName(row.name());
                    course.setCoverUrl(row.coverUrl());
                    course.setDurationMinutes(row.durationMinutes());
                    course.setSource(row.source());
                    course.setLink(row.link());
                    course.setBvid(row.bvid());
                    course.setSubjectId(row.subjectId());
                    course.setSortOrder(sortOrder);
                    course.setDeleteFlag(0);
                    courseMapper.insert(course);
                    replaceCourseSubjects(course.getId(), row.subjectIds());
                    createCount++;
                }
            }
        } catch (DataIntegrityViolationException ex) {
            throw new BizException(ErrorCode.ADMIN_NAME_EXISTS, "BV号已存在，导入失败");
        }

        operationLogService.recordAsync(
                current.getUserId(),
                current.getAccount(),
                "新增",
                "课程",
                "导入 " + payload.fileName() + "（新增 " + createCount + "，更新 " + updateCount + "）",
                ip
        );
        redisTemplate.delete(key);
        return new CourseImportConfirmResponse(createCount, updateCount, createCount + updateCount);
    }

    @Override
    public void writeImportTemplate(HttpServletResponse response) {
        List<List<String>> head = List.of(
                List.of(COL_NAME),
                List.of(COL_SUBJECTS),
                List.of(COL_SOURCE),
                List.of(COL_DURATION),
                List.of(COL_BVID),
                List.of(COL_COVER),
                List.of(COL_LINK)
        );
        List<List<String>> data = List.of(List.of(
                "示例课程名称",
                "AI应用与智能体开发",
                "B站",
                "90",
                "BV1xxxxxxxxx",
                "https://i0.hdslb.com/bfs/archive/example.jpg",
                "https://www.bilibili.com/video/BV1xxxxxxxxx"
        ));

        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"course_import_template.xlsx\"");
        try {
            EasyExcel.write(response.getOutputStream())
                    .head(head)
                    .sheet("课程导入模板")
                    .doWrite(data);
        } catch (IOException ex) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "模板生成失败");
        }
    }

    private ParsedExcel parseExcel(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException(ErrorCode.FILE_INVALID, "请选择 Excel 文件");
        }
        if (file.getSize() > MAX_IMPORT_SIZE) {
            throw new BizException(ErrorCode.FILE_INVALID, "Excel 文件不能超过 5MB");
        }
        String fileName = file.getOriginalFilename();
        String lowerName = fileName == null ? "" : fileName.toLowerCase(Locale.ROOT);
        if (!lowerName.endsWith(".xlsx") && !lowerName.endsWith(".xls")) {
            throw new BizException(ErrorCode.FILE_INVALID, "仅支持 .xlsx/.xls 文件");
        }

        Map<Integer, String> headers = new LinkedHashMap<>();
        List<RawRow> rows = new ArrayList<>();
        boolean[] tooMany = {false};

        try (InputStream inputStream = file.getInputStream()) {
            EasyExcel.read(inputStream, new AnalysisEventListener<Map<Integer, String>>() {
                @Override
                public void invokeHeadMap(Map<Integer, String> headMap, AnalysisContext context) {
                    headMap.forEach((index, value) -> headers.put(index, normalizeHeader(value)));
                }

                @Override
                public void invoke(Map<Integer, String> data, AnalysisContext context) {
                    if (rows.size() >= MAX_IMPORT_ROWS) {
                        tooMany[0] = true;
                        context.interrupt();
                        return;
                    }
                    int rowNumber = context.readRowHolder().getRowIndex() + 1;
                    Map<String, String> values = new HashMap<>();
                    headers.forEach((index, name) -> values.put(name, normalizeCell(data.get(index))));
                    rows.add(new RawRow(rowNumber, values));
                }

                @Override
                public void doAfterAllAnalysed(AnalysisContext context) {
                    // no-op
                }
            }).headRowNumber(1).sheet(0).doRead();
        } catch (Exception ex) {
            log.warn("Excel 解析失败: {}", ex.getMessage(), ex);
            throw new BizException(ErrorCode.FILE_INVALID, "Excel 文件解析失败，请确认文件格式正确");
        }

        if (tooMany[0]) {
            throw new BizException(ErrorCode.PARAM_INVALID, "单次最多导入 2000 行，请分批导入");
        }
        if (headers.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "未识别到表头");
        }

        Map<String, Integer> headerIndex = new HashMap<>();
        headers.forEach((index, name) -> headerIndex.put(name, index));
        List<String> missing = new ArrayList<>();
        if (!headerIndex.containsKey(COL_NAME)) {
            missing.add(COL_NAME);
        }
        if (!headerIndex.containsKey(COL_DURATION)) {
            missing.add(COL_DURATION);
        }
        if (!missing.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "缺少必需列：" + String.join("、", missing));
        }
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "Excel 中没有数据行");
        }

        return new ParsedExcel(fileName, rows);
    }

    private void applyCourseFields(Course course, CourseRequest request, Long primary, String bvid) {
        course.setName(request.name().trim());
        course.setCoverUrl(normalizeCoverUrl(trimToNull(request.coverUrl())));
        course.setDurationMinutes(request.durationMinutes());
        course.setSource(request.source());
        course.setLink(trimToNull(request.link()));
        course.setBvid(bvid);
        course.setSubjectId(primary);
    }

    private SubjectSelection normalizeSubjects(Long primary, List<Long> extrasInput) {
        Map<Long, String> known = new HashMap<>();
        for (SubjectOption option : subjectDirectoryService.listOptions()) {
            known.put(option.id(), option.name());
        }
        if (primary != null && !known.containsKey(primary)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "主学科不存在");
        }
        List<Long> extras = new ArrayList<>();
        if (extrasInput != null) {
            for (Long id : extrasInput) {
                if (id == null) {
                    continue;
                }
                if (!known.containsKey(id)) {
                    throw new BizException(ErrorCode.PARAM_INVALID, "关联学科不存在");
                }
                if (!extras.contains(id)) {
                    extras.add(id);
                }
            }
        }
        if (primary != null) {
            extras.remove(primary);
        }
        if (primary == null && !extras.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "「其他学科」不能与其他学科同时选择");
        }
        return new SubjectSelection(primary, List.copyOf(extras));
    }

    private void ensureBvidAvailable(String bvid, Long excludeId) {
        if (bvid == null) {
            return;
        }
        var wrapper = Wrappers.<Course>lambdaQuery().eq(Course::getBvid, bvid);
        if (excludeId != null) {
            wrapper.ne(Course::getId, excludeId);
        }
        if (courseMapper.selectCount(wrapper) > 0) {
            throw new BizException(ErrorCode.ADMIN_NAME_EXISTS, "BV号已存在（含已删除记录）");
        }
    }

    private void replaceCourseSubjects(long courseId, List<Long> desiredIds) {
        Set<Long> desired = new HashSet<>(desiredIds);
        List<CourseSubject> existing = courseSubjectMapper.selectAllIncludingDeleted(courseId);
        Set<Long> present = new HashSet<>();
        for (CourseSubject relation : existing) {
            present.add(relation.getSubjectId());
            int targetFlag = desired.contains(relation.getSubjectId()) ? 0 : 1;
            if (!Integer.valueOf(targetFlag).equals(relation.getDeleteFlag())) {
                courseSubjectMapper.updateDeleteFlag(relation.getId(), targetFlag, ShanghaiTime.nowUtc());
            }
        }
        for (Long subjectId : desired) {
            if (!present.contains(subjectId)) {
                CourseSubject relation = new CourseSubject();
                relation.setCourseId(courseId);
                relation.setSubjectId(subjectId);
                relation.setDeleteFlag(0);
                courseSubjectMapper.insert(relation);
            }
        }
    }

    private List<Long> loadExtraSubjectIds(long courseId) {
        return courseSubjectMapper.selectList(Wrappers.<CourseSubject>lambdaQuery()
                        .eq(CourseSubject::getCourseId, courseId))
                .stream()
                .map(CourseSubject::getSubjectId)
                .toList();
    }

    private Map<Long, List<Long>> loadExtraSubjectIds(List<Long> courseIds) {
        if (courseIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, List<Long>> result = new HashMap<>();
        for (CourseSubject relation : courseSubjectMapper.selectList(Wrappers.<CourseSubject>lambdaQuery()
                .in(CourseSubject::getCourseId, courseIds))) {
            result.computeIfAbsent(relation.getCourseId(), key -> new ArrayList<>()).add(relation.getSubjectId());
        }
        return result;
    }

    private Map<Long, String> subjectNameMap() {
        Map<Long, String> result = new HashMap<>();
        for (SubjectOption option : subjectDirectoryService.listOptions()) {
            result.put(option.id(), option.name());
        }
        return result;
    }

    private CourseItem toItem(Course course, Map<Long, List<Long>> extras, Map<Long, String> subjectNames) {
        List<Long> subjectIds = new ArrayList<>();
        if (course.getSubjectId() != null) {
            subjectIds.add(course.getSubjectId());
        }
        for (Long extraId : extras.getOrDefault(course.getId(), List.of())) {
            if (!subjectIds.contains(extraId)) {
                subjectIds.add(extraId);
            }
        }
        List<String> names = subjectIds.stream()
                .map(id -> subjectNames.getOrDefault(id, "未知学科"))
                .toList();
        return new CourseItem(
                course.getId(),
                course.getName(),
                course.getCoverUrl(),
                course.getDurationMinutes(),
                course.getSource(),
                course.getLink(),
                course.getBvid(),
                course.getSubjectId(),
                course.getSortOrder(),
                subjectIds,
                names
        );
    }

    private Course requireCourse(long id) {
        Course course = courseMapper.selectById(id);
        if (course == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        return course;
    }

    private static Course findExisting(ImportDraft draft,
                                       Map<String, Course> byBvid,
                                       Map<String, Course> byNameSource) {
        if (draft.bvid() != null) {
            return byBvid.get(draft.bvid());
        }
        return byNameSource.get(nameSourceKey(draft.name(), draft.source()));
    }

    private static Course findExisting(CourseImportPayload.CourseImportRow row,
                                       Map<String, Course> byBvid,
                                       Map<String, Course> byNameSource) {
        if (row.bvid() != null) {
            return byBvid.get(row.bvid());
        }
        return byNameSource.get(nameSourceKey(row.name(), row.source()));
    }

    private static String nameSourceKey(String name, Integer source) {
        return name.toLowerCase(Locale.ROOT) + "|" + source;
    }

    private static Integer parseDuration(String text) {
        if (!StringUtils.hasText(text)) {
            return null;
        }
        try {
            BigDecimal value = new BigDecimal(text.trim());
            if (value.signum() < 0) {
                return null;
            }
            return value.intValueExact();
        } catch (NumberFormatException | ArithmeticException ex) {
            return null;
        }
    }

    private static List<String> splitSubjects(String text) {
        List<String> result = new ArrayList<>();
        for (String part : text.split("[，,]")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty() && !result.contains(trimmed)) {
                result.add(trimmed);
            }
        }
        return result;
    }

    private static int parseSource(String text, List<String> warnings) {
        if (!StringUtils.hasText(text)) {
            return 1;
        }
        String normalized = text.trim().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "b站", "bilibili", "1" -> 1;
            case "其他", "other", "2" -> 2;
            default -> {
                warnings.add("来源「" + text.trim() + "」无法识别，按 B站 处理");
                yield 1;
            }
        };
    }

    private static String value(Map<String, String> values, String key) {
        String value = values.get(key);
        return value == null ? "" : value.trim();
    }

    private static String normalizeHeader(String value) {
        if (value == null) {
            return "";
        }
        String normalized = value.replace("﻿", "").trim();
        return normalized;
    }

    private static String normalizeCell(String value) {
        return value == null ? "" : value.trim();
    }

    private static String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim();
    }

    /** B 站封面 CDN 常返回 http 链接，统一升级为 https，避免生产环境混合内容拦截。 */
    private static String normalizeCoverUrl(String url) {
        if (url == null) {
            return null;
        }
        return url.replaceFirst("^http://(i\\d+\\.hdslb\\.com/)", "https://$1");
    }

    private record RawRow(int row, Map<String, String> values) {
    }

    private record ParsedExcel(String fileName, List<RawRow> rows) {
    }

    private record SubjectSelection(Long primary, List<Long> extras) {
    }

    private record ImportDraft(
            int row,
            String name,
            String coverUrl,
            Integer durationMinutes,
            Integer source,
            String link,
            String bvid,
            Long primary,
            List<Long> extras,
            List<Long> subjectIds,
            List<String> warnings,
            String key
    ) {
    }
}
