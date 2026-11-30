package com.yunshu.zhixue.modules.interviewbank.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.common.util.ShanghaiTime;
import com.yunshu.zhixue.modules.interviewbank.dto.InterviewQuestionDetailResponse;
import com.yunshu.zhixue.modules.interviewbank.dto.InterviewQuestionListItem;
import com.yunshu.zhixue.modules.interviewbank.dto.InterviewQuestionRequest;
import com.yunshu.zhixue.modules.interviewbank.entity.InterviewQuestion;
import com.yunshu.zhixue.modules.interviewbank.mapper.InterviewQuestionMapper;
import com.yunshu.zhixue.modules.subject.dto.SubjectCard;
import com.yunshu.zhixue.modules.subject.service.SubjectDirectoryService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class InterviewQuestionServiceImpl implements InterviewQuestionService {

    private static final int SOURCE_MANUAL = 2;

    private final InterviewQuestionMapper interviewQuestionMapper;
    private final SubjectDirectoryService subjectDirectoryService;

    public InterviewQuestionServiceImpl(InterviewQuestionMapper interviewQuestionMapper,
                                        SubjectDirectoryService subjectDirectoryService) {
        this.interviewQuestionMapper = interviewQuestionMapper;
        this.subjectDirectoryService = subjectDirectoryService;
    }

    @Override
    public PageResult<InterviewQuestionListItem> list(String keyword, Long subjectId, String topic,
                                                      Integer difficulty, boolean unclassified,
                                                      int page, int pageSize) {
        int safePage = Math.max(page, 1);
        int safeSize = pageSize <= 0 ? 10 : Math.min(pageSize, 100);
        String normalizedTopic = trimToNull(topic);
        if (unclassified && normalizedTopic != null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "主题筛选与「只看未分类」不能同时使用");
        }
        if (difficulty != null && (difficulty < 1 || difficulty > 3)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "难度取值不正确");
        }

        LambdaQueryWrapper<InterviewQuestion> wrapper = Wrappers.lambdaQuery();
        String normalizedKeyword = trimToNull(keyword);
        if (normalizedKeyword != null) {
            wrapper.like(InterviewQuestion::getContent, normalizedKeyword);
        }
        if (subjectId != null) {
            wrapper.eq(InterviewQuestion::getSubjectId, subjectId);
        }
        if (unclassified) {
            wrapper.isNull(InterviewQuestion::getTopic);
        } else if (normalizedTopic != null) {
            // 主题为文本模糊匹配（D4-21），空串视为不筛选
            wrapper.like(InterviewQuestion::getTopic, normalizedTopic);
        }
        if (difficulty != null) {
            wrapper.eq(InterviewQuestion::getDifficulty, difficulty);
        }
        wrapper.last("ORDER BY id DESC");

        Page<InterviewQuestion> result =
                interviewQuestionMapper.selectPage(new Page<>(safePage, safeSize), wrapper);
        Map<Long, String> subjectNames = subjectNameMap();
        return PageResult.of(result, question -> toListItem(question, subjectNames));
    }

    @Override
    public InterviewQuestionDetailResponse detail(long id) {
        InterviewQuestion question = requireQuestion(id);
        Map<Long, String> subjectNames = subjectNameMap();
        return new InterviewQuestionDetailResponse(
                question.getId(),
                question.getSubjectId(),
                subjectNames.getOrDefault(question.getSubjectId(), "未知学科"),
                question.getContent(),
                question.getReferenceAnswer(),
                question.getTopic(),
                question.getDifficulty(),
                question.getTags(),
                question.getSourceType(),
                question.getSourceDocName(),
                question.getSourceSeq(),
                question.getCreatedAt());
    }

    @Override
    @Transactional
    public void create(InterviewQuestionRequest request) {
        NormalizedFields fields = normalize(request);
        InterviewQuestion question = new InterviewQuestion();
        question.setSubjectId(fields.subjectId());
        question.setContent(fields.content());
        question.setReferenceAnswer(fields.referenceAnswer());
        question.setTopic(fields.topic());
        question.setDifficulty(fields.difficulty());
        question.setTags(fields.tags());
        question.setSourceType(SOURCE_MANUAL);
        question.setStatus(1);
        question.setDeleteFlag(0);
        interviewQuestionMapper.insert(question);
    }

    @Override
    @Transactional
    public void update(long id, InterviewQuestionRequest request) {
        requireQuestion(id);
        NormalizedFields fields = normalize(request);
        // 全字段覆盖（D4-19）：未填即清空；来源三字段与状态不因编辑而变
        interviewQuestionMapper.update(null, Wrappers.<InterviewQuestion>lambdaUpdate()
                .eq(InterviewQuestion::getId, id)
                .set(InterviewQuestion::getSubjectId, fields.subjectId())
                .set(InterviewQuestion::getContent, fields.content())
                .set(InterviewQuestion::getReferenceAnswer, fields.referenceAnswer())
                .set(InterviewQuestion::getTopic, fields.topic())
                .set(InterviewQuestion::getDifficulty, fields.difficulty())
                .set(InterviewQuestion::getTags, fields.tags())
                .set(InterviewQuestion::getUpdatedAt, ShanghaiTime.nowUtc()));
    }

    @Override
    @Transactional
    public void delete(long id) {
        requireQuestion(id);
        interviewQuestionMapper.deleteById(id);
    }

    // ------------------------------------------------------------------
    // 校验与归一化（口径同导入逐行校验，A-I03 参数校验）
    // ------------------------------------------------------------------

    private NormalizedFields normalize(InterviewQuestionRequest request) {
        boolean subjectExists = subjectDirectoryService.listCards().stream()
                .anyMatch(card -> card.id().equals(request.subjectId()));
        if (!subjectExists) {
            throw new BizException(ErrorCode.PARAM_INVALID, "所属学科不存在或已删除");
        }
        return new NormalizedFields(
                request.subjectId(),
                request.content().trim(),
                trimToNull(request.referenceAnswer()),
                trimToNull(request.topic()),
                request.difficulty() != null ? request.difficulty() : 2,
                normalizeTags(request.tags()));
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

    private InterviewQuestionListItem toListItem(InterviewQuestion question, Map<Long, String> subjectNames) {
        return new InterviewQuestionListItem(
                question.getId(),
                question.getSubjectId(),
                subjectNames.getOrDefault(question.getSubjectId(), "未知学科"),
                question.getContent(),
                question.getTopic(),
                question.getDifficulty(),
                question.getSourceType(),
                question.getSourceDocName(),
                question.getSourceSeq(),
                question.getCreatedAt());
    }

    private Map<Long, String> subjectNameMap() {
        Map<Long, String> result = new HashMap<>();
        for (SubjectCard card : subjectDirectoryService.listCards()) {
            result.put(card.id(), card.name());
        }
        return result;
    }

    private InterviewQuestion requireQuestion(long id) {
        InterviewQuestion question = interviewQuestionMapper.selectById(id);
        if (question == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "面试题不存在或已删除");
        }
        return question;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private record NormalizedFields(
            Long subjectId, String content, String referenceAnswer,
            String topic, Integer difficulty, String tags) {
    }
}
