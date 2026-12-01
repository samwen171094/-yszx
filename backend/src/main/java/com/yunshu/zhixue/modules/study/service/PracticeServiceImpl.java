package com.yunshu.zhixue.modules.study.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.util.ShanghaiTime;
import com.yunshu.zhixue.modules.ai.service.AiGradingResult;
import com.yunshu.zhixue.modules.ai.service.AiGradingService;
import com.yunshu.zhixue.modules.question.entity.Question;
import com.yunshu.zhixue.modules.question.entity.QuestionOption;
import com.yunshu.zhixue.modules.question.mapper.QuestionMapper;
import com.yunshu.zhixue.modules.question.mapper.QuestionOptionMapper;
import com.yunshu.zhixue.modules.study.dto.PracticeAiFeedback;
import com.yunshu.zhixue.modules.study.dto.PracticeAnswerItem;
import com.yunshu.zhixue.modules.study.dto.PracticeOptionItem;
import com.yunshu.zhixue.modules.study.dto.PracticeQuestionItem;
import com.yunshu.zhixue.modules.study.dto.PracticeResultItem;
import com.yunshu.zhixue.modules.study.dto.PracticeStartRequest;
import com.yunshu.zhixue.modules.study.dto.PracticeStartResponse;
import com.yunshu.zhixue.modules.study.dto.PracticeSubmitRequest;
import com.yunshu.zhixue.modules.study.dto.PracticeSubmitResponse;
import com.yunshu.zhixue.modules.study.entity.PracticeRecord;
import com.yunshu.zhixue.modules.study.entity.WrongQuestion;
import com.yunshu.zhixue.modules.study.mapper.PracticeRecordMapper;
import com.yunshu.zhixue.modules.study.mapper.WrongQuestionMapper;
import com.yunshu.zhixue.modules.study.mapper.WrongQuestionReadMapper;
import com.yunshu.zhixue.modules.subject.dto.StageCard;
import com.yunshu.zhixue.modules.subject.service.SubjectDirectoryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 刷题实现（P-P01/P-P02）：
 * 组卷不含答案；客观题服务端判定；简答 AI 批改（未配置/失败降级关键词判分）；
 * 作答明细落 practice_record；错题 upsert（Q1 口径：答错回退待复习并归零连续答对）。
 */
@Service
public class PracticeServiceImpl implements PracticeService {

    private static final Logger log = LoggerFactory.getLogger(PracticeServiceImpl.class);
    private static final int DEFAULT_COUNT = 50;
    private static final int TYPE_SINGLE = 1;
    private static final int TYPE_MULTIPLE = 2;
    private static final int TYPE_JUDGE = 3;
    private static final int TYPE_SHORT = 4;

    private final QuestionMapper questionMapper;
    private final QuestionOptionMapper questionOptionMapper;
    private final PracticeRecordMapper practiceRecordMapper;
    private final WrongQuestionMapper wrongQuestionMapper;
    private final WrongQuestionReadMapper wrongQuestionReadMapper;
    private final SubjectDirectoryService subjectDirectoryService;
    private final AiGradingService aiGradingService;

    public PracticeServiceImpl(QuestionMapper questionMapper,
                               QuestionOptionMapper questionOptionMapper,
                               PracticeRecordMapper practiceRecordMapper,
                               WrongQuestionMapper wrongQuestionMapper,
                               WrongQuestionReadMapper wrongQuestionReadMapper,
                               SubjectDirectoryService subjectDirectoryService,
                               AiGradingService aiGradingService) {
        this.questionMapper = questionMapper;
        this.questionOptionMapper = questionOptionMapper;
        this.practiceRecordMapper = practiceRecordMapper;
        this.wrongQuestionMapper = wrongQuestionMapper;
        this.wrongQuestionReadMapper = wrongQuestionReadMapper;
        this.subjectDirectoryService = subjectDirectoryService;
        this.aiGradingService = aiGradingService;
    }

    // ===================== P-P01 组卷 =====================

