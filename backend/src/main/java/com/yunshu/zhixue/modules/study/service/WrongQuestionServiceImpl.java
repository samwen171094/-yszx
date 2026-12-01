package com.yunshu.zhixue.modules.study.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.common.util.ShanghaiTime;
import com.yunshu.zhixue.modules.question.entity.Question;
import com.yunshu.zhixue.modules.question.entity.QuestionOption;
import com.yunshu.zhixue.modules.question.mapper.QuestionMapper;
import com.yunshu.zhixue.modules.question.mapper.QuestionOptionMapper;
import com.yunshu.zhixue.modules.study.dto.PracticeStartResponse;
import com.yunshu.zhixue.modules.study.dto.WrongQuestionListItem;
import com.yunshu.zhixue.modules.study.dto.WrongQuestionRow;
import com.yunshu.zhixue.modules.study.dto.WrongQuestionStatsResponse;
import com.yunshu.zhixue.modules.study.entity.WrongQuestion;
import com.yunshu.zhixue.modules.study.mapper.WrongQuestionMapper;
import com.yunshu.zhixue.modules.study.mapper.WrongQuestionReadMapper;
import com.yunshu.zhixue.modules.subject.dto.StageCard;
import com.yunshu.zhixue.modules.subject.dto.SubjectCard;
import com.yunshu.zhixue.modules.subject.service.SubjectDirectoryService;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class WrongQuestionServiceImpl implements WrongQuestionService {

    private final WrongQuestionMapper wrongQuestionMapper;
    private final WrongQuestionReadMapper wrongQuestionReadMapper;
    private final QuestionMapper questionMapper;
    private final QuestionOptionMapper questionOptionMapper;
    private final PracticeService practiceService;
    private final SubjectDirectoryService subjectDirectoryService;

    public WrongQuestionServiceImpl(WrongQuestionMapper wrongQuestionMapper,
                                    WrongQuestionReadMapper wrongQuestionReadMapper,
                                    QuestionMapper questionMapper,
                                    QuestionOptionMapper questionOptionMapper,
                                    PracticeService practiceService,
                                    SubjectDirectoryService subjectDirectoryService) {
        this.wrongQuestionMapper = wrongQuestionMapper;
        this.wrongQuestionReadMapper = wrongQuestionReadMapper;
        this.questionMapper = questionMapper;
        this.questionOptionMapper = questionOptionMapper;
        this.practiceService = practiceService;
        this.subjectDirectoryService = subjectDirectoryService;
    }

    @Override
    public WrongQuestionStatsResponse stats(long studentId) {
        long total = wrongQuestionReadMapper.countByStudent(studentId);
        long toReview = wrongQuestionReadMapper.countByStudentAndStatus(studentId, 1);
        long mastered = wrongQuestionReadMapper.countByStudentAndStatus(studentId, 2);
        int masteryRate = total == 0 ? 0 : (int) Math.round(mastered * 100.0 / total);
        return new WrongQuestionStatsResponse(
                total, toReview, mastered, masteryRate, wrongQuestionReadMapper.top3Pending(studentId));
    }

    @Override
    public PageResult<WrongQuestionListItem> list(long studentId, Integer status, Integer type, Integer days,
                                                  String sort, int page, int pageSize) {
        int safePage = Math.max(page, 1);
        int safeSize = pageSize <= 0 ? 10 : Math.min(pageSize, 100);
        LocalDateTime since = days == null ? null : ShanghaiTime.nowUtc().minusDays(days);
        String safeSort = "count".equals(sort) ? "count" : "recent";

        long total = wrongQuestionReadMapper.countJoinQuestions(studentId, status, type, since);
        if (total == 0) {
            return new PageResult<>(List.of(), 0, safePage, safeSize);
        }
        List<WrongQuestionRow> rows = wrongQuestionReadMapper.pageJoinQuestions(
                studentId, status, type, since, safeSort, (long) (safePage - 1) * safeSize, safeSize);

        // 批量装配题目与选项（避免 N+1）
        List<Long> questionIds = rows.stream().map(WrongQuestionRow::getQuestionId).toList();
        Map<Long, Question> questionById = questionMapper.selectBatchIds(questionIds).stream()
                .collect(Collectors.toMap(Question::getId, Function.identity()));
        Map<Long, List<QuestionOption>> optionsByQuestion = questionOptionMapper.selectList(
                        Wrappers.<QuestionOption>lambdaQuery()
                                .in(QuestionOption::getQuestionId, questionIds)
                                .orderByAsc(QuestionOption::getSortOrder))
                .stream()
                .collect(Collectors.groupingBy(QuestionOption::getQuestionId));

        Map<Long, StageCard> stageById = subjectDirectoryService.listStages().stream()
                .collect(Collectors.toMap(StageCard::id, Function.identity()));
        Map<Long, String> subjectNameById = subjectDirectoryService.listCards().stream()
                .collect(Collectors.toMap(SubjectCard::id, SubjectCard::name));

        List<WrongQuestionListItem> items = rows.stream().map(row -> {
            Question question = questionById.get(row.getQuestionId());
            List<QuestionOption> options = optionsByQuestion.getOrDefault(row.getQuestionId(), List.of());
            StageCard stage = question == null ? null : stageById.get(question.getStageId());
            return new WrongQuestionListItem(
                    row.getId(),
                    row.getQuestionId(),
                    row.getType(),
                    row.getContent(),
                    options.stream()
                            .map(option -> new WrongQuestionListItem.QuestionOptionPair(
                                    option.getOptionKey(), option.getOptionText()))
                            .toList(),
                    assembleCorrectAnswer(row.getType(), question, options),
                    row.getUserAnswer(),
                    row.getAnalysis(),
                    row.getErrorCount(),
                    row.getCorrectedCount(),
                    row.getStatus(),
                    row.getLastWrongAt(),
                    stage == null ? null : subjectNameById.get(stage.subjectId()),
                    stage == null ? null : stage.name()
            );
        }).toList();
        return new PageResult<>(items, total, safePage, safeSize);
    }

    @Override
    public PracticeStartResponse redoStart(long studentId, List<Long> wrongIds) {
        List<Long> questionIds;
        if (wrongIds == null || wrongIds.isEmpty()) {
            // 「重做模式」入口：全部待复习错题（最近答错倒序）
            questionIds = wrongQuestionReadMapper.listPendingQuestionIds(studentId);
        } else {
            List<WrongQuestion> rows = wrongQuestionMapper.selectBatchIds(wrongIds);
            Map<Long, WrongQuestion> byId = rows.stream()
                    .filter(row -> Long.valueOf(studentId).equals(row.getStudentId()))
                    .collect(Collectors.toMap(WrongQuestion::getId, Function.identity()));
            questionIds = new ArrayList<>(wrongIds.size());
            for (Long wrongId : wrongIds) {
                WrongQuestion row = byId.get(wrongId);
                if (row == null) {
                    // 错题记录不存在或不属于本人
                    throw new BizException(ErrorCode.WRONG_QUESTION_NOT_FOUND);
                }
                questionIds.add(row.getQuestionId());
            }
        }
        // practiceId 为前端会话标识，P-W03 入参不含该字段，返回 null 由前端自生成（P-P02 路径占位不校验）
        return practiceService.startByQuestionIds(studentId, null, questionIds, "错题重做");
    }

    @Override
    public void markMastered(long studentId, long wrongId) {
        WrongQuestion row = requireOwned(studentId, wrongId);
        if (Integer.valueOf(2).equals(row.getStatus())) {
            // 仅待复习可标记；已掌握为幂等空操作
            return;
        }
        if (questionMapper.selectById(row.getQuestionId()) == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "题目不存在或已删除");
        }
        row.setStatus(2);
        wrongQuestionMapper.updateById(row);
    }

    @Override
    public void remove(long studentId, long wrongId) {
        WrongQuestion row = requireOwned(studentId, wrongId);
        wrongQuestionMapper.deleteById(row.getId());
    }

    private WrongQuestion requireOwned(long studentId, long wrongId) {
        WrongQuestion row = wrongQuestionMapper.selectById(wrongId);
        if (row == null || !Long.valueOf(studentId).equals(row.getStudentId())) {
            throw new BizException(ErrorCode.WRONG_QUESTION_NOT_FOUND);
        }
        return row;
    }

    /** 正确答案组装（P-W02 ②）：单选=正确项标识 / 多选=标识集合 / 判断·简答=原文。 */
    private static String assembleCorrectAnswer(Integer type, Question question, List<QuestionOption> options) {
        if (question == null) {
            return null;
        }
        if (type != null && (type == 1 || type == 2)) {
            return options.stream()
                    .filter(option -> Integer.valueOf(1).equals(option.getIsCorrect()))
                    .map(QuestionOption::getOptionKey)
                    .sorted()
                    .collect(Collectors.joining());
        }
        return question.getAnswer();
    }
}
