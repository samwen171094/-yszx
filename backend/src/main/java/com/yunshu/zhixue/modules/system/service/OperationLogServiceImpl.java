package com.yunshu.zhixue.modules.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.common.util.ShanghaiTime;
import com.yunshu.zhixue.modules.system.dto.LogQuery;
import com.yunshu.zhixue.modules.system.dto.OperationLogBrief;
import com.yunshu.zhixue.modules.system.dto.OperationLogItem;
import com.yunshu.zhixue.modules.system.entity.OperationLog;
import com.yunshu.zhixue.modules.system.mapper.OperationLogMapper;
import com.yunshu.zhixue.security.LoginUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.List;

@Service
public class OperationLogServiceImpl implements OperationLogService {

    private static final Logger log = LoggerFactory.getLogger(OperationLogServiceImpl.class);

    private final OperationLogMapper operationLogMapper;

    public OperationLogServiceImpl(OperationLogMapper operationLogMapper) {
        this.operationLogMapper = operationLogMapper;
    }

    @Override
    @Async("operationLogExecutor")
    public void recordAsync(long userId, String username, String action,
                            String targetType, String targetName, String ip) {
        try {
            insert(userId, username, action, targetType, targetName, ip);
        } catch (RuntimeException ex) {
            log.warn("异步写入操作日志失败: user={}, action={}, target={}", username, action, targetName, ex);
        }
    }

    @Override
    public void recordNow(long userId, String username, String action,
                          String targetType, String targetName, String ip) {
        insert(userId, username, action, targetType, targetName, ip);
    }

    @Override
    public PageResult<OperationLogItem> list(LogQuery query) {
        Page<OperationLog> page = new Page<>(normalizePage(query.page()), normalizePageSize(query.pageSize()));
        operationLogMapper.selectPage(page, buildQuery(query));
        return PageResult.of(page, this::toItem);
    }

    @Override
    public OperationLogItem detail(long id) {
        OperationLog log = operationLogMapper.selectById(id);
        if (log == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        return toItem(log);
    }

    @Override
    public List<OperationLogItem> exportList(LogQuery query) {
        return operationLogMapper.selectList(buildQuery(query)).stream().map(this::toItem).toList();
    }

    @Override
    @Transactional
    public void clear(LoginUser current, String ip) {
        operationLogMapper.delete(null);
        recordNow(current.getUserId(), current.getAccount(), "删除", "操作日志", "全部日志", ip);
    }

    @Override
    public List<OperationLogBrief> recentByUser(long userId, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 50));
        List<OperationLog> logs = operationLogMapper.selectList(Wrappers.<OperationLog>lambdaQuery()
                .eq(OperationLog::getUserId, userId)
                .orderByDesc(OperationLog::getCreatedAt)
                .orderByDesc(OperationLog::getId)
                .last("LIMIT " + safeLimit));
        return logs.stream()
                .map(item -> new OperationLogBrief(item.getId(), item.getAction(),
                        item.getTargetType(), item.getTargetName(), item.getCreatedAt()))
                .toList();
    }

    private void insert(long userId, String username, String action,
                        String targetType, String targetName, String ip) {
        OperationLog entity = new OperationLog();
        entity.setUserId(userId);
        entity.setUsername(username);
        entity.setAction(action);
        entity.setTargetType(targetType);
        entity.setTargetName(targetName);
        entity.setIp(ip);
        operationLogMapper.insert(entity);
    }

    private LambdaQueryWrapper<OperationLog> buildQuery(LogQuery query) {
        LambdaQueryWrapper<OperationLog> wrapper = Wrappers.lambdaQuery();
        String keyword = trimToNull(query.keyword());
        if (keyword != null) {
            wrapper.and(w -> w.like(OperationLog::getUsername, keyword)
                    .or().like(OperationLog::getAction, keyword)
                    .or().like(OperationLog::getTargetType, keyword)
                    .or().like(OperationLog::getTargetName, keyword));
        }

        List<String> actions = expandOperationType(query.operationType());
        if (!actions.isEmpty()) {
            wrapper.in(OperationLog::getAction, actions);
        }

        LocalDateTime start = parseStartDate(query.startDate());
        LocalDateTime endExclusive = parseEndDateExclusive(query.endDate());
        if (start != null) {
            wrapper.ge(OperationLog::getCreatedAt, start);
        }
        if (endExclusive != null) {
            wrapper.lt(OperationLog::getCreatedAt, endExclusive);
        }
        if (start != null && endExclusive != null && !start.isBefore(endExclusive)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "开始日期不能晚于结束日期");
        }

        return wrapper.orderByDesc(OperationLog::getCreatedAt).orderByDesc(OperationLog::getId);
    }

    private static List<String> expandOperationType(String operationType) {
        if (!StringUtils.hasText(operationType) || "全部".equals(operationType)) {
            return List.of();
        }
        return switch (operationType) {
            case "登录" -> List.of("登录");
            case "新增|创建|上传" -> List.of("新增", "创建", "上传");
            case "修改|更新|编辑" -> List.of("修改", "更新", "编辑");
            case "删除" -> List.of("删除");
            case "禁用|启用" -> List.of("禁用启用", "禁用", "启用");
            case "其他" -> List.of("登出", "导出", "其他");
            default -> List.of(operationType);
        };
    }

    private static LocalDateTime parseStartDate(String value) {
        LocalDate date = parseDate(value);
        if (date == null) {
            return null;
        }
        return date.atStartOfDay(ShanghaiTime.SHANGHAI)
                .withZoneSameInstant(ZoneOffset.UTC)
                .toLocalDateTime();
    }

    private static LocalDateTime parseEndDateExclusive(String value) {
        LocalDate date = parseDate(value);
        if (date == null) {
            return null;
        }
        return date.plusDays(1).atStartOfDay(ShanghaiTime.SHANGHAI)
                .withZoneSameInstant(ZoneOffset.UTC)
                .toLocalDateTime();
    }

    private static LocalDate parseDate(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException ex) {
            throw new BizException(ErrorCode.PARAM_INVALID, "日期格式应为 yyyy-MM-dd");
        }
    }

    private static int normalizePage(int page) {
        return Math.max(page, 1);
    }

    private static int normalizePageSize(int pageSize) {
        if (pageSize <= 0) {
            return 10;
        }
        return Math.min(pageSize, 100);
    }

    private OperationLogItem toItem(OperationLog log) {
        return new OperationLogItem(log.getId(), log.getUserId(), log.getUsername(), log.getAction(),
                log.getTargetType(), log.getTargetName(), log.getIp(), log.getCreatedAt());
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
