package com.yunshu.zhixue.modules.interview.service;

import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.interview.dto.InterviewRecordItem;
import com.yunshu.zhixue.modules.interview.dto.StudentInterviewCount;
import com.yunshu.zhixue.modules.interview.mapper.InterviewRecordReadMapper;
import com.yunshu.zhixue.modules.subject.dto.SubjectCard;
import com.yunshu.zhixue.modules.subject.service.SubjectDirectoryService;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class InterviewRecordReadServiceImpl implements InterviewRecordReadService {

    private final InterviewRecordReadMapper interviewRecordReadMapper;
    private final SubjectDirectoryService subjectDirectoryService;

    public InterviewRecordReadServiceImpl(InterviewRecordReadMapper interviewRecordReadMapper,
                                          SubjectDirectoryService subjectDirectoryService) {
        this.interviewRecordReadMapper = interviewRecordReadMapper;
        this.subjectDirectoryService = subjectDirectoryService;
    }

    @Override
    public Map<Long, Long> countByStudents(Collection<Long> studentIds) {
        if (studentIds == null || studentIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, Long> result = new HashMap<>();
        for (StudentInterviewCount row : interviewRecordReadMapper.countByStudents(studentIds)) {
            result.put(row.getStudentId(), row.getCount());
        }
        return result;
    }

    @Override
    public long countByStudent(long studentId) {
        return interviewRecordReadMapper.countByStudent(studentId);
    }

    @Override
    public PageResult<InterviewRecordItem> pageByStudent(long studentId, int page, int pageSize) {
        int safePage = Math.max(page, 1);
        int safeSize = pageSize <= 0 ? 5 : Math.min(pageSize, 100);
        long total = interviewRecordReadMapper.countByStudent(studentId);
        if (total == 0) {
            return new PageResult<>(List.of(), 0, safePage, safeSize);
        }
        List<InterviewRecordReadMapper.InterviewRecordRow> rows =
                interviewRecordReadMapper.pageByStudent(studentId, (safePage - 1) * safeSize, safeSize);

        Map<Long, String> subjectNames = new HashMap<>();
        for (SubjectCard card : subjectDirectoryService.listCards()) {
            subjectNames.put(card.id(), card.name());
        }
        List<InterviewRecordItem> items = rows.stream()
                .map(row -> new InterviewRecordItem(
                        row.getId(),
                        row.getCompletedAt(),
                        subjectNames.getOrDefault(row.getSubjectId(), "未知学科"),
                        row.getDifficulty(),
                        row.getQuestionCount(),
                        row.getOverallScore()))
                .toList();
        return new PageResult<>(items, total, safePage, safeSize);
    }
}