    @Override
    public PracticeStartResponse start(long studentId, PracticeStartRequest request) {
        List<Question> pool = buildPool(studentId, request);
        if (pool.isEmpty()) {
            throw new BizException(ErrorCode.QUESTION_INSUFFICIENT);
        }

        String title = resolveTitle(request);
        List<Question> selected;
        if ("question".equals(request.source())) {
            selected = pool;
        } else {
            int limit = request.count() == null ? DEFAULT_COUNT : request.count();
            // 候选不足时按实际数量出卷
            selected = pool.subList(0, Math.min(limit, pool.size()));
        }

        Map<Long, List<QuestionOption>> optionsByQuestion = loadOptions(
                selected.stream().map(Question::getId).toList());
        List<PracticeQuestionItem> items = selected.stream()
                .map(question -> toQuestionItem(question, optionsByQuestion.get(question.getId())))
                .toList();
        return new PracticeStartResponse(request.practiceId(), title, items);
    }

    private List<Question> buildPool(long studentId, PracticeStartRequest request) {
        List<Question> pool;
        switch (request.source()) {
            case "question" -> {
                if (request.questionId() == null) {
                    throw new BizException(ErrorCode.PARAM_INVALID, "缺少题目 ID");
                }
                Question question = questionMapper.selectById(request.questionId());
                if (question == null || !Integer.valueOf(1).equals(question.getStatus())) {
                    throw new BizException(ErrorCode.NOT_FOUND, "题目不存在或已下架");
                }
                pool = List.of(question);
            }
            case "subject" -> pool = buildSubjectPool(request);
            case "wrong_redo" -> pool = buildWrongRedoPool(studentId);
            default -> throw new BizException(ErrorCode.PARAM_INVALID, "练习来源不合法");
        }

        // 题型/难度筛选
        if (request.type() != null) {
            pool = pool.stream().filter(q -> request.type().equals(q.getType())).toList();
        }
        if (request.difficulty() != null) {
            pool = pool.stream().filter(q -> request.difficulty().equals(q.getDifficulty())).toList();
        }
        return pool;
    }

    private List<Question> buildSubjectPool(PracticeStartRequest request) {
        if (request.stageId() != null) {
            return questionMapper.selectList(Wrappers.<Question>lambdaQuery()
                    .eq(Question::getStageId, request.stageId())
                    .eq(Question::getStatus, 1)
                    .orderByAsc(Question::getId));
        }
        if (request.subjectId() != null) {
            Set<Long> stageIds = subjectDirectoryService.listEnabledStages().stream()
                    .filter(stage -> request.subjectId().equals(stage.subjectId()))
                    .map(StageCard::id)
                    .collect(Collectors.toSet());
            if (stageIds.isEmpty()) {
                return List.of();
            }
            return questionMapper.selectList(Wrappers.<Question>lambdaQuery()
                    .in(Question::getStageId, stageIds)
                    .eq(Question::getStatus, 1)
                    .orderByAsc(Question::getId));
        }
        // 综合练习：全部已上架题目
        return questionMapper.selectList(Wrappers.<Question>lambdaQuery()
                .eq(Question::getStatus, 1)
                .orderByAsc(Question::getId));
    }

    private List<Question> buildWrongRedoPool(long studentId) {
        List<Long> questionIds = wrongQuestionReadMapper.listQuestionIdsByStudent(studentId);
        if (questionIds.isEmpty()) {
            return List.of();
        }
        return questionMapper.selectList(Wrappers.<Question>lambdaQuery()
                .in(Question::getId, questionIds)
                .eq(Question::getStatus, 1)
                .orderByAsc(Question::getId));
    }

