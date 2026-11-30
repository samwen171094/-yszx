package com.yunshu.zhixue.modules.student.service;

import com.alibaba.excel.EasyExcel;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.common.util.ShanghaiTime;
import com.yunshu.zhixue.modules.interview.dto.InterviewRecordItem;
import com.yunshu.zhixue.modules.interview.service.InterviewRecordReadService;
import com.yunshu.zhixue.modules.route.service.RouteStatsService;
import com.yunshu.zhixue.modules.student.dto.StudentBatchIdsRequest;
import com.yunshu.zhixue.modules.student.dto.StudentBatchStatusRequest;
import com.yunshu.zhixue.modules.student.dto.StudentDetailResponse;
import com.yunshu.zhixue.modules.student.dto.StudentListItem;
import com.yunshu.zhixue.modules.student.dto.StudentStatusRequest;
import com.yunshu.zhixue.modules.student.entity.Student;
import com.yunshu.zhixue.modules.student.mapper.StudentMapper;
import com.yunshu.zhixue.modules.study.dto.StudentPracticeStats;
import com.yunshu.zhixue.modules.study.service.PracticeStatsService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

@Service
public class StudentServiceImpl implements StudentService {

    private static final int EXPORT_ROW_LIMIT = 10000;
    private static final DateTimeFormatter DISPLAY_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final ZoneId DISPLAY_ZONE = ZoneId.of("Asia/Shanghai");

    private static final List<String> EXPORT_HEAD = List.of(
            "学员昵称", "手机号", "邮箱", "注册时间", "最后登录",
            "学习天数", "刷题总数", "正确率", "面试次数", "状态");

    private final StudentMapper studentMapper;
    private final PracticeStatsService practiceStatsService;
    private final RouteStatsService routeStatsService;
    private final InterviewRecordReadService interviewRecordReadService;

    public StudentServiceImpl(StudentMapper studentMapper,
                              PracticeStatsService practiceStatsService,
                              RouteStatsService routeStatsService,
                              InterviewRecordReadService interviewRecordReadService) {
        this.studentMapper = studentMapper;
        this.practiceStatsService = practiceStatsService;
        this.routeStatsService = routeStatsService;
        this.interviewRecordReadService = interviewRecordReadService;
    }

    @Override
    public PageResult<StudentListItem> list(String keyword, Integer status, int page, int pageSize) {
        int safePage = Math.max(page, 1);
        int safeSize = pageSize <= 0 ? 10 : Math.min(pageSize, 100);
        Page<Student> result = studentMapper.selectPage(
                new Page<>(safePage, safeSize), buildListWrapper(keyword, status));

        List<Long> ids = result.getRecords().stream().map(Student::getId).toList();
        Map<Long, StudentPracticeStats> practiceMap = practiceStatsByStudents(ids);
        Map<Long, Long> interviewMap = interviewRecordReadService.countByStudents(ids);

        List<StudentListItem> items = new ArrayList<>(result.getRecords().size());
        for (Student student : result.getRecords()) {
            StudentPracticeStats practice = practiceMap.get(student.getId());
            items.add(new StudentListItem(
                    student.getId(),
                    student.getNickname(),
                    student.getAvatar(),
                    student.getMobile(),
                    student.getCreatedAt(),
                    student.getLastLoginAt(),
                    student.getStatus(),
                    practice != null ? practice.getStudyDays() : 0,
                    practice != null ? practice.getPracticeCount() : 0,
                    interviewMap.getOrDefault(student.getId(), 0L)));
        }
        return new PageResult<>(items, result.getTotal(), result.getCurrent(), result.getSize());
    }

    @Override
    @Transactional
    public void updateStatus(long id, StudentStatusRequest request) {
        requireStudent(id);
        studentMapper.update(null, Wrappers.<Student>lambdaUpdate()
                .eq(Student::getId, id)
                .set(Student::getStatus, request.status())
                .set(Student::getUpdatedAt, ShanghaiTime.nowUtc()));
    }

    @Override
    @Transactional
    public void batchStatus(StudentBatchStatusRequest request) {
        List<Long> ids = distinctIds(request.ids());
        loadStudents(ids);
        LocalDateTime now = ShanghaiTime.nowUtc();
        for (Long id : ids) {
            studentMapper.update(null, Wrappers.<Student>lambdaUpdate()
                    .eq(Student::getId, id)
                    .set(Student::getStatus, request.status())
                    .set(Student::getUpdatedAt, now));
        }
    }

    @Override
    @Transactional
    public void delete(long id) {
        requireStudent(id);
        // 逻辑删除；练习/面试明细保留（03 §6：统计查询默认过滤已删学员）
        studentMapper.deleteById(id);
    }

    @Override
    @Transactional
    public void batchDelete(StudentBatchIdsRequest request) {
        List<Long> ids = distinctIds(request.ids());
        loadStudents(ids);
        for (Long id : ids) {
            studentMapper.deleteById(id);
        }
    }

    @Override
    public StudentDetailResponse detail(long id) {
        Student student = requireStudent(id);
        StudentPracticeStats practice = practiceStatsByStudents(List.of(id)).get(id);
        long practiceCount = practice != null ? practice.getPracticeCount() : 0;
        long correctCount = practice != null ? practice.getCorrectCount() : 0;
        int accuracyRate = practiceCount == 0 ? 0 : (int) Math.round(correctCount * 100.0 / practiceCount);
        return new StudentDetailResponse(
                student.getId(),
                student.getNickname(),
                student.getAvatar(),
                student.getMobile(),
                student.getEmail(),
                student.getGender(),
                student.getCreatedAt(),
                student.getLastLoginAt(),
                student.getStatus(),
                practice != null ? practice.getStudyDays() : 0,
                routeStatsService.countCompletedCourses(id),
                practiceCount,
                accuracyRate,
                interviewRecordReadService.countByStudent(id));
    }

