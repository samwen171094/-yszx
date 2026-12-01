package com.yunshu.zhixue.modules.subject.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yunshu.zhixue.modules.subject.dto.StageCard;
import com.yunshu.zhixue.modules.subject.dto.SubjectCard;
import com.yunshu.zhixue.modules.subject.dto.SubjectOption;
import com.yunshu.zhixue.modules.subject.entity.Stage;
import com.yunshu.zhixue.modules.subject.entity.Subject;
import com.yunshu.zhixue.modules.subject.mapper.StageMapper;
import com.yunshu.zhixue.modules.subject.mapper.SubjectMapper;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class SubjectDirectoryServiceImpl implements SubjectDirectoryService {

    private final SubjectMapper subjectMapper;
    private final StageMapper stageMapper;

    public SubjectDirectoryServiceImpl(SubjectMapper subjectMapper, StageMapper stageMapper) {
        this.subjectMapper = subjectMapper;
        this.stageMapper = stageMapper;
    }

    @Override
    public List<SubjectOption> listOptions() {
        return subjectMapper.selectList(Wrappers.<Subject>lambdaQuery()
                        .orderByAsc(Subject::getSortOrder)
                        .orderByAsc(Subject::getId))
                .stream()
                .map(subject -> new SubjectOption(subject.getId(), subject.getName()))
                .toList();
    }

    @Override
    public List<SubjectCard> listCards() {
        return subjectMapper.selectList(Wrappers.<Subject>lambdaQuery()
                        .orderByAsc(Subject::getSortOrder)
                        .orderByAsc(Subject::getId))
                .stream()
                .map(subject -> new SubjectCard(subject.getId(), subject.getName(), subject.getIcon()))
                .toList();
    }

    @Override
    public List<StageCard> listStages() {
        return stageMapper.selectList(Wrappers.<Stage>lambdaQuery()
                        .orderByAsc(Stage::getSortOrder)
                        .orderByAsc(Stage::getId))
                .stream()
                .map(stage -> new StageCard(stage.getId(), stage.getSubjectId(), stage.getName()))
                .toList();
    }

    @Override
    public List<StageCard> listEnabledStages() {
        return stageMapper.selectList(Wrappers.<Stage>lambdaQuery()
                        .eq(Stage::getStatus, 1)
                        .orderByAsc(Stage::getSortOrder)
                        .orderByAsc(Stage::getId))
                .stream()
                .map(stage -> new StageCard(stage.getId(), stage.getSubjectId(), stage.getName()))
                .toList();
    }
}