    private String resolveTitle(PracticeStartRequest request) {
        return switch (request.source()) {
            case "wrong_redo" -> "错题重做";
            case "question" -> "单题练习";
            default -> {
                if (request.stageId() != null) {
                    yield subjectDirectoryService.listStages().stream()
                            .filter(stage -> request.stageId().equals(stage.id()))
                            .map(StageCard::name)
                            .findFirst()
                            .orElse("阶段练习");
                }
                if (request.subjectId() != null) {
                    yield subjectDirectoryService.listCards().stream()
                            .filter(subject -> request.subjectId().equals(subject.id()))
                            .map(subject -> subject.name())
                            .findFirst()
                            .orElse("学科学习");
                }
                yield "综合练习";
            }
        };
    }

    @Override
    public PracticeStartResponse startByQuestionIds(long studentId, String practiceId,
                                                    Collection<Long> questionIds, String title) {
        if (questionIds == null || questionIds.isEmpty()) {
            throw new BizException(ErrorCode.QUESTION_INSUFFICIENT);
        }
        Map<Long, Question> questionById = questionMapper.selectBatchIds(questionIds).stream()
                .filter(question -> Integer.valueOf(1).equals(question.getStatus()))
                .collect(Collectors.toMap(Question::getId, Function.identity()));
        // 按传入顺序组卷（错题重做的题序由调用方决定），剔除已下架/已删除题目
        List<Question> selected = questionIds.stream()
                .distinct()
                .map(questionById::get)
                .filter(java.util.Objects::nonNull)
                .toList();
        if (selected.isEmpty()) {
            throw new BizException(ErrorCode.QUESTION_INSUFFICIENT);
        }

        Map<Long, List<QuestionOption>> optionsByQuestion = loadOptions(
                selected.stream().map(Question::getId).toList());
        List<PracticeQuestionItem> items = selected.stream()
                .map(question -> toQuestionItem(question, optionsByQuestion.get(question.getId())))
                .toList();
        return new PracticeStartResponse(practiceId, title, items);
    }

    private PracticeQuestionItem toQuestionItem(Question question, List<QuestionOption> options) {
        // 判断题 options 为空数组，由前端按「正确 / 错误」渲染
        if (Integer.valueOf(TYPE_JUDGE).equals(question.getType()) || options == null) {
            return new PracticeQuestionItem(question.getId(), question.getType(), question.getDifficulty(),
                    question.getContent(), List.of());
        }
        List<PracticeOptionItem> optionItems = options.stream()
                .map(option -> new PracticeOptionItem(option.getOptionKey(), option.getOptionText()))
                .toList();
        return new PracticeQuestionItem(question.getId(), question.getType(), question.getDifficulty(),
                question.getContent(), optionItems);
    }

    private Map<Long, List<QuestionOption>> loadOptions(Collection<Long> questionIds) {
        if (questionIds == null || questionIds.isEmpty()) {
            return Map.of();
        }
        return questionOptionMapper.selectList(Wrappers.<QuestionOption>lambdaQuery()
                        .in(QuestionOption::getQuestionId, questionIds)
                        .orderByAsc(QuestionOption::getSortOrder))
                .stream()
                .collect(Collectors.groupingBy(QuestionOption::getQuestionId));
    }

    // ===================== P-P02 判分 =====================