    @Override
    public PageResult<InterviewRecordItem> interviewRecords(long id, int page, int pageSize) {
        requireStudent(id);
        return interviewRecordReadService.pageByStudent(id, page, pageSize);
    }

    @Override
    public void writeExport(String keyword, Integer status, HttpServletResponse response) {
        LambdaQueryWrapper<Student> wrapper = buildListWrapper(keyword, status);
        wrapper.last("ORDER BY created_at DESC, id DESC LIMIT " + (EXPORT_ROW_LIMIT + 1));
        List<Student> students = studentMapper.selectList(wrapper);
        if (students.size() > EXPORT_ROW_LIMIT) {
            throw new BizException(ErrorCode.PARAM_INVALID, "导出结果超过 1 万行，请缩小筛选范围");
        }

        List<Long> ids = students.stream().map(Student::getId).toList();
        Map<Long, StudentPracticeStats> practiceMap = practiceStatsByStudents(ids);
        Map<Long, Long> interviewMap = interviewRecordReadService.countByStudents(ids);

        List<List<String>> data = new ArrayList<>(students.size());
        for (Student student : students) {
            StudentPracticeStats practice = practiceMap.get(student.getId());
            long practiceCount = practice != null ? practice.getPracticeCount() : 0;
            long correctCount = practice != null ? practice.getCorrectCount() : 0;
            int accuracyRate = practiceCount == 0 ? 0 : (int) Math.round(correctCount * 100.0 / practiceCount);
            data.add(List.of(
                    student.getNickname(),
                    student.getMobile(),
                    student.getEmail() == null ? "" : student.getEmail(),
                    formatShanghai(student.getCreatedAt()),
                    formatShanghai(student.getLastLoginAt()),
                    String.valueOf(practice != null ? practice.getStudyDays() : 0),
                    String.valueOf(practiceCount),
                    accuracyRate + "%",
                    String.valueOf(interviewMap.getOrDefault(student.getId(), 0L)),
                    Integer.valueOf(1).equals(student.getStatus()) ? "已启用" : "已禁用"
            ));
        }

        String timestamp = LocalDateTime.now(ZoneOffset.UTC)
                .format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        String displayName = "学员列表_" + timestamp + ".xlsx";
        String encoded = URLEncoder.encode(displayName, StandardCharsets.UTF_8).replace("+", "%20");
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=\"students_" + timestamp + ".xlsx\"; filename*=UTF-8''" + encoded);
        try {
            EasyExcel.write(response.getOutputStream())
                    .head(EXPORT_HEAD.stream().map(List::of).toList())
                    .sheet("学员列表")
                    .doWrite(data);
        } catch (Exception ex) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "导出文件生成失败");
        }
    }

    // ------------------------------------------------------------------
    // 查询辅助
    // ------------------------------------------------------------------

    /** keyword 按昵称或手机号模糊匹配（A-U01）；排序固定 created_at DESC, id DESC。 */
    private LambdaQueryWrapper<Student> buildListWrapper(String keyword, Integer status) {
        if (status != null && status != 0 && status != 1) {
            throw new BizException(ErrorCode.PARAM_INVALID, "状态取值不正确");
        }
        LambdaQueryWrapper<Student> wrapper = Wrappers.lambdaQuery();
        String normalizedKeyword = trimToNull(keyword);
        if (normalizedKeyword != null) {
            wrapper.and(w -> w.like(Student::getNickname, normalizedKeyword)
                    .or().like(Student::getMobile, normalizedKeyword));
        }
        if (status != null) {
            wrapper.eq(Student::getStatus, status);
        }
        wrapper.last("ORDER BY created_at DESC, id DESC");
        return wrapper;
    }

    private Map<Long, StudentPracticeStats> practiceStatsByStudents(List<Long> ids) {
        Map<Long, StudentPracticeStats> result = new HashMap<>();
        for (StudentPracticeStats stats : practiceStatsService.statsByStudents(ids)) {
            result.put(stats.getStudentId(), stats);
        }
        return result;
    }

    /** 批量存在性校验：部分 id 不存在或已删除 → 10003（A-U03/A-U05）。 */
    private Map<Long, Student> loadStudents(List<Long> ids) {
        List<Student> students = studentMapper.selectBatchIds(ids);
        if (students.size() != ids.size()) {
            throw new BizException(ErrorCode.NOT_FOUND, "部分学员不存在或已被删除");
        }
        Map<Long, Student> byId = new HashMap<>();
        for (Student student : students) {
            byId.put(student.getId(), student);
        }
        return byId;
    }

    private static List<Long> distinctIds(List<Long> ids) {
        return List.copyOf(new LinkedHashSet<>(ids));
    }

    private Student requireStudent(long id) {
        Student student = studentMapper.selectById(id);
        if (student == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "学员不存在或已删除");
        }
        return student;
    }

    /** UTC 存储 → Asia/Shanghai 展示（03 §3.5 展示层转换；A-U08 时间口径）。 */
    private static String formatShanghai(LocalDateTime utc) {
        if (utc == null) {
            return "";
        }
        return utc.atZone(ZoneOffset.UTC)
                .withZoneSameInstant(DISPLAY_ZONE)
                .format(DISPLAY_FORMATTER);
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
