package com.yunshu.zhixue.modules.interview.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yunshu.zhixue.common.constant.RedisKeys;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.common.util.ShanghaiTime;
import com.yunshu.zhixue.modules.ai.service.AiInterviewService;
import com.yunshu.zhixue.modules.interview.dto.InterviewAnswerItem;
import com.yunshu.zhixue.modules.interview.dto.InterviewAnswersRequest;
import com.yunshu.zhixue.modules.interview.dto.InterviewConfigResponse;
import com.yunshu.zhixue.modules.interview.dto.InterviewFinishRequest;
import com.yunshu.zhixue.modules.interview.dto.InterviewFinishResponse;
import com.yunshu.zhixue.modules.interview.dto.InterviewRecordPageItem;
import com.yunshu.zhixue.modules.interview.dto.InterviewReportResponse;
import com.yunshu.zhixue.modules.interview.dto.InterviewSnapshot;
import com.yunshu.zhixue.modules.interview.dto.InterviewStartRequest;
import com.yunshu.zhixue.modules.interview.dto.InterviewStartResponse;
import com.yunshu.zhixue.modules.interview.dto.InterviewStatsResponse;
import com.yunshu.zhixue.modules.interview.entity.InterviewQuestionScore;
import com.yunshu.zhixue.modules.interview.entity.InterviewRecord;
import com.yunshu.zhixue.modules.interview.entity.InterviewReport;
import com.yunshu.zhixue.modules.interview.mapper.InterviewQuestionScoreMapper;
import com.yunshu.zhixue.modules.interview.mapper.InterviewRecordMapper;
import com.yunshu.zhixue.modules.interview.mapper.InterviewReportMapper;
import com.yunshu.zhixue.modules.interviewbank.entity.InterviewQuestion;
import com.yunshu.zhixue.modules.interviewbank.mapper.InterviewQuestionMapper;
import com.yunshu.zhixue.modules.subject.dto.SubjectCard;
import com.yunshu.zhixue.modules.subject.service.SubjectDirectoryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

@Service
public class InterviewServiceImpl implements InterviewService {

    private static final Logger log = LoggerFactory.getLogger(InterviewServiceImpl.class);
    private static final int DAILY_QUOTA = 5;
    private static final Duration SNAPSHOT_TTL = Duration.ofHours(24);
    private static final List<Integer> COUNT_OPTIONS = List.of(3, 5, 8, 10, 15);

    private final InterviewRecordMapper recordMapper;
    private final InterviewQuestionScoreMapper scoreMapper;
    private final InterviewReportMapper reportMapper;
    private final InterviewQuestionMapper bankQuestionMapper;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final AiInterviewService aiInterviewService;
    private final SubjectDirectoryService subjectDirectoryService;
    private final ExecutorService gradingExecutor = Executors.newCachedThreadPool(runnable -> {
        Thread thread = new Thread(runnable, "interview-grading");
        thread.setDaemon(true);
        return thread;
    });

    public InterviewServiceImpl(InterviewRecordMapper recordMapper,
                                InterviewQuestionScoreMapper scoreMapper,
                                InterviewReportMapper reportMapper,
                                InterviewQuestionMapper bankQuestionMapper,
                                StringRedisTemplate redisTemplate,
                                ObjectMapper objectMapper,
                                AiInterviewService aiInterviewService,
                                SubjectDirectoryService subjectDirectoryService) {
        this.recordMapper = recordMapper;
        this.scoreMapper = scoreMapper;
        this.reportMapper = reportMapper;
        this.bankQuestionMapper = bankQuestionMapper;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.aiInterviewService = aiInterviewService;
        this.subjectDirectoryService = subjectDirectoryService;
    }

    // ===================== P-I01 配置 =====================

    @Override
    public InterviewConfigResponse config(long studentId) {
        List<InterviewConfigResponse.SubjectOption> subjects = subjectDirectoryService.listCards().stream()
                .map(card -> new InterviewConfigResponse.SubjectOption(card.id(), card.name()))
                .toList();
        long used = readQuotaUsed(studentId);
        return new InterviewConfigResponse(
                subjects, List.of(1, 2, 3), COUNT_OPTIONS, 10,
                Math.max(0, DAILY_QUOTA - used), 5);
    }