    @Override
    public PracticeSubmitResponse submit(long studentId, String practiceId, PracticeSubmitRequest request) {
        int mode = request.mode() == null ? 1 : request.mode();
        List<PracticeAnswerItem> answers = request.answers();
        for (PracticeAnswerItem item : answers) {
            if (item.answer() == null || item.answer().isBlank()) {
                throw new BizException(ErrorCode.PARAM_INVALID, "作答不能为空");
            }
        }

        List<Long> questionIds = answers.stream().map(PracticeAnswerItem::questionId).toList();
        Map<Long, Question> questionById = questionMapper.selectBatchIds(questionIds).stream()
                .collect(Collectors.toMap(Question::getId, Function.identity()));
        if (questionById.size() != questionIds.stream().distinct().count()) {
            throw new BizException(ErrorCode.NOT_FOUND, "作答中包含已不存在的题目，请重新开始练习");
        }
        Map<Long, List<QuestionOption>> optionsByQuestion = loadOptions(questionIds);

        LocalDateTime now = ShanghaiTime.nowUtc();
        List<PracticeResultItem> results = new ArrayList<>(answers.size());
        for (PracticeAnswerItem item : answers) {
            Question question = questionById.get(item.questionId());
            List<QuestionOption> options = optionsByQuestion.get(question.getId());
            Graded graded = grade(question, options, item.answer());

            // 作答明细（不存作答快照）
            PracticeRecord record = new PracticeRecord();
            record.setStudentId(studentId);
            record.setQuestionId(question.getId());
            record.setMode(mode);
            record.setIsCorrect(graded.correct() ? 1 : 0);
            record.setDurationSeconds(item.durationSeconds());
            record.setPracticedAt(now);
            practiceRecordMapper.insert(record);

            // 错题 upsert
            upsertWrongQuestion(studentId, question.getId(), graded.correct(), item.answer(), now);

            results.add(new PracticeResultItem(
                    question.getId(),
                    question.getType(),
                    graded.correct(),
                    graded.score(),
                    graded.correctAnswerDisplay(),
                    question.getAnalysis(),
                    graded.aiFeedback(),
                    graded.degraded()
            ));
        }
        return new PracticeSubmitResponse(results);
    }

