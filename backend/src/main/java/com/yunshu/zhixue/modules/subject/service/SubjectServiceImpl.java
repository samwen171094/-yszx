package com.yunshu.zhixue.modules.subject.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.util.ShanghaiTime;
import com.yunshu.zhixue.modules.course.service.CourseStatsService;
import com.yunshu.zhixue.modules.question.service.QuestionStatsService;
import com.yunshu.zhixue.modules.route.service.RouteStatsService;
import com.yunshu.zhixue.modules.subject.dto.SortRequest;
import com.yunshu.zhixue.modules.subject.dto.StageItem;
import com.yunshu.zhixue.modules.subject.dto.StageRequest;
import com.yunshu.zhixue.modules.subject.dto.StageStatusRequest;
import com.yunshu.zhixue.modules.subject.dto.SubjectItem;
import com.yunshu.zhixue.modules.subject.dto.SubjectRequest;
import com.yunshu.zhixue.modules.subject.dto.SubjectStatsResponse;
import com.yunshu.zhixue.modules.subject.entity.Stage;
import com.yunshu.zhixue.modules.subject.entity.Subject;
import com.yunshu.zhixue.modules.subject.mapper.StageMapper;
import com.yunshu.zhixue.modules.subject.mapper.SubjectMapper;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class SubjectServiceImpl implements SubjectService {

    private final SubjectMapper subjectMapper;
    private final StageMapper stageMapper;
    private final CourseStatsService courseStatsService;
    private final RouteStatsService routeStatsService;
    private final QuestionStatsService questionStatsService;

    public SubjectServiceImpl(SubjectMapper subjectMapper,
                              StageMapper stageMapper,
                              CourseStatsService courseStatsService,
                              RouteStatsService routeStatsService,
                              QuestionStatsService questionStatsService) {
        this.subjectMapper = subjectMapper;
        this.stageMapper = stageMapper;
        this.courseStatsService = courseStatsService;
        this.routeStatsService = routeStatsService;
        this.questionStatsService = questionStatsService;
    }

    @Override
    public SubjectStatsResponse stats() {
        return new SubjectStatsResponse(
                subjectMapper.selectCount(null),
                stageMapper.countSubjectsWithStages(),
                stageMapper.selectCount(null),
                questionStatsService.countAll()
        );
    }

    @Override
    public List<SubjectItem> list() {
        List<Subject> subjects = subjectMapper.selectList(Wrappers.<Subject>lambdaQuery()
                .orderByAsc(Subject::getSortOrder)
                .orderByAsc(Subject::getId));
        if (subjects.isEmpty()) {
            return List.of();
        }

        List<Long> subjectIds = subjects.stream().map(Subject::getId).toList();
        List<Stage> stages = stageMapper.selectList(Wrappers.<Stage>lambdaQuery()
                .in(Stage::getSubjectId, subjectIds)
                .orderByAsc(Stage::getSortOrder)
                .orderByAsc(Stage::getId));
        Map<Long, List<Stage>> stagesBySubject = new HashMap<>();
        for (Stage stage : stages) {
            stagesBySubject.computeIfAbsent(stage.getSubjectId(), key -> new ArrayList<>()).add(stage);
        }

        List<SubjectItem> result = new ArrayList<>(subjects.size());
        for (Subject subject : subjects) {
            List<StageItem> stageItems = new ArrayList<>();
            long subjectQuestionCount = 0;
            for (Stage stage : stagesBySubject.getOrDefault(subject.getId(), List.of())) {
                long stageQuestionCount = questionStatsService.countByStage(stage.getId());
                subjectQuestionCount += stageQuestionCount;
                stageItems.add(new StageItem(
                        stage.getId(),
                        stage.getName(),
                        stage.getIcon(),
                        stage.getSortOrder(),
                        stage.getStatus(),
                        stageQuestionCount
                ));
            }
            result.add(new SubjectItem(
                    subject.getId(),
                    subject.getName(),
                    subject.getIcon(),
                    subject.getDescription(),
                    subject.getThemeColor(),
                    subject.getSortOrder(),
                    courseStatsService.countBySubject(subject.getId()),
                    routeStatsService.countBySubject(subject.getId()),
                    subjectQuestionCount,
                    stageItems
            ));
        }
        return result;
    }

    @Override
    @Transactional
    public void create(SubjectRequest request) {
        String name = request.name().trim();
        ensureSubjectNameAvailable(name, null);
        Subject subject = new Subject();
        subject.setName(name);
        subject.setIcon(request.icon().trim());
        subject.setDescription(request.description().trim());
        subject.setThemeColor(request.themeColor().trim());
        subject.setSortOrder(request.sortOrder());
        try {
            subjectMapper.insert(subject);
        } catch (DataIntegrityViolationException ex) {
            throw new BizException(ErrorCode.ADMIN_NAME_EXISTS, "学科名称已存在（含已删除记录）");
        }
    }

    @Override
    @Transactional
    public void update(long id, SubjectRequest request) {
        requireSubject(id);
        String name = request.name().trim();
        ensureSubjectNameAvailable(name, id);
        try {
            subjectMapper.update(null, Wrappers.<Subject>lambdaUpdate()
                    .eq(Subject::getId, id)
                    .set(Subject::getName, name)
                    .set(Subject::getIcon, request.icon().trim())
                    .set(Subject::getDescription, request.description().trim())
                    .set(Subject::getThemeColor, request.themeColor().trim())
                    .set(Subject::getSortOrder, request.sortOrder())
                    .set(Subject::getUpdatedAt, ShanghaiTime.nowUtc()));
        } catch (DataIntegrityViolationException ex) {
            throw new BizException(ErrorCode.ADMIN_NAME_EXISTS, "学科名称已存在（含已删除记录）");
        }
    }

    @Override
    @Transactional
    public void sort(SortRequest request) {
        List<Subject> subjects = subjectMapper.selectList(Wrappers.<Subject>lambdaQuery()
                .orderByAsc(Subject::getSortOrder)
                .orderByAsc(Subject::getId));
        int index = indexOfSubject(subjects, request.id());
        if (index < 0) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        int targetIndex = "up".equals(request.move()) ? index - 1 : index + 1;
        if (targetIndex < 0 || targetIndex >= subjects.size()) {
            return;
        }
        Collections.swap(subjects, index, targetIndex);
        for (int i = 0; i < subjects.size(); i++) {
            subjectMapper.update(null, Wrappers.<Subject>lambdaUpdate()
                    .eq(Subject::getId, subjects.get(i).getId())
                    .set(Subject::getSortOrder, i + 1));
        }
    }

    @Override
    @Transactional
    public void delete(long id) {
        requireSubject(id);
        long stageCount = stageMapper.selectCount(Wrappers.<Stage>lambdaQuery()
                .eq(Stage::getSubjectId, id));
        long questionCount = questionStatsService.countBySubject(id);
        long courseCount = courseStatsService.countBySubject(id);
        long routeCount = routeStatsService.countBySubject(id);
        if (stageCount > 0 || questionCount > 0 || courseCount > 0 || routeCount > 0) {
            throw new BizException(ErrorCode.CONTENT_IN_USE,
                    "该学科下存在关联内容（阶段 " + stageCount
                            + " 个、题目 " + questionCount
                            + " 道、课程 " + courseCount
                            + " 门、路线 " + routeCount + " 条），无法删除");
        }
        subjectMapper.deleteById(id);
    }

    @Override
    @Transactional
    public void createStage(long subjectId, StageRequest request) {
        requireSubject(subjectId);
        String name = request.name().trim();
        ensureStageNameAvailable(subjectId, name, null);
        Stage stage = new Stage();
        stage.setSubjectId(subjectId);
        stage.setName(name);
        stage.setIcon(trimToNull(request.icon()));
        stage.setSortOrder(request.sortOrder() != null ? request.sortOrder() : nextStageSort(subjectId));
        stage.setStatus(1);
        try {
            stageMapper.insert(stage);
        } catch (DataIntegrityViolationException ex) {
            throw new BizException(ErrorCode.ADMIN_NAME_EXISTS, "该学科下阶段名称已存在（含已删除记录）");
        }
    }

    @Override
    @Transactional
    public void updateStage(long subjectId, long id, StageRequest request) {
        Stage existing = requireStage(subjectId, id);
        String name = request.name().trim();
        ensureStageNameAvailable(subjectId, name, id);
        try {
            stageMapper.update(null, Wrappers.<Stage>lambdaUpdate()
                    .eq(Stage::getId, id)
                    .set(Stage::getName, name)
                    .set(Stage::getIcon, trimToNull(request.icon()))
                    .set(Stage::getSortOrder, request.sortOrder() != null
                            ? request.sortOrder()
                            : existing.getSortOrder())
                    .set(Stage::getUpdatedAt, ShanghaiTime.nowUtc()));
        } catch (DataIntegrityViolationException ex) {
            throw new BizException(ErrorCode.ADMIN_NAME_EXISTS, "该学科下阶段名称已存在（含已删除记录）");
        }
    }

    @Override
    @Transactional
    public void sortStage(long subjectId, SortRequest request) {
        requireSubject(subjectId);
        List<Stage> stages = stageMapper.selectList(Wrappers.<Stage>lambdaQuery()
                .eq(Stage::getSubjectId, subjectId)
                .orderByAsc(Stage::getSortOrder)
                .orderByAsc(Stage::getId));
        int index = indexOfStage(stages, request.id());
        if (index < 0) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        int targetIndex = "up".equals(request.move()) ? index - 1 : index + 1;
        if (targetIndex < 0 || targetIndex >= stages.size()) {
            return;
        }
        Collections.swap(stages, index, targetIndex);
        for (int i = 0; i < stages.size(); i++) {
            stageMapper.update(null, Wrappers.<Stage>lambdaUpdate()
                    .eq(Stage::getId, stages.get(i).getId())
                    .set(Stage::getSortOrder, i + 1));
        }
    }

    @Override
    @Transactional
    public void updateStageStatus(long subjectId, long id, StageStatusRequest request) {
        requireStage(subjectId, id);
        stageMapper.update(null, Wrappers.<Stage>lambdaUpdate()
                .eq(Stage::getId, id)
                .set(Stage::getStatus, request.status())
                .set(Stage::getUpdatedAt, ShanghaiTime.nowUtc()));
    }

    @Override
    @Transactional
    public void deleteStage(long subjectId, long id) {
        requireStage(subjectId, id);
        long questionCount = questionStatsService.countByStage(id);
        if (questionCount > 0) {
            throw new BizException(ErrorCode.CONTENT_IN_USE,
                    "该阶段下有 " + questionCount + " 道题目，无法删除");
        }
        stageMapper.deleteById(id);
    }

    private Subject requireSubject(long id) {
        Subject subject = subjectMapper.selectById(id);
        if (subject == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        return subject;
    }

    private Stage requireStage(long subjectId, long id) {
        requireSubject(subjectId);
        Stage stage = stageMapper.selectById(id);
        if (stage == null || !Long.valueOf(subjectId).equals(stage.getSubjectId())) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        return stage;
    }

    private void ensureSubjectNameAvailable(String name, Long excludeId) {
        var wrapper = Wrappers.<Subject>lambdaQuery().eq(Subject::getName, name);
        if (excludeId != null) {
            wrapper.ne(Subject::getId, excludeId);
        }
        if (subjectMapper.selectCount(wrapper) > 0) {
            throw new BizException(ErrorCode.ADMIN_NAME_EXISTS, "学科名称已存在（含已删除记录）");
        }
    }

    private void ensureStageNameAvailable(long subjectId, String name, Long excludeId) {
        var wrapper = Wrappers.<Stage>lambdaQuery()
                .eq(Stage::getSubjectId, subjectId)
                .eq(Stage::getName, name);
        if (excludeId != null) {
            wrapper.ne(Stage::getId, excludeId);
        }
        if (stageMapper.selectCount(wrapper) > 0) {
            throw new BizException(ErrorCode.ADMIN_NAME_EXISTS, "该学科下阶段名称已存在（含已删除记录）");
        }
    }

    private int nextStageSort(long subjectId) {
        Stage last = stageMapper.selectOne(Wrappers.<Stage>lambdaQuery()
                .eq(Stage::getSubjectId, subjectId)
                .orderByDesc(Stage::getSortOrder)
                .orderByDesc(Stage::getId)
                .last("LIMIT 1"));
        return last == null || last.getSortOrder() == null ? 1 : last.getSortOrder() + 1;
    }

    private static int indexOfSubject(List<Subject> subjects, long id) {
        for (int i = 0; i < subjects.size(); i++) {
            if (subjects.get(i).getId() == id) {
                return i;
            }
        }
        return -1;
    }

    private static int indexOfStage(List<Stage> stages, long id) {
        for (int i = 0; i < stages.size(); i++) {
            if (stages.get(i).getId() == id) {
                return i;
            }
        }
        return -1;
    }

    private static String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim();
    }
}
