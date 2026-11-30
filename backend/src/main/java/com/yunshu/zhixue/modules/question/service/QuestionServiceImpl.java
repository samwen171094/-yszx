package com.yunshu.zhixue.modules.question.service;

import com.alibaba.excel.EasyExcel;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.common.util.ShanghaiTime;
import com.yunshu.zhixue.modules.question.dto.QuestionAuditRequest;
import com.yunshu.zhixue.modules.question.dto.QuestionBatchIdsRequest;
import com.yunshu.zhixue.modules.question.dto.QuestionBatchStatusRequest;
import com.yunshu.zhixue.modules.question.dto.QuestionDetailResponse;
import com.yunshu.zhixue.modules.question.dto.QuestionListItem;
import com.yunshu.zhixue.modules.question.dto.QuestionOptionInput;
import com.yunshu.zhixue.modules.question.dto.QuestionOptionItem;
import com.yunshu.zhixue.modules.question.dto.QuestionRequest;
import com.yunshu.zhixue.modules.question.dto.QuestionStatsResponse;
import com.yunshu.zhixue.modules.question.dto.QuestionStatusRequest;
import com.yunshu.zhixue.modules.question.dto.StageDictGroup;
import com.yunshu.zhixue.modules.question.dto.StageDictItem;
import com.yunshu.zhixue.modules.question.entity.Question;
import com.yunshu.zhixue.modules.question.entity.QuestionOption;
import com.yunshu.zhixue.modules.question.mapper.QuestionMapper;
import com.yunshu.zhixue.modules.question.mapper.QuestionOptionMapper;
import com.yunshu.zhixue.modules.study.dto.PracticeQuestionStats;
import com.yunshu.zhixue.modules.study.service.PracticeStatsService;
import com.yunshu.zhixue.modules.subject.dto.StageCard;
import com.yunshu.zhixue.modules.subject.dto.SubjectCard;
import com.yunshu.zhixue.modules.subject.service.SubjectDirectoryService;
import com.yunshu.zhixue.modules.system.service.OperationLogService;
import com.yunshu.zhixue.security.LoginUser;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class QuestionServiceImpl implements QuestionService {

    private static final int TYPE_SINGLE = 1;
    private static final int TYPE_MULTI = 2;
    private static final int TYPE_JUDGE = 3;
    private static final int TYPE_SHORT = 4;
    private static final int STATUS_ON = 1;
    private static final int STATUS_OFF = 2;
    private static final int STATUS_PENDING = 3;
    private static final int STATUS_REJECTED = 5;
    private static final int EXPORT_ROW_LIMIT = 10000;

    private final QuestionMapper questionMapper;
    private final QuestionOptionMapper questionOptionMapper;
    private final SubjectDirectoryService subjectDirectoryService;
    private final PracticeStatsService practiceStatsService;
    private final OperationLogService operationLogService;

    public QuestionServiceImpl(QuestionMapper questionMapper,
                               QuestionOptionMapper questionOptionMapper,
                               SubjectDirectoryService subjectDirectoryService,
                               PracticeStatsService practiceStatsService,
                               OperationLogService operationLogService) {
        this.questionMapper = questionMapper;
        this.questionOptionMapper = questionOptionMapper;
        this.subjectDirectoryService = subjectDirectoryService;
        this.practiceStatsService = practiceStatsService;
        this.operationLogService = operationLogService;
    }

    @Override
    public QuestionStatsResponse stats() {
        long total = questionMapper.selectCount(null);
        long onShelf = questionMapper.selectCount(
                Wrappers.<Question>lambdaQuery().eq(Question::getStatus, STATUS_ON));
        long pending = questionMapper.selectCount(
                Wrappers.<Question>lambdaQuery().eq(Question::getStatus, STATUS_PENDING));
        long single = questionMapper.selectCount(
                Wrappers.<Question>lambdaQuery().eq(Question::getType, TYPE_SINGLE));
        long multi = questionMapper.selectCount(
                Wrappers.<Question>lambdaQuery().eq(Question::getType, TYPE_MULTI));
        long judge = questionMapper.selectCount(
                Wrappers.<Question>lambdaQuery().eq(Question::getType, TYPE_JUDGE));
        long shortAnswer = questionMapper.selectCount(
                Wrappers.<Question>lambdaQuery().eq(Question::getType, TYPE_SHORT));
        return new QuestionStatsResponse(
                total, onShelf, pending, single, multi, judge, shortAnswer, stageDict());
    }

    @Override
    public PageResult<QuestionListItem> list(String keyword, Long subjectId, Long stageId,
                                             Integer type, Integer difficulty, Integer status,
                                             int page, int pageSize) {
        int safePage = Math.max(page, 1);
        int safeSize = pageSize <= 0 ? 10 : Math.min(pageSize, 100);
        List<StageCard> stages = subjectDirectoryService.listStages();

        List<Long> subjectStageIds = null;
        if (subjectId != null) {
            subjectStageIds = stageIdsOfSubject(stages, subjectId);
            if (subjectStageIds.isEmpty()) {
                return new PageResult<>(List.of(), 0, safePage, safeSize);
            }
        }

        LambdaQueryWrapper<Question> wrapper =
                buildListWrapper(keyword, stageId, subjectStageIds, type, difficulty, status);
        wrapper.last("ORDER BY id DESC");

        Page<Question> result = questionMapper.selectPage(new Page<>(safePage, safeSize), wrapper);
        Map<Long, StageCard> stageById = stageById(stages);
        Map<Long, String> subjectNames = subjectNameMap();
        return PageResult.of(result, question -> toListItem(question, stageById, subjectNames));
    }

    @Override
    public QuestionDetailResponse detail(long id) {
        Question question = requireQuestion(id);
        Map<Long, StageCard> stageById = stageById(subjectDirectoryService.listStages());
        Map<Long, String> subjectNames = subjectNameMap();
        StageCard stage = stageById.get(question.getStageId());
        String stageName = stage != null ? stage.name() : "未知阶段";
        Long subjectId = stage != null ? stage.subjectId() : null;
        String subjectName = subjectId != null
                ? subjectNames.getOrDefault(subjectId, "未知学科")
                : "未知学科";

        List<QuestionOptionItem> options = questionOptionMapper.selectList(Wrappers.<QuestionOption>lambdaQuery()
                        .eq(QuestionOption::getQuestionId, id)
                        .orderByAsc(QuestionOption::getSortOrder)
                        .orderByAsc(QuestionOption::getId))
                .stream()
                .map(option -> new QuestionOptionItem(
                        option.getOptionKey(), option.getOptionText(),
                        Integer.valueOf(1).equals(option.getIsCorrect())))
                .toList();

        PracticeQuestionStats practice = practiceStatsService.questionStats(id);
        int accuracyRate = practice.doneCount() == 0
                ? 0
                : (int) Math.round(practice.correctCount() * 100.0 / practice.doneCount());

        return new QuestionDetailResponse(
                question.getId(),
                question.getStageId(), stageName,
                subjectId, subjectName,
                question.getType(), question.getDifficulty(), question.getContent(),
                options,
                question.getAnswer(), question.getAnalysis(), question.getTags(),
                question.getStatus(), question.getRejectReason(), question.getCreatedAt(),
                practice.doneCount(), practice.correctCount(), accuracyRate);
    }

    @Override
    @Transactional
    public void create(QuestionRequest request) {
        insertQuestion(normalize(request));
    }

    @Override
    @Transactional
    public void update(long id, QuestionRequest request) {
        Question existing = requireQuestion(id);
        NormalizedQuestion normalized = normalize(request);
        LocalDateTime now = ShanghaiTime.nowUtc();

        var update = Wrappers.<Question>lambdaUpdate()
                .eq(Question::getId, id)
                .set(Question::getStageId, normalized.stageId())
                .set(Question::getType, normalized.type())
                .set(Question::getDifficulty, normalized.difficulty())
                .set(Question::getContent, normalized.content())
                .set(Question::getAnswer, normalized.answer())
                .set(Question::getAnalysis, normalized.analysis())
                .set(Question::getTags, normalized.tags())
                .set(Question::getUpdatedAt, now);
        // 编辑后状态保持原状态（Q2）：已驳回编辑后重新进入审核队列（→待审核）并清空驳回原因
        if (Integer.valueOf(STATUS_REJECTED).equals(existing.getStatus())) {
            update.set(Question::getStatus, STATUS_PENDING).set(Question::getRejectReason, null);
        }
        questionMapper.update(null, update);
        syncOptions(id, normalized.type(), normalized.options(), now);
    }

    @Override
    @Transactional
    public void delete(long id) {
        requireQuestion(id);
        // 逻辑删除，不因错题/练习/面试评分引用而阻断（03 §6）；选项行不单独处理
        questionMapper.deleteById(id);
    }

    @Override
    @Transactional
    public void audit(long id, QuestionAuditRequest request, LoginUser current, String ip) {
        Question question = requireQuestion(id);
        if (!Integer.valueOf(STATUS_PENDING).equals(question.getStatus())) {
            throw new BizException(ErrorCode.STATE_TRANSITION_INVALID, "仅待审核状态的题目可审核");
        }
        LocalDateTime now = ShanghaiTime.nowUtc();
        String actionLabel;
        if (Boolean.TRUE.equals(request.pass())) {
            questionMapper.update(null, Wrappers.<Question>lambdaUpdate()
                    .eq(Question::getId, id)
                    .set(Question::getStatus, STATUS_ON)
                    .set(Question::getRejectReason, null)
                    .set(Question::getUpdatedAt, now));
            actionLabel = "审核通过";
        } else {
            String reason = trimToNull(request.rejectReason());
            if (reason == null) {
                throw new BizException(ErrorCode.PARAM_INVALID, "请填写驳回原因");
            }
            questionMapper.update(null, Wrappers.<Question>lambdaUpdate()
                    .eq(Question::getId, id)
                    .set(Question::getStatus, STATUS_REJECTED)
                    .set(Question::getRejectReason, reason)
                    .set(Question::getUpdatedAt, now));
            actionLabel = "审核不通过";
        }
        operationLogService.recordAsync(current.getUserId(), current.getAccount(),
                "修改", "题目", actionLabel + " #" + id, ip);
    }

    @Override
    @Transactional
    public void updateStatus(long id, QuestionStatusRequest request) {
        Question question = requireQuestion(id);
        String action = request.action().trim();
        int target;
        if ("on".equals(action)) {
            // 「上架」与「重新上架」同一动作（附录 D 注⑤）：已下架 → 待审核
            if (!Integer.valueOf(STATUS_OFF).equals(question.getStatus())) {
                throw new BizException(ErrorCode.STATE_TRANSITION_INVALID, "仅已下架的题目可上架，上架后回到待审核");
            }
            target = STATUS_PENDING;
        } else if ("off".equals(action)) {
            if (!Integer.valueOf(STATUS_ON).equals(question.getStatus())) {
                throw new BizException(ErrorCode.STATE_TRANSITION_INVALID, "仅已上架的题目可下架");
            }
            target = STATUS_OFF;
        } else {
            throw new BizException(ErrorCode.PARAM_INVALID, "操作类型不正确（on/off）");
        }
        questionMapper.update(null, Wrappers.<Question>lambdaUpdate()
                .eq(Question::getId, id)
                .set(Question::getStatus, target)
                .set(Question::getUpdatedAt, ShanghaiTime.nowUtc()));
    }

    @Override
    @Transactional
    public void resubmit(long id) {
        Question question = requireQuestion(id);
        if (!Integer.valueOf(STATUS_REJECTED).equals(question.getStatus())) {
            throw new BizException(ErrorCode.STATE_TRANSITION_INVALID, "仅已驳回的题目可重新提交");
        }
        questionMapper.update(null, Wrappers.<Question>lambdaUpdate()
                .eq(Question::getId, id)
                .set(Question::getStatus, STATUS_PENDING)
                .set(Question::getRejectReason, null)
                .set(Question::getUpdatedAt, ShanghaiTime.nowUtc()));
    }

    @Override
    @Transactional
    public void batchStatus(QuestionBatchStatusRequest request) {
        String action = request.action().trim();
        if (!"on".equals(action) && !"off".equals(action)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "操作类型不正确（on/off）");
        }
        List<Long> ids = distinctIds(request.ids());
        int requiredStatus = "on".equals(action) ? STATUS_OFF : STATUS_ON;
        int targetStatus = "on".equals(action) ? STATUS_PENDING : STATUS_OFF;

        Map<Long, Question> byId = loadQuestions(ids);
        for (Long id : ids) {
            if (!Integer.valueOf(requiredStatus).equals(byId.get(id).getStatus())) {
                throw new BizException(ErrorCode.STATE_TRANSITION_INVALID,
                        "题目 #" + id + " 当前状态不允许该操作");
            }
        }
        LocalDateTime now = ShanghaiTime.nowUtc();
        for (Long id : ids) {
            questionMapper.update(null, Wrappers.<Question>lambdaUpdate()
                    .eq(Question::getId, id)
                    .set(Question::getStatus, targetStatus)
                    .set(Question::getUpdatedAt, now));
        }
    }

    @Override
    @Transactional
    public void batchDelete(QuestionBatchIdsRequest request) {
        List<Long> ids = distinctIds(request.ids());
        loadQuestions(ids);
        for (Long id : ids) {
            questionMapper.deleteById(id);
        }
    }

    @Override
    public void writeExport(String keyword, Long subjectId, Long stageId,
                            Integer type, Integer difficulty, Integer status,
                            HttpServletResponse response) {
        List<StageCard> stages = subjectDirectoryService.listStages();
        List<Long> subjectStageIds = null;
        if (subjectId != null) {
            subjectStageIds = stageIdsOfSubject(stages, subjectId);
        }

        List<Question> questions;
        if (subjectStageIds != null && subjectStageIds.isEmpty()) {
            questions = List.of();
        } else {
            LambdaQueryWrapper<Question> wrapper =
                    buildListWrapper(keyword, stageId, subjectStageIds, type, difficulty, status);
            wrapper.last("ORDER BY id DESC LIMIT " + (EXPORT_ROW_LIMIT + 1));
            questions = questionMapper.selectList(wrapper);
        }
        if (questions.size() > EXPORT_ROW_LIMIT) {
            throw new BizException(ErrorCode.PARAM_INVALID, "导出结果超过 1 万行，请缩小筛选范围");
        }

        Map<Long, List<QuestionOption>> optionsByQuestion = loadOptionsGrouped(questions);
        Map<Long, StageCard> stageById = stageById(stages);
        Map<Long, String> subjectNames = subjectNameMap();

        List<List<String>> data = new ArrayList<>(questions.size());
        for (Question question : questions) {
            data.add(exportRow(question,
                    optionsByQuestion.getOrDefault(question.getId(), List.of()),
                    stageById, subjectNames));
        }

        String timestamp = LocalDateTime.now(ZoneId.of("Asia/Shanghai"))
                .format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=\"questions_export_" + timestamp + ".xlsx\"");
        try {
            EasyExcel.write(response.getOutputStream())
                    .head(QuestionColumns.HEAD.stream().map(List::of).toList())
                    .sheet("题目导出")
                    .doWrite(data);
        } catch (Exception ex) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "导出文件生成失败");
        }
    }

    // ------------------------------------------------------------------
    // 校验与归一化
    // ------------------------------------------------------------------

    private NormalizedQuestion normalize(QuestionRequest request) {
        Long stageId = request.stageId();
        boolean stageExists = subjectDirectoryService.listStages().stream()
                .anyMatch(stage -> stage.id().equals(stageId));
        if (!stageExists) {
            throw new BizException(ErrorCode.PARAM_INVALID, "阶段不存在或已删除");
        }
        return new NormalizedQuestion(
                stageId,
                request.type(),
                request.difficulty(),
                request.content().trim(),
                normalizeOptions(request.type(), request.options()),
                normalizeAnswer(request.type(), request.answer()),
                trimToNull(request.analysis()),
                normalizeTags(request.tags()));
    }

    /** 单选/多选：2~6 项、单选恰 1 个正确项、多选 ≥1 个；判断/简答忽略选项。 */
    private List<NormalizedOption> normalizeOptions(Integer type, List<QuestionOptionInput> inputs) {
        if (type == TYPE_JUDGE || type == TYPE_SHORT) {
            return List.of();
        }
        if (inputs == null || inputs.size() < 2 || inputs.size() > 6) {
            throw new BizException(ErrorCode.PARAM_INVALID, "单选/多选需要 2~6 个选项");
        }
        List<NormalizedOption> result = new ArrayList<>(inputs.size());
        int correctCount = 0;
        for (QuestionOptionInput input : inputs) {
            String text = input.optionText() == null ? "" : input.optionText().trim();
            if (text.isEmpty()) {
                throw new BizException(ErrorCode.PARAM_INVALID, "选项内容不能为空");
            }
            boolean correct = Boolean.TRUE.equals(input.isCorrect());
            if (correct) {
                correctCount++;
            }
            result.add(new NormalizedOption(text, correct ? 1 : 0));
        }
        if (type == TYPE_SINGLE && correctCount != 1) {
            throw new BizException(ErrorCode.PARAM_INVALID, "单选题有且仅有 1 个正确项");
        }
        if (type == TYPE_MULTI && correctCount < 1) {
            throw new BizException(ErrorCode.PARAM_INVALID, "多选题至少有 1 个正确项");
        }
        return result;
    }

    /** 判断题答案容错归一为「正确/错误」；简答原文可留空；单选/多选忽略入参（答案落库口径 D4-15）。 */
    private String normalizeAnswer(Integer type, String answer) {
        if (type == TYPE_SINGLE || type == TYPE_MULTI) {
            return null;
        }
        String trimmed = answer == null ? "" : answer.trim();
        if (type == TYPE_JUDGE) {
            return switch (trimmed) {
                case "正确", "对", "是", "√", "T", "t", "TRUE", "true" -> "正确";
                case "错误", "错", "否", "×", "X", "x", "F", "f", "FALSE", "false" -> "错误";
                case "" -> throw new BizException(ErrorCode.PARAM_INVALID, "判断题请填写正确答案");
                default -> throw new BizException(ErrorCode.PARAM_INVALID, "判断题正确答案须为「正确」或「错误」");
            };
        }
        return trimmed.isEmpty() ? null : trimmed;
    }

    /** 标签口径：按 , ， 、 ; ； 拆分去重后以半角逗号存储。 */
    private String normalizeTags(String tags) {
        String trimmed = trimToNull(tags);
        if (trimmed == null) {
            return null;
        }
        Set<String> unique = new LinkedHashSet<>();
        for (String part : trimmed.split("[,，、;;；]+")) {
            String item = part.trim();
            if (!item.isEmpty()) {
                unique.add(item);
            }
        }
        if (unique.isEmpty()) {
            return null;
        }
        String joined = String.join(",", unique);
        if (joined.length() > 255) {
            throw new BizException(ErrorCode.PARAM_INVALID, "标签拆分后拼接不能超过 255 位");
        }
        return joined;
    }

    // ------------------------------------------------------------------
    // 落库辅助
    // ------------------------------------------------------------------

    private void insertQuestion(NormalizedQuestion normalized) {
        Question question = new Question();
        question.setStageId(normalized.stageId());
        question.setType(normalized.type());
        question.setDifficulty(normalized.difficulty());
        question.setContent(normalized.content());
        question.setAnswer(normalized.answer());
        question.setAnalysis(normalized.analysis());
        question.setTags(normalized.tags());
        question.setStatus(STATUS_PENDING);
        question.setDeleteFlag(0);
        questionMapper.insert(question);
        insertOptions(question.getId(), normalized.options());
    }

    private void insertOptions(Long questionId, List<NormalizedOption> options) {
        int order = 1;
        for (NormalizedOption option : options) {
            questionOptionMapper.insert(buildOption(questionId, optionKey(order), option, order));
            order++;
        }
    }

    /** 选项按 option_key 差量对齐（选项落库口径）：命中更新并复活、新增插行、多出逻辑删除。 */
    private void syncOptions(long questionId, Integer type, List<NormalizedOption> options, LocalDateTime now) {
        List<QuestionOption> existingRows = questionOptionMapper.selectAllIncludingDeleted(questionId);
        Map<String, QuestionOption> byKey = new HashMap<>();
        for (QuestionOption row : existingRows) {
            byKey.put(row.getOptionKey(), row);
        }

        if (type == TYPE_JUDGE || type == TYPE_SHORT) {
            for (QuestionOption row : existingRows) {
                if (Integer.valueOf(0).equals(row.getDeleteFlag())) {
                    questionOptionMapper.logicalDelete(row.getId(), now);
                }
            }
            return;
        }

        Set<String> targetKeys = new HashSet<>();
        int order = 1;
        for (NormalizedOption option : options) {
            String key = optionKey(order);
            targetKeys.add(key);
            QuestionOption existing = byKey.get(key);
            if (existing != null) {
                questionOptionMapper.updateAligned(existing.getId(), option.text(), option.isCorrect(), order, now);
            } else {
                questionOptionMapper.insert(buildOption(questionId, key, option, order));
            }
            order++;
        }
        for (QuestionOption row : existingRows) {
            if (!targetKeys.contains(row.getOptionKey()) && Integer.valueOf(0).equals(row.getDeleteFlag())) {
                questionOptionMapper.logicalDelete(row.getId(), now);
            }
        }
    }

    private QuestionOption buildOption(Long questionId, String key, NormalizedOption option, int order) {
        QuestionOption row = new QuestionOption();
        row.setQuestionId(questionId);
        row.setOptionKey(key);
        row.setOptionText(option.text());
        row.setIsCorrect(option.isCorrect());
        row.setSortOrder(order);
        row.setDeleteFlag(0);
        return row;
    }

    private static String optionKey(int order) {
        return String.valueOf((char) ('A' + order - 1));
    }

    // ------------------------------------------------------------------
    // 查询辅助
    // ------------------------------------------------------------------

    private LambdaQueryWrapper<Question> buildListWrapper(String keyword, Long stageId, List<Long> subjectStageIds,
                                                          Integer type, Integer difficulty, Integer status) {
        validateEnumFilters(type, difficulty, status);
        LambdaQueryWrapper<Question> wrapper = Wrappers.lambdaQuery();
        String normalizedKeyword = trimToNull(keyword);
        if (normalizedKeyword != null) {
            wrapper.like(Question::getContent, normalizedKeyword);
        }
        if (stageId != null) {
            wrapper.eq(Question::getStageId, stageId);
        }
        if (subjectStageIds != null) {
            wrapper.in(Question::getStageId, subjectStageIds);
        }
        if (type != null) {
            wrapper.eq(Question::getType, type);
        }
        if (difficulty != null) {
            wrapper.eq(Question::getDifficulty, difficulty);
        }
        if (status != null) {
            wrapper.eq(Question::getStatus, status);
        }
        return wrapper;
    }

    /** 状态筛选不接受 4（草稿为 DB 预留值，Q6 定稿）。 */
    private void validateEnumFilters(Integer type, Integer difficulty, Integer status) {
        if (type != null && (type < TYPE_SINGLE || type > TYPE_SHORT)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "题型取值不正确");
        }
        if (difficulty != null && (difficulty < 1 || difficulty > 3)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "难度取值不正确");
        }
        if (status != null && (status < 1 || status > 5 || status == 4)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "状态取值不正确");
        }
    }

    private Map<Long, Question> loadQuestions(List<Long> ids) {
        List<Question> questions = questionMapper.selectBatchIds(ids);
        if (questions.size() != ids.size()) {
            throw new BizException(ErrorCode.NOT_FOUND, "题目不存在或已删除");
        }
        Map<Long, Question> byId = new HashMap<>();
        for (Question question : questions) {
            byId.put(question.getId(), question);
        }
        return byId;
    }

    private static List<Long> distinctIds(List<Long> ids) {
        return List.copyOf(new LinkedHashSet<>(ids));
    }

    private static List<Long> stageIdsOfSubject(List<StageCard> stages, Long subjectId) {
        return stages.stream()
                .filter(stage -> subjectId.equals(stage.subjectId()))
                .map(StageCard::id)
                .toList();
    }

    private static Map<Long, StageCard> stageById(List<StageCard> stages) {
        Map<Long, StageCard> result = new HashMap<>();
        for (StageCard stage : stages) {
            result.put(stage.id(), stage);
        }
        return result;
    }

    private Map<Long, String> subjectNameMap() {
        Map<Long, String> result = new LinkedHashMap<>();
        for (SubjectCard card : subjectDirectoryService.listCards()) {
            result.put(card.id(), card.name());
        }
        return result;
    }

    /** 阶段字典（A-Q01 附带）：按学科分组，仅含未删除且有阶段的学科。 */
    private List<StageDictGroup> stageDict() {
        List<StageCard> stages = subjectDirectoryService.listStages();
        List<StageDictGroup> groups = new ArrayList<>();
        for (SubjectCard card : subjectDirectoryService.listCards()) {
            List<StageDictItem> items = stages.stream()
                    .filter(stage -> card.id().equals(stage.subjectId()))
                    .map(stage -> new StageDictItem(stage.id(), stage.name()))
                    .toList();
            if (!items.isEmpty()) {
                groups.add(new StageDictGroup(card.id(), card.name(), items));
            }
        }
        return groups;
    }

    private QuestionListItem toListItem(Question question, Map<Long, StageCard> stageById, Map<Long, String> subjectNames) {
        StageCard stage = stageById.get(question.getStageId());
        String stageName = stage != null ? stage.name() : "未知阶段";
        Long subjectId = stage != null ? stage.subjectId() : null;
        String subjectName = subjectId != null
                ? subjectNames.getOrDefault(subjectId, "未知学科")
                : "未知学科";
        return new QuestionListItem(
                question.getId(), question.getContent(),
                question.getStageId(), stageName, subjectId, subjectName,
                question.getType(), question.getDifficulty(), question.getStatus(),
                question.getCreatedAt());
    }

    private Question requireQuestion(long id) {
        Question question = questionMapper.selectById(id);
        if (question == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "题目不存在或已删除");
        }
        return question;
    }

    private Map<Long, List<QuestionOption>> loadOptionsGrouped(List<Question> questions) {
        Map<Long, List<QuestionOption>> result = new HashMap<>();
        List<Long> ids = questions.stream().map(Question::getId).toList();
        if (ids.isEmpty()) {
            return result;
        }
        for (QuestionOption option : questionOptionMapper.selectList(Wrappers.<QuestionOption>lambdaQuery()
                .in(QuestionOption::getQuestionId, ids)
                .orderByAsc(QuestionOption::getSortOrder)
                .orderByAsc(QuestionOption::getId))) {
            result.computeIfAbsent(option.getQuestionId(), key -> new ArrayList<>()).add(option);
        }
        return result;
    }

    // ------------------------------------------------------------------
    // 导出行
    // ------------------------------------------------------------------

    private List<String> exportRow(Question question, List<QuestionOption> options,
                                   Map<Long, StageCard> stageById, Map<Long, String> subjectNames) {
        StageCard stage = stageById.get(question.getStageId());
        String stageName = stage != null ? stage.name() : "";
        Long subjectId = stage != null ? stage.subjectId() : null;
        String subjectName = subjectId != null ? subjectNames.getOrDefault(subjectId, "") : "";

        List<String> cells = new ArrayList<>();
        cells.add(subjectName);
        cells.add(stageName);
        cells.add(question.getContent());
        cells.add(QuestionColumns.typeLabel(question.getType()));
        cells.add(QuestionColumns.difficultyLabel(question.getDifficulty()));
        for (int i = 0; i < 6; i++) {
            cells.add(i < options.size() ? options.get(i).getOptionText() : "");
        }
        cells.add(exportAnswer(question, options));
        cells.add(question.getAnalysis() == null ? "" : question.getAnalysis());
        cells.add(question.getTags() == null ? "" : question.getTags());
        return cells;
    }

    /** 单选/多选答案字母按压缩后列位置重算（A-Q15 可回灌口径）。 */
    private String exportAnswer(Question question, List<QuestionOption> options) {
        return switch (question.getType()) {
            case TYPE_SINGLE -> {
                String letter = "";
                for (int i = 0; i < options.size(); i++) {
                    if (Integer.valueOf(1).equals(options.get(i).getIsCorrect())) {
                        letter = optionKey(i + 1);
                        break;
                    }
                }
                yield letter;
            }
            case TYPE_MULTI -> {
                List<String> letters = new ArrayList<>();
                for (int i = 0; i < options.size(); i++) {
                    if (Integer.valueOf(1).equals(options.get(i).getIsCorrect())) {
                        letters.add(optionKey(i + 1));
                    }
                }
                yield String.join(",", letters);
            }
            default -> question.getAnswer() == null ? "" : question.getAnswer();
        };
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private record NormalizedQuestion(
            Long stageId, Integer type, Integer difficulty, String content,
            List<NormalizedOption> options, String answer, String analysis, String tags) {
    }

    private record NormalizedOption(String text, int isCorrect) {
    }
}