    /** 客观题代码判定；简答 AI 批改（失败降级关键词判分）。 */
    private Graded grade(Question question, List<QuestionOption> options, String userAnswer) {
        Integer type = question.getType();
        if (type == null) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "题目题型配置异常，无法判分");
        }
        return switch (type) {
            case TYPE_SINGLE -> gradeSingle(question, options, userAnswer.trim());
            case TYPE_MULTIPLE -> gradeMultiple(question, options, userAnswer.trim());
            case TYPE_JUDGE -> gradeJudge(question, userAnswer.trim());
            case TYPE_SHORT -> gradeShort(question, userAnswer);
            default -> throw new BizException(ErrorCode.INTERNAL_ERROR, "题目题型配置异常，无法判分");
        };
    }

    private Graded gradeSingle(Question question, List<QuestionOption> options, String userAnswer) {
        String correctKey = correctKeys(options);
        if (correctKey.length() != 1) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "题目答案配置异常，无法判分");
        }
        boolean correct = correctKey.equalsIgnoreCase(userAnswer);
        return gradedObjective(correct, correctKey);
    }

    private Graded gradeMultiple(Question question, List<QuestionOption> options, String userAnswer) {
        String correctKeys = correctKeys(options);
        if (correctKeys.isEmpty()) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "题目答案配置异常，无法判分");
        }
        Set<String> userKeys = parseKeys(userAnswer);
        Set<String> rightKeys = parseKeys(correctKeys);
        boolean correct = userKeys.equals(rightKeys);
        return gradedObjective(correct, correctKeys);
    }

    private Graded gradeJudge(Question question, String userAnswer) {
        String correct = question.getAnswer() == null ? "" : question.getAnswer().trim();
        if (!"正确".equals(correct) && !"错误".equals(correct)) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "判断题答案配置异常，无法判分");
        }
        boolean isCorrect = correct.equals(userAnswer);
        return gradedObjective(isCorrect, correct);
    }

    /** 简答：AI 批改（score>=6 通过）；未配置/调用失败降级关键词判分并标 degraded。 */
    private Graded gradeShort(Question question, String userAnswer) {
        String reference = question.getAnswer();
        if (reference == null || reference.isBlank()) {
            // 无参考答案确实无法批改（P-P02 ②）
            throw new BizException(ErrorCode.AI_GRADING_UNAVAILABLE);
        }
        try {
            AiGradingResult ai = aiGradingService.gradeShortAnswer(question.getContent(), reference, userAnswer);
            boolean correct = ai.score() >= 6;
            PracticeAiFeedback feedback = new PracticeAiFeedback(ai.score(), ai.feedback(), ai.keyPoints(), reference);
            return new Graded(correct, ai.score(), reference, feedback, null);
        } catch (IllegalArgumentException ex) {
            throw new BizException(ErrorCode.AI_GRADING_UNAVAILABLE);
        } catch (RuntimeException ex) {
            log.warn("AI 批改失败，降级关键词判分 questionId={}", question.getId(), ex);
            return degradedKeywordGrade(reference, userAnswer);
        }
    }

    /** 降级判分：参考答案拆关键要点按命中计分，要点以 ✓/✗ 前缀标记（P-P02 ②）。 */
    private Graded degradedKeywordGrade(String reference, String userAnswer) {
        List<String> points = splitKeyPoints(reference);
        int hits = 0;
        List<String> marked = new ArrayList<>(points.size());
        for (String point : points) {
            boolean hit = userAnswer.contains(point);
            if (hit) {
                hits++;
            }
            marked.add((hit ? "✓ " : "✗ ") + point);
        }
        int score = points.isEmpty() ? 0 : (int) Math.round(hits * 10.0 / points.size());
        score = Math.max(0, Math.min(10, score));
        PracticeAiFeedback feedback = new PracticeAiFeedback(
                score,
                "关键词判分（仅供参考）：命中 " + hits + "/" + points.size() + " 个关键要点",
                marked,
                reference);
        return new Graded(score >= 6, score, reference, feedback, true);
    }

    private static List<String> splitKeyPoints(String reference) {
        return Arrays.stream(reference.split("[，。；、,;．\\n]"))
                .map(String::trim)
                .filter(point -> point.length() >= 2)
                .distinct()
                .limit(5)
                .toList();
    }

    private static Graded gradedObjective(boolean correct, String correctAnswerDisplay) {
        return new Graded(correct, correct ? 10 : 0, correctAnswerDisplay, null, null);
    }

    private static String correctKeys(List<QuestionOption> options) {
        if (options == null) {
            return "";
        }
        return options.stream()
                .filter(option -> Integer.valueOf(1).equals(option.getIsCorrect()))
                .map(QuestionOption::getOptionKey)
                .sorted()
                .collect(Collectors.joining());
    }

    /** 多选作答解析：兼容 "ABD" / "A,B,D" / "A B D"。 */
    private static Set<String> parseKeys(String answer) {
        return answer.chars()
                .mapToObj(ch -> String.valueOf((char) ch).toUpperCase())
                .filter(ch -> ch.matches("[A-F]"))
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    /** 错题 upsert（Q1）：答错回退待复习并归零连续答对；连续 3 次答对置已掌握。 */
    private void upsertWrongQuestion(long studentId, long questionId, boolean correct, String userAnswer,
                                     LocalDateTime now) {
        WrongQuestion existing = wrongQuestionMapper.selectOne(Wrappers.<WrongQuestion>lambdaQuery()
                .eq(WrongQuestion::getStudentId, studentId)
                .eq(WrongQuestion::getQuestionId, questionId));

        if (!correct) {
            if (existing == null) {
                WrongQuestion wrong = new WrongQuestion();
                wrong.setStudentId(studentId);
                wrong.setQuestionId(questionId);
                wrong.setErrorCount(1);
                wrong.setCorrectedCount(0);
                wrong.setStatus(1);
                wrong.setLastWrongAt(now);
                wrong.setLastAnswer(userAnswer);
                wrongQuestionMapper.insert(wrong);
            } else {
                existing.setErrorCount(existing.getErrorCount() + 1);
                existing.setCorrectedCount(0);
                existing.setStatus(1);
                existing.setLastWrongAt(now);
                existing.setLastAnswer(userAnswer);
                wrongQuestionMapper.updateById(existing);
            }
            return;
        }

        if (existing != null) {
            int corrected = existing.getCorrectedCount() + 1;
            existing.setCorrectedCount(corrected);
            if (corrected >= 3) {
                existing.setStatus(2);
            }
            wrongQuestionMapper.updateById(existing);
        }
    }

    /** 判分结果内部载体。 */
    private record Graded(boolean correct, int score, String correctAnswerDisplay,
                          PracticeAiFeedback aiFeedback, Boolean degraded) {
    }
}