    // ===================== P-I02 发起面试 =====================

    @Override
    public InterviewStartResponse start(long studentId, InterviewStartRequest request) {
        long used = consumeQuota(studentId);
        if (used > DAILY_QUOTA) {
            throw new BizException(ErrorCode.INTERVIEW_QUOTA_EXHAUSTED);
        }

        SubjectCard subject = subjectDirectoryService.listCards().stream()
                .filter(card -> card.id().equals(request.subjectId()))
                .findFirst()
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "技术方向不存在"));

        // 题库抽取为主（已上架、同学科同难度），不足部分 AI 补生成（D4-6）
        List<InterviewQuestion> bank = bankQuestionMapper.selectList(Wrappers.<InterviewQuestion>lambdaQuery()
                .eq(InterviewQuestion::getSubjectId, request.subjectId())
                .eq(InterviewQuestion::getDifficulty, request.difficulty())
                .eq(InterviewQuestion::getStatus, 1));
        Collections.shuffle(bank);
        int take = Math.min(request.count(), bank.size());

        List<InterviewSnapshot.Question> questions = new ArrayList<>();
        for (int i = 0; i < take; i++) {
            InterviewQuestion item = bank.get(i);
            questions.add(snapshotQuestion(i + 1, item.getId(), item.getContent(),
                    item.getReferenceAnswer(), "bank"));
        }
        int shortfall = request.count() - take;
        if (shortfall > 0) {
            List<AiInterviewService.GeneratedQuestion> generated;
            try {
                generated = aiInterviewService.generateQuestions(
                        subject.name(), request.difficulty(), shortfall);
            } catch (RuntimeException ex) {
                log.warn("AI 补生成面试题失败 subjectId={} shortfall={}", request.subjectId(), shortfall, ex);
                throw new BizException(ErrorCode.QUESTION_INSUFFICIENT);
            }
            int order = take;
            for (AiInterviewService.GeneratedQuestion item : generated) {
                order++;
                questions.add(snapshotQuestion(order, null, item.content(), item.referenceAnswer(), "ai"));
            }
            // AI 产出不足视为可出题数量不足（questionCount 须与请求一致）
            if (questions.size() < request.count()) {
                throw new BizException(ErrorCode.QUESTION_INSUFFICIENT);
            }
        }

        String sessionId = UUID.randomUUID().toString();
        InterviewSnapshot snapshot = new InterviewSnapshot();
        snapshot.setStudentId(studentId);
        snapshot.setSubjectId(request.subjectId());
        snapshot.setSubjectName(subject.name());
        snapshot.setDifficulty(request.difficulty());
        snapshot.setQuestionCount(request.count());
        snapshot.setStartedAt(ShanghaiTime.nowUtc().toString());
        snapshot.setQuestions(questions);
        saveSnapshot(sessionId, snapshot);

        List<InterviewStartResponse.QuestionItem> items = questions.stream()
                .map(question -> new InterviewStartResponse.QuestionItem(
                        question.getOrder(), request.subjectId(), request.difficulty(),
                        question.getContent(), question.getSource()))
                .toList();
        return new InterviewStartResponse(sessionId, items, request.count());
    }

    // ===================== P-I03 SSE 逐题评分 =====================

    @Override
    public SseEmitter gradeStream(long studentId, String sessionId, InterviewAnswersRequest request) {
        InterviewSnapshot snapshot = loadSnapshot(sessionId);
        if (snapshot == null || !Long.valueOf(studentId).equals(snapshot.getStudentId())) {
            throw new BizException(ErrorCode.INTERVIEW_SESSION_NOT_FOUND);
        }

        SseEmitter emitter = new SseEmitter(Duration.ofMinutes(5).toMillis());
        List<InterviewAnswerItem> answers = request.answers().stream()
                .sorted((a, b) -> Integer.compare(a.order(), b.order()))
                .toList();

        gradingExecutor.execute(() -> {
            try {
                for (InterviewAnswerItem answer : answers) {
                    gradeOne(snapshot, sessionId, answer, emitter);
                }
                emitter.complete();
            } catch (Exception ex) {
                log.warn("面试评分流异常 sessionId={}", sessionId, ex);
                emitter.completeWithError(ex);
            }
        });
        return emitter;
    }

    private void gradeOne(InterviewSnapshot snapshot, String sessionId, InterviewAnswerItem answer,
                          SseEmitter emitter) throws IOException {
        InterviewSnapshot.Question question = snapshot.getQuestions().stream()
                .filter(item -> item.getOrder() == answer.order())
                .findFirst()
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "题目不存在"));

        send(emitter, "status", Map.of("order", answer.order(), "status", "analyzing"));

        AiInterviewService.InterviewGrade grade;
        boolean degraded = false;
        try {
            send(emitter, "status", Map.of("order", answer.order(), "status", "grading"));
            grade = aiInterviewService.gradeAnswerStreaming(
                    snapshot.getSubjectName(), question.getContent(), question.getReferenceAnswer(),
                    answer.studentAnswer(),
                    token -> sendQuietly(emitter, "token", Map.of("order", answer.order(), "text", token)));
        } catch (RuntimeException ex) {
            log.warn("AI 面试评分失败，尝试降级 order={}", answer.order(), ex);
            grade = degradedGrade(question.getReferenceAnswer(), answer.studentAnswer());
            if (grade == null) {
                send(emitter, "error", Map.of("code", 20010, "message", "AI 评分暂不可用"));
                throw new BizException(ErrorCode.AI_GRADING_UNAVAILABLE);
            }
            degraded = true;
        }

        InterviewSnapshot.Grade saved = new InterviewSnapshot.Grade();
        saved.setOrder(answer.order());
        saved.setScore(BigDecimal.valueOf(grade.score()));
        saved.setFeedback(grade.feedback());
        saved.setDegraded(degraded);
        saved.setReferencePoints(grade.referencePoints());
        snapshot.getGrades().removeIf(item -> item.getOrder() == answer.order());
        snapshot.getGrades().add(saved);
        snapshot.getAnswers().removeIf(item -> item.getOrder() == answer.order());
        InterviewSnapshot.Answer savedAnswer = new InterviewSnapshot.Answer();
        savedAnswer.setOrder(answer.order());
        savedAnswer.setStudentAnswer(answer.studentAnswer());
        savedAnswer.setDurationSeconds(answer.durationSeconds());
        snapshot.getAnswers().add(savedAnswer);
        saveSnapshot(sessionId, snapshot);

        send(emitter, "grade", Map.of(
                "order", answer.order(),
                "score", grade.score(),
                "feedback", grade.feedback(),
                "degraded", degraded,
                "referencePoints", grade.referencePoints()));
    }

    /** 降级关键词判分（参考要点命中计分）；无参考要点则无法降级（返回 null）。 */
    private AiInterviewService.InterviewGrade degradedGrade(String referenceAnswer, String studentAnswer) {
        if (referenceAnswer == null || referenceAnswer.isBlank() || studentAnswer == null) {
            return null;
        }
        List<String> points = Arrays.stream(referenceAnswer.split("[，。；、,;．\\n]"))
                .map(String::trim)
                .filter(point -> point.length() >= 2)
                .distinct()
                .limit(5)
                .toList();
        if (points.isEmpty()) {
            return null;
        }
        int hits = 0;
        List<String> marked = new ArrayList<>();
        for (String point : points) {
            boolean hit = studentAnswer.contains(point);
            if (hit) {
                hits++;
            }
            marked.add(point + (hit ? " ✅" : " ❌"));
        }
        int score = Math.max(0, Math.min(10, (int) Math.round(hits * 10.0 / points.size())));
        return new AiInterviewService.InterviewGrade(
                score, "关键词判分（仅供参考）：命中 " + hits + "/" + points.size() + " 个要点", marked);
    }

    // ===================== P-I04 结束面试 =====================

    @Override
    @Transactional
    public InterviewFinishResponse finish(long studentId, String sessionId, InterviewFinishRequest request) {
        InterviewSnapshot snapshot = loadSnapshot(sessionId);
        if (snapshot == null || !Long.valueOf(studentId).equals(snapshot.getStudentId())) {
            throw new BizException(ErrorCode.INTERVIEW_SESSION_NOT_FOUND);
        }

        // 合并快照评分与最终作答（未作答题 score=0）
        Map<Integer, InterviewAnswerItem> answerByOrder = new HashMap<>();
        if (request.answers() != null) {
            request.answers().forEach(answer -> answerByOrder.put(answer.order(), answer));
        }
        Map<Integer, InterviewSnapshot.Grade> gradeByOrder = snapshot.getGrades().stream()
                .collect(Collectors.toMap(InterviewSnapshot.Grade::getOrder, item -> item, (a, b) -> a));

        List<InterviewQuestionScore> scoreRows = new ArrayList<>();
        List<String> reviewTexts = new ArrayList<>();
        int gradedCount = 0;
        BigDecimal scoreSum = BigDecimal.ZERO;
        int totalDuration = 0;
        for (InterviewSnapshot.Question question : snapshot.getQuestions()) {
            InterviewAnswerItem answer = answerByOrder.get(question.getOrder());
            InterviewSnapshot.Grade grade = gradeByOrder.get(question.getOrder());
            BigDecimal score = grade == null || grade.getScore() == null
                    ? BigDecimal.ZERO.setScale(1) : grade.getScore();
            if (grade != null && grade.getScore() != null) {
                gradedCount++;
                scoreSum = scoreSum.add(grade.getScore());
            }
            if (answer != null && answer.durationSeconds() != null) {
                totalDuration += answer.durationSeconds();
            }

            String studentAnswer = answer == null ? null : answer.studentAnswer();
            InterviewQuestionScore row = new InterviewQuestionScore();
            row.setQuestionOrder(question.getOrder());
            row.setQuestionId(question.getQuestionId());
            row.setQuestionText(question.getContent());
            row.setStudentAnswer(studentAnswer);
            row.setScore(score);
            row.setAiFeedback(grade == null ? null : toJson(Map.of(
                    "feedback", grade.getFeedback() == null ? "" : grade.getFeedback(),
                    "referencePoints", grade.getReferencePoints() == null ? List.of() : grade.getReferencePoints(),
                    "degraded", grade.isDegraded())));
            scoreRows.add(row);

            reviewTexts.add("第 " + question.getOrder() + " 题：" + question.getContent()
                    + "\n学员作答：" + (studentAnswer == null ? "（未作答）" : studentAnswer)
                    + "\n本题得分：" + score + "，点评：" + (grade == null ? "未评分" : grade.getFeedback()));
        }

        BigDecimal overallScore = gradedCount == 0
                ? BigDecimal.ZERO.setScale(1)
                : scoreSum.divide(BigDecimal.valueOf(gradedCount), 1, RoundingMode.HALF_UP);

        // 报告生成失败 → 整体 20010（快照保留，可重试结束）
        AiInterviewService.InterviewReportData reportData;
        try {
            reportData = aiInterviewService.generateReport(
                    snapshot.getSubjectName(), snapshot.getDifficulty(), snapshot.getQuestionCount(),
                    String.join("\n\n", reviewTexts));
        } catch (RuntimeException ex) {
            log.warn("面试报告生成失败 sessionId={}", sessionId, ex);
            throw new BizException(ErrorCode.AI_GRADING_UNAVAILABLE);
        }

        InterviewRecord record = new InterviewRecord();
        record.setStudentId(studentId);
        record.setSubjectId(snapshot.getSubjectId());
        record.setDifficulty(snapshot.getDifficulty());
        record.setQuestionCount(snapshot.getQuestionCount());
        record.setOverallScore(overallScore);
        record.setTotalDuration(totalDuration);
        record.setStartedAt(LocalDateTime.parse(snapshot.getStartedAt()));
        record.setCompletedAt(ShanghaiTime.nowUtc());
        recordMapper.insert(record);
        for (InterviewQuestionScore row : scoreRows) {
            row.setInterviewRecordId(record.getId());
            scoreMapper.insert(row);
        }

        InterviewReport report = new InterviewReport();
        report.setInterviewRecordId(record.getId());
        report.setRadarJson(toJson(reportData.dimensions()));
        report.setStrengths(toJson(reportData.strengths()));
        report.setWeaknesses(toJson(reportData.weaknesses()));
        report.setSuggestions(toJson(reportData.suggestions()));
        report.setImprovementCardsJson(toJson(reportData.improvementCards()));
        reportMapper.insert(report);

        redisTemplate.delete(RedisKeys.interviewTemp(sessionId));
        return new InterviewFinishResponse(report.getId(), overallScore);
    }

    // ===================== P-I05 报告详情 / P-I06 重新生成 =====================

    @Override
    public InterviewReportResponse reportDetail(long studentId, long reportId) {
        InterviewReport report = reportMapper.selectById(reportId);
        if (report == null || !Long.valueOf(studentId).equals(ownerStudentId(report.getInterviewRecordId()))) {
            throw new BizException(ErrorCode.NOT_FOUND, "面试报告不存在");
        }
        return buildReportResponse(report);
    }

    @Override
    @Transactional
    public InterviewReportResponse regenerate(long studentId, long reportId) {
        InterviewReport report = reportMapper.selectById(reportId);
        if (report == null || !Long.valueOf(studentId).equals(ownerStudentId(report.getInterviewRecordId()))) {
            throw new BizException(ErrorCode.NOT_FOUND, "面试报告不存在");
        }
        InterviewRecord record = recordMapper.selectById(report.getInterviewRecordId());
        List<InterviewQuestionScore> scores = scoreMapper.selectList(Wrappers.<InterviewQuestionScore>lambdaQuery()
                .eq(InterviewQuestionScore::getInterviewRecordId, record.getId())
                .orderByAsc(InterviewQuestionScore::getQuestionOrder));

        String subjectName = subjectName(record.getSubjectId());
        String reviewsText = scores.stream()
                .map(row -> "第 " + row.getQuestionOrder() + " 题：" + row.getQuestionText()
                        + "\n学员作答：" + (row.getStudentAnswer() == null ? "（未作答）" : row.getStudentAnswer())
                        + "\n本题得分：" + row.getScore())
                .collect(Collectors.joining("\n\n"));

        AiInterviewService.InterviewReportData data;
        try {
            data = aiInterviewService.generateReport(subjectName, record.getDifficulty(),
                    record.getQuestionCount(), reviewsText);
        } catch (RuntimeException ex) {
            log.warn("面试报告重新生成失败 reportId={}", reportId, ex);
            throw new BizException(ErrorCode.AI_GRADING_UNAVAILABLE);
        }

        report.setRadarJson(toJson(data.dimensions()));
        report.setStrengths(toJson(data.strengths()));
        report.setWeaknesses(toJson(data.weaknesses()));
        report.setSuggestions(toJson(data.suggestions()));
        report.setImprovementCardsJson(toJson(data.improvementCards()));
        reportMapper.updateById(report);
        return buildReportResponse(report);
    }

    // ===================== P-I07 记录 / P-I08 统计 =====================

    @Override
    public PageResult<InterviewRecordPageItem> records(long studentId, int page, int pageSize) {
        int safePage = Math.max(page, 1);
        int safeSize = pageSize <= 0 ? 10 : Math.min(pageSize, 100);
        var result = recordMapper.selectPage(new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(safePage, safeSize),
                Wrappers.<InterviewRecord>lambdaQuery()
                        .eq(InterviewRecord::getStudentId, studentId)
                        .orderByDesc(InterviewRecord::getCreatedAt));

        Map<Long, String> subjectNames = subjectNameMap();
        List<Long> recordIds = result.getRecords().stream().map(InterviewRecord::getId).toList();
        java.util.Set<Long> reportedIds = recordIds.isEmpty() ? java.util.Set.of()
                : reportMapper.selectList(Wrappers.<InterviewReport>lambdaQuery()
                        .in(InterviewReport::getInterviewRecordId, recordIds))
                        .stream().map(InterviewReport::getInterviewRecordId).collect(Collectors.toSet());

        List<InterviewRecordPageItem> items = result.getRecords().stream()
                .map(record -> new InterviewRecordPageItem(
                        record.getId(),
                        record.getSubjectId(),
                        subjectNames.get(record.getSubjectId()),
                        record.getDifficulty(),
                        record.getQuestionCount(),
                        record.getOverallScore(),
                        record.getTotalDuration(),
                        record.getCompletedAt() == null ? null : record.getCompletedAt().toString(),
                        reportedIds.contains(record.getId())))
                .toList();
        return new PageResult<>(items, result.getTotal(), safePage, safeSize);
    }

    @Override
    public InterviewStatsResponse stats(long studentId) {
        List<InterviewRecord> records = recordMapper.selectList(Wrappers.<InterviewRecord>lambdaQuery()
                .eq(InterviewRecord::getStudentId, studentId));
        long total = records.size();
        BigDecimal avg = BigDecimal.ZERO;
        BigDecimal max = BigDecimal.ZERO;
        long duration = 0;
        List<BigDecimal> scores = records.stream()
                .map(InterviewRecord::getOverallScore)
                .filter(score -> score != null)
                .toList();
        if (!scores.isEmpty()) {
            BigDecimal sum = scores.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
            avg = sum.divide(BigDecimal.valueOf(scores.size()), 1, RoundingMode.HALF_UP);
            max = scores.stream().max(BigDecimal::compareTo).orElse(BigDecimal.ZERO);
        }
        for (InterviewRecord record : records) {
            if (record.getTotalDuration() != null) {
                duration += record.getTotalDuration();
            }
        }
        return new InterviewStatsResponse(total, avg, max, duration);
    }

    // ===================== 内部工具 =====================

    private InterviewReportResponse buildReportResponse(InterviewReport report) {
        InterviewRecord record = recordMapper.selectById(report.getInterviewRecordId());
        if (record == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "面试报告不存在");
        }

        // 趋势：与时间上一条面试对比（不限学科；无上一条为 null，Q5）
        BigDecimal trendDelta = null;
        InterviewRecord previous = recordMapper.selectOne(Wrappers.<InterviewRecord>lambdaQuery()
                .eq(InterviewRecord::getStudentId, record.getStudentId())
                .lt(InterviewRecord::getCreatedAt, record.getCreatedAt())
                .orderByDesc(InterviewRecord::getCreatedAt)
                .last("LIMIT 1"));
        if (previous != null && previous.getOverallScore() != null && record.getOverallScore() != null) {
            trendDelta = record.getOverallScore().subtract(previous.getOverallScore()).setScale(1, RoundingMode.HALF_UP);
        }

        List<InterviewQuestionScore> scores = scoreMapper.selectList(Wrappers.<InterviewQuestionScore>lambdaQuery()
                .eq(InterviewQuestionScore::getInterviewRecordId, record.getId())
                .orderByAsc(InterviewQuestionScore::getQuestionOrder));
        long snapshotCount = scores.stream().filter(row -> row.getQuestionId() == null).count();
        Integer aiCoverage = scores.isEmpty() ? 0
                : (int) Math.round(snapshotCount * 100.0 / scores.size());

        List<InterviewReportResponse.QuestionReview> reviews = scores.stream()
                .map(row -> {
                    String feedback = null;
                    if (row.getAiFeedback() != null) {
                        try {
                            feedback = objectMapper.readTree(row.getAiFeedback()).path("feedback").asText(null);
                        } catch (IOException ignored) {
                            feedback = row.getAiFeedback();
                        }
                    }
                    return new InterviewReportResponse.QuestionReview(
                            row.getQuestionOrder(), row.getQuestionText(), row.getStudentAnswer(),
                            row.getScore(), feedback, row.getStudentAnswer() != null);
                })
                .toList();

        return new InterviewReportResponse(
                record.getOverallScore(),
                trendDelta,
                parseJson(report.getRadarJson(), new TypeReference<LinkedHashMap<String, Integer>>() {}),
                parseJson(report.getStrengths(), new TypeReference<List<String>>() {}),
                parseJson(report.getWeaknesses(), new TypeReference<List<InterviewReportResponse.Weakness>>() {}),
                parseJson(report.getSuggestions(), new TypeReference<List<String>>() {}),
                parseJson(report.getImprovementCardsJson(), new TypeReference<List<InterviewReportResponse.ImproveCard>>() {}),
                reviews,
                aiCoverage,
                record.getId(),
                record.getSubjectId(),
                subjectName(record.getSubjectId()),
                record.getDifficulty(),
                record.getCompletedAt() == null ? null : record.getCompletedAt().toString()
        );
    }

    private Long ownerStudentId(Long recordId) {
        InterviewRecord record = recordMapper.selectById(recordId);
        return record == null ? null : record.getStudentId();
    }

    private String subjectName(Long subjectId) {
        return subjectNameMap().get(subjectId);
    }

    private Map<Long, String> subjectNameMap() {
        return subjectDirectoryService.listCards().stream()
                .collect(Collectors.toMap(SubjectCard::id, SubjectCard::name, (a, b) -> a));
    }

    private static InterviewSnapshot.Question snapshotQuestion(int order, Long questionId, String content,
                                                               String referenceAnswer, String source) {
        InterviewSnapshot.Question question = new InterviewSnapshot.Question();
        question.setOrder(order);
        question.setQuestionId(questionId);
        question.setContent(content);
        question.setReferenceAnswer(referenceAnswer);
        question.setSource(source);
        return question;
    }

    private void saveSnapshot(String sessionId, InterviewSnapshot snapshot) {
        try {
            redisTemplate.opsForValue().set(
                    RedisKeys.interviewTemp(sessionId), objectMapper.writeValueAsString(snapshot), SNAPSHOT_TTL);
        } catch (IOException ex) {
            throw new IllegalStateException("面试快照保存失败", ex);
        }
    }

    private InterviewSnapshot loadSnapshot(String sessionId) {
        String json = redisTemplate.opsForValue().get(RedisKeys.interviewTemp(sessionId));
        if (json == null) {
            return null;
        }
        try {
            return objectMapper.readValue(json, InterviewSnapshot.class);
        } catch (IOException ex) {
            log.warn("面试快照解析失败 sessionId={}", sessionId, ex);
            return null;
        }
    }

    private long readQuotaUsed(long studentId) {
        String value = redisTemplate.opsForValue().get(RedisKeys.interviewQuota(studentId));
        if (value == null) {
            return 0L;
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException ex) {
            return 0L;
        }
    }

    private long consumeQuota(long studentId) {
        String key = RedisKeys.interviewQuota(studentId);
        Long used = redisTemplate.opsForValue().increment(key);
        if (used != null && used == 1L) {
            redisTemplate.expire(key, ShanghaiTime.untilNextShanghaiMidnight());
        }
        return used == null ? 1L : used;
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (IOException ex) {
            throw new IllegalStateException("JSON 序列化失败", ex);
        }
    }

    private <T> T parseJson(String json, TypeReference<T> type) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(json, type);
        } catch (IOException ex) {
            log.warn("报告 JSON 解析失败", ex);
            return null;
        }
    }

    private static void send(SseEmitter emitter, String event, Object data) throws IOException {
        emitter.send(SseEmitter.event().name(event).data(data));
    }

    private static void sendQuietly(SseEmitter emitter, String event, Object data) {
        try {
            emitter.send(SseEmitter.event().name(event).data(data));
        } catch (IOException | IllegalStateException ex) {
            // 客户端断开等场景：忽略单帧失败，后续帧继续
        }
    }
}
