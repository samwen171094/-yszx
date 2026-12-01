package com.yunshu.zhixue.modules.system.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.common.util.ShanghaiTime;
import com.yunshu.zhixue.modules.interview.mapper.InterviewRecordMapper;
import com.yunshu.zhixue.modules.question.mapper.QuestionMapper;
import com.yunshu.zhixue.modules.question.service.QuestionStatsService;
import com.yunshu.zhixue.modules.student.mapper.StudentMapper;
import com.yunshu.zhixue.modules.subject.mapper.SubjectMapper;
import com.yunshu.zhixue.modules.subject.service.SubjectDirectoryService;
import com.yunshu.zhixue.modules.system.dto.DashboardActivityItem;
import com.yunshu.zhixue.modules.system.dto.DashboardDistributionItem;
import com.yunshu.zhixue.modules.system.dto.DashboardGrowthPoint;
import com.yunshu.zhixue.modules.system.dto.DashboardOverviewResponse;
import com.yunshu.zhixue.modules.system.dto.StudentGrowthRow;
import com.yunshu.zhixue.modules.system.entity.OperationLog;
import com.yunshu.zhixue.modules.system.mapper.OperationLogMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class DashboardServiceImpl implements DashboardService {

    private static final Logger log = LoggerFactory.getLogger(DashboardServiceImpl.class);
    private static final String OVERVIEW_CACHE_KEY = "dashboard:overview";
    private static final Duration OVERVIEW_TTL = Duration.ofMinutes(5);

    private final SubjectMapper subjectMapper;
    private final QuestionMapper questionMapper;
    private final StudentMapper studentMapper;
    private final InterviewRecordMapper interviewRecordMapper;
    private final OperationLogMapper operationLogMapper;
    private final QuestionStatsService questionStatsService;
    private final SubjectDirectoryService subjectDirectoryService;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public DashboardServiceImpl(SubjectMapper subjectMapper,
                                QuestionMapper questionMapper,
                                StudentMapper studentMapper,
                                InterviewRecordMapper interviewRecordMapper,
                                OperationLogMapper operationLogMapper,
                                QuestionStatsService questionStatsService,
                                SubjectDirectoryService subjectDirectoryService,
                                StringRedisTemplate redisTemplate,
                                ObjectMapper objectMapper) {
        this.subjectMapper = subjectMapper;
        this.questionMapper = questionMapper;
        this.studentMapper = studentMapper;
        this.interviewRecordMapper = interviewRecordMapper;
        this.operationLogMapper = operationLogMapper;
        this.questionStatsService = questionStatsService;
        this.subjectDirectoryService = subjectDirectoryService;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public DashboardOverviewResponse overview() {
        // 热点缓存 5min（02 §2.5 横切设计）
        String cached = redisTemplate.opsForValue().get(OVERVIEW_CACHE_KEY);
        if (cached != null) {
            try {
                return objectMapper.readValue(cached, DashboardOverviewResponse.class);
            } catch (Exception ex) {
                log.warn("看板缓存解析失败，回源查询", ex);
            }
        }

        LocalDateTime now = ShanghaiTime.nowUtc();
        LocalDateTime weekAgo = now.minusDays(7);
        LocalDateTime twoWeeksAgo = now.minusDays(14);

        DashboardOverviewResponse response = new DashboardOverviewResponse(
                subjectMapper.selectCount(null),
                questionMapper.selectCount(null),
                studentMapper.selectCount(null),
                interviewRecordMapper.selectCount(null),
                trend(countSince(subjectMapper, weekAgo, null),
                        countSince(subjectMapper, twoWeeksAgo, weekAgo)),
                trend(countSince(questionMapper, weekAgo, null),
                        countSince(questionMapper, twoWeeksAgo, weekAgo)),
                trend(countSince(studentMapper, weekAgo, null),
                        countSince(studentMapper, twoWeeksAgo, weekAgo)),
                trend(countSince(interviewRecordMapper, weekAgo, null),
                        countSince(interviewRecordMapper, twoWeeksAgo, weekAgo))
        );
        try {
            redisTemplate.opsForValue().set(OVERVIEW_CACHE_KEY, objectMapper.writeValueAsString(response), OVERVIEW_TTL);
        } catch (Exception ex) {
            log.warn("看板缓存写入失败", ex);
        }
        return response;
    }

    @Override
    public List<DashboardGrowthPoint> userGrowth(int range) {
        int safeRange = range == 30 || range == 90 ? range : 7;
        LocalDateTime since = ShanghaiTime.nowUtc().minusDays(safeRange);
        Map<String, Long> counts = new HashMap<>();
        for (StudentGrowthRow row : studentMapper.growthByDay(since)) {
            counts.put(row.getDay(), row.getCnt());
        }
        // 补齐无数据的日期，保证曲线连续
        List<DashboardGrowthPoint> points = new ArrayList<>(safeRange + 1);
        LocalDate today = LocalDate.now(ShanghaiTime.SHANGHAI);
        for (int offset = safeRange; offset >= 0; offset--) {
            String day = today.minusDays(offset).toString();
            points.add(new DashboardGrowthPoint(day, counts.getOrDefault(day, 0L)));
        }
        return points;
    }

    @Override
    public List<DashboardDistributionItem> questionDistribution() {
        Map<Long, Long> counts = questionStatsService.countGroupBySubject();
        Map<Long, String> names = new HashMap<>();
        subjectDirectoryService.listCards().forEach(card -> names.put(card.id(), card.name()));
        List<DashboardDistributionItem> items = new ArrayList<>();
        names.forEach((subjectId, name) -> items.add(new DashboardDistributionItem(name, counts.getOrDefault(subjectId, 0L))));
        items.sort((a, b) -> Long.compare(b.count(), a.count()));
        return items;
    }

    @Override
    public PageResult<DashboardActivityItem> recentActivities(int page, int pageSize) {
        int safePage = Math.max(page, 1);
        int safeSize = pageSize <= 0 ? 10 : Math.min(pageSize, 50);
        Page<OperationLog> result = operationLogMapper.selectPage(new Page<>(safePage, safeSize),
                Wrappers.<OperationLog>lambdaQuery().orderByDesc(OperationLog::getCreatedAt));
        List<DashboardActivityItem> items = result.getRecords().stream()
                .map(logItem -> new DashboardActivityItem(
                        logItem.getUsername(),
                        logItem.getAction(),
                        logItem.getTargetName(),
                        logItem.getCreatedAt() == null ? null : logItem.getCreatedAt().toString()))
                .toList();
        return new PageResult<>(items, result.getTotal(), safePage, safeSize);
    }

    // ===== 环比趋势文案 =====

    private <T> long countSince(com.baomidou.mybatisplus.core.mapper.BaseMapper<T> mapper,
                                LocalDateTime since, LocalDateTime until) {
        try {
            com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<T> wrapper =
                    new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<>();
            wrapper.ge("created_at", since);
            if (until != null) {
                wrapper.lt("created_at", until);
            }
            Long count = mapper.selectCount(wrapper);
            return count == null ? 0L : count;
        } catch (Exception ex) {
            log.warn("趋势计数失败", ex);
            return 0L;
        }
    }

    private static String trend(long current, long previous) {
        if (previous == 0 && current == 0) {
            return "较上周 持平";
        }
        if (previous == 0) {
            return "较上周 ↑ 新增 " + current;
        }
        double percent = (current - previous) * 100.0 / previous;
        if (Math.abs(percent) < 1) {
            return "较上周 持平";
        }
        return String.format("较上周 %s%.0f%%", percent > 0 ? "↑" : "↓", Math.abs(percent));
    }
}
