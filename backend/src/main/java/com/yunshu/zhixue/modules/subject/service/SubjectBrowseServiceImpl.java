package com.yunshu.zhixue.modules.subject.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yunshu.zhixue.modules.question.service.QuestionStatsService;
import com.yunshu.zhixue.modules.subject.dto.StageBrowseItem;
import com.yunshu.zhixue.modules.subject.dto.StageCard;
import com.yunshu.zhixue.modules.subject.dto.SubjectBrowseItem;
import com.yunshu.zhixue.modules.subject.entity.Stage;
import com.yunshu.zhixue.modules.subject.entity.Subject;
import com.yunshu.zhixue.modules.subject.mapper.StageMapper;
import com.yunshu.zhixue.modules.subject.mapper.SubjectMapper;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class SubjectBrowseServiceImpl implements SubjectBrowseService {

    private final SubjectMapper subjectMapper;
    private final StageMapper stageMapper;
    private final SubjectDirectoryService subjectDirectoryService;
    private final QuestionStatsService questionStatsService;

    public SubjectBrowseServiceImpl(SubjectMapper subjectMapper,
                                    StageMapper stageMapper,
                                    SubjectDirectoryService subjectDirectoryService,
                                    QuestionStatsService questionStatsService) {
        this.subjectMapper = subjectMapper;
        this.stageMapper = stageMapper;
        this.subjectDirectoryService = subjectDirectoryService;
        this.questionStatsService = questionStatsService;
    }

    @Override
    public List<SubjectBrowseItem> listSubjects() {
        // 启用阶段数按学科内存聚合，避免 N+1
        Map<Long, Long> enabledStageCountBySubject = subjectDirectoryService.listEnabledStages().stream()
                .collect(Collectors.groupingBy(StageCard::subjectId, Collectors.counting()));

        return subjectMapper.selectList(Wrappers.<Subject>lambdaQuery()
                        .orderByAsc(Subject::getSortOrder)
                        .orderByAsc(Subject::getId))
                .stream()
                .map(subject -> new SubjectBrowseItem(
                        subject.getId(),
                        subject.getName(),
                        subject.getDescription(),
                        enabledStageCountBySubject.getOrDefault(subject.getId(), 0L),
                        subject.getSortOrder()))
                .toList();
    }

    @Override
    public List<StageBrowseItem> listStages(long subjectId) {
        List<Stage> stages = stageMapper.selectList(Wrappers.<Stage>lambdaQuery()
                .eq(Stage::getSubjectId, subjectId)
                .eq(Stage::getStatus, 1)
                .orderByAsc(Stage::getSortOrder)
                .orderByAsc(Stage::getId));
        Map<Long, Long> questionCounts = questionStatsService.countOnShelfByStages(
                stages.stream().map(Stage::getId).toList());

        return stages.stream()
                .map(stage -> new StageBrowseItem(
                        stage.getId(),
                        stage.getName(),
                        questionCounts.getOrDefault(stage.getId(), 0L),
                        stage.getSortOrder()))
                .toList();
    }
}
