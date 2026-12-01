package com.yunshu.zhixue.modules.question.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.question.dto.QuestionBrowseDetail;
import com.yunshu.zhixue.modules.question.dto.QuestionBrowseItem;
import com.yunshu.zhixue.modules.question.entity.Question;
import com.yunshu.zhixue.modules.question.entity.QuestionOption;
import com.yunshu.zhixue.modules.question.mapper.QuestionMapper;
import com.yunshu.zhixue.modules.question.mapper.QuestionOptionMapper;
import com.yunshu.zhixue.modules.study.dto.QuestionPracticeRow;
import com.yunshu.zhixue.modules.study.service.PracticeStatsService;
import com.yunshu.zhixue.modules.study.service.WrongQuestionReadService;
import com.yunshu.zhixue.modules.subject.dto.StageCard;
import com.yunshu.zhixue.modules.subject.dto.SubjectCard;
import com.yunshu.zhixue.modules.subject.service.SubjectDirectoryService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class QuestionBrowseServiceImpl implements QuestionBrowseService {

    private final QuestionMapper questionMapper;
    private final QuestionOptionMapper questionOptionMapper;
    private final PracticeStatsService practiceStatsService;
    private final WrongQuestionReadService wrongQuestionReadService;
    private final SubjectDirectoryService subjectDirectoryService;

    public QuestionBrowseServiceImpl(QuestionMapper questionMapper,
                                     QuestionOptionMapper questionOptionMapper,
                                     PracticeStatsService practiceStatsService,
                                     WrongQuestionReadService wrongQuestionReadService,
                                     SubjectDirectoryService subjectDirectoryService) {
        this.questionMapper = questionMapper;
        this.questionOptionMapper = questionOptionMapper;
        this.practiceStatsService = practiceStatsService;
        this.wrongQuestionReadService = wrongQuestionReadService;
        this.subjectDirectoryService = subjectDirectoryService;
    }

    @Override
    public PageResult<QuestionBrowseItem> list(Long subjectId, Long stageId, Integer type, Integer difficulty,
                                               String keyword, int page, int pageSize) {
        int safePage = Math.max(page, 1);
        int safeSize = pageSize <= 0 ? 10 : Math.min(pageSize, 50);

        Map<Long, StageCard> stageById = subjectDirectoryService.listStages().stream()
                .collect(Collectors.toMap(StageCard::id, Function.identity()));
        Map<Long, String> subjectNameById = subjectDirectoryService.listCards().stream()
                .collect(Collectors.toMap(SubjectCard::id, SubjectCard::name));

        LambdaQueryWrapper<Question> query = Wrappers.<Question>lambdaQuery()
                .eq(Question::getStatus, 1);
        if (stageId != null) {
            query.eq(Question::getStageId, stageId);
        } else if (subjectId != null) {
            Set<Long> stageIds = subjectDirectoryService.listEnabledStages().stream()
                    .filter(stage -> subjectId.equals(stage.subjectId()))
                    .map(StageCard::id)
                    .collect(Collectors.toSet());
            if (stageIds.isEmpty()) {
                return new PageResult<>(List.of(), 0, safePage, safeSize);
            }
            query.in(Question::getStageId, stageIds);
        }
        if (type != null) {
            query.eq(Question::getType, type);
        }
        if (difficulty != null) {
            query.eq(Question::getDifficulty, difficulty);
        }
        if (keyword != null && !keyword.isBlank()) {
            query.like(Question::getContent, keyword.trim());
        }
        query.orderByDesc(Question::getId);

        Page<Question> result = questionMapper.selectPage(new Page<>(safePage, safeSize), query);

        // 批量聚合答题统计，避免逐题查询（N+1）
        List<Long> questionIds = result.getRecords().stream().map(Question::getId).toList();
        Map<Long, QuestionPracticeRow> statsById = practiceStatsService.statsByQuestions(questionIds).stream()
                .collect(Collectors.toMap(QuestionPracticeRow::getQuestionId, Function.identity()));

        return PageResult.of(result, question -> {
            StageCard stage = stageById.get(question.getStageId());
            QuestionPracticeRow stats = statsById.get(question.getId());
            long doneCount = stats == null ? 0L : stats.getDoneCount();
            Integer accuracyRate = doneCount == 0 || stats == null
                    ? null
                    : (int) Math.round(stats.getCorrectCount() * 100.0 / doneCount);
            return new QuestionBrowseItem(
                    question.getId(),
                    question.getType(),
                    question.getDifficulty(),
                    question.getContent(),
                    stage == null ? null : subjectNameById.get(stage.subjectId()),
                    stage == null ? null : stage.name(),
                    question.getTags(),
                    doneCount,
                    accuracyRate
            );
        });
    }

    @Override
    public QuestionBrowseDetail detail(long questionId, Long studentId, boolean includeAnswer) {
        if (includeAnswer && studentId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        Question question = questionMapper.selectById(questionId);
        if (question == null || !Integer.valueOf(1).equals(question.getStatus())) {
            throw new BizException(ErrorCode.NOT_FOUND, "题目不存在或已下架");
        }

        List<QuestionBrowseDetail.QuestionBrowseOption> options =
                questionOptionMapper.selectList(Wrappers.<QuestionOption>lambdaQuery()
                                .eq(QuestionOption::getQuestionId, questionId)
                                .orderByAsc(QuestionOption::getSortOrder))
                        .stream()
                        .map(option -> new QuestionBrowseDetail.QuestionBrowseOption(
                                option.getOptionKey(), option.getOptionText()))
                        .toList();

        StageCard stage = subjectDirectoryService.listStages().stream()
                .filter(item -> item.id().equals(question.getStageId()))
                .findFirst()
                .orElse(null);
        String subjectName = stage == null ? null : subjectDirectoryService.listCards().stream()
                .filter(item -> item.id().equals(stage.subjectId()))
                .map(SubjectCard::name)
                .findFirst()
                .orElse(null);

        boolean withAnswer = includeAnswer && studentId != null;
        return new QuestionBrowseDetail(
                question.getId(),
                question.getType(),
                question.getDifficulty(),
                question.getContent(),
                options,
                question.getTags(),
                subjectName,
                stage == null ? null : stage.name(),
                withAnswer ? question.getAnswer() : null,
                withAnswer ? question.getAnalysis() : null,
                withAnswer ? wrongQuestionReadService.existsByStudentAndQuestion(studentId, questionId) : null
        );
    }
}
