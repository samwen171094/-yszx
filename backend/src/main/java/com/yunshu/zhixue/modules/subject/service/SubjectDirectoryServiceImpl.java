package com.yunshu.zhixue.modules.subject.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yunshu.zhixue.modules.subject.dto.SubjectOption;
import com.yunshu.zhixue.modules.subject.entity.Subject;
import com.yunshu.zhixue.modules.subject.mapper.SubjectMapper;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class SubjectDirectoryServiceImpl implements SubjectDirectoryService {

    private final SubjectMapper subjectMapper;

    public SubjectDirectoryServiceImpl(SubjectMapper subjectMapper) {
        this.subjectMapper = subjectMapper;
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
}
