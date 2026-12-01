package com.yunshu.zhixue.modules.student.service;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.util.MaskingUtil;
import com.yunshu.zhixue.common.util.ShanghaiTime;
import com.yunshu.zhixue.modules.interview.service.InterviewRecordReadService;
import com.yunshu.zhixue.modules.student.dto.PortalProfileResponse;
import com.yunshu.zhixue.modules.student.dto.PortalProfileUpdateRequest;
import com.yunshu.zhixue.modules.student.entity.Student;
import com.yunshu.zhixue.modules.student.mapper.StudentMapper;
import com.yunshu.zhixue.modules.study.dto.StudentPracticeStats;
import com.yunshu.zhixue.modules.study.service.PracticeStatsService;
import com.yunshu.zhixue.modules.study.service.WrongQuestionReadService;
import com.yunshu.zhixue.security.LoginUser;
import com.yunshu.zhixue.security.TokenAudience;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

/**
 * 学员账号服务（P-A02 落库、P-M01/P-M02 个人资料）：
 * 注册建号、登录查询、资料读写。管理端学员管理仍走 {@link StudentService}，互不混用。
 */
@Service
public class StudentAccountService {

    private static final String AVATAR_URL_PREFIX = "/files/";

    private final StudentMapper studentMapper;
    private final PracticeStatsService practiceStatsService;
    private final InterviewRecordReadService interviewRecordReadService;
    private final WrongQuestionReadService wrongQuestionReadService;

    public StudentAccountService(StudentMapper studentMapper,
                                 PracticeStatsService practiceStatsService,
                                 InterviewRecordReadService interviewRecordReadService,
                                 WrongQuestionReadService wrongQuestionReadService) {
        this.studentMapper = studentMapper;
        this.practiceStatsService = practiceStatsService;
        this.interviewRecordReadService = interviewRecordReadService;
        this.wrongQuestionReadService = wrongQuestionReadService;
    }

    // ===== 账号查询（认证用） =====

    public boolean existsByMobile(String mobile) {
        return studentMapper.selectCount(
                Wrappers.<Student>lambdaQuery().eq(Student::getMobile, mobile)) > 0;
    }

    public Student findByMobile(String mobile) {
        return studentMapper.selectOne(
                Wrappers.<Student>lambdaQuery().eq(Student::getMobile, mobile));
    }

    public Student findById(long id) {
        return studentMapper.selectById(id);
    }

    /**
     * 按登录账号查询（P-A03）：手机号或邮箱。
     * 邮箱由 uk_student_email 保障唯一，仍按「命中多条即失败」防御处理，避免枚举。
     */
    public Student findByLoginAccount(String account) {
        if (account.contains("@")) {
            List<Student> matched = studentMapper.selectList(
                    Wrappers.<Student>lambdaQuery().eq(Student::getEmail, account));
            return matched.size() == 1 ? matched.get(0) : null;
        }
        return findByMobile(account);
    }

    /**
     * 注册建号（P-A02）：昵称默认「用户+手机号后 4 位」，status=1、gender=0。
     * 手机号唯一冲突由调用方捕获 {@link DuplicateKeyException}。
     */
    public Student createStudent(String mobile, String passwordHash) {
        Student student = new Student();
        student.setMobile(mobile);
        student.setPasswordHash(passwordHash);
        student.setNickname("用户" + mobile.substring(mobile.length() - 4));
        student.setAvatar(null);
        student.setGender(0);
        student.setGuideFinished(0);
        student.setStatus(1);
        studentMapper.insert(student);
        return student;
    }

    public void updateLastLogin(long studentId) {
        Student update = new Student();
        update.setId(studentId);
        update.setLastLoginAt(ShanghaiTime.nowUtc());
        studentMapper.updateById(update);
    }

    /** 学员端登录上下文装载（StudentLoginUserLoader 消费）。 */
    public LoginUser loadLoginUser(long studentId) {
        Student student = studentMapper.selectById(studentId);
        if (student == null) {
            return null;
        }
        boolean enabled = Integer.valueOf(1).equals(student.getStatus());
        return new LoginUser(student.getId(), student.getMobile(), TokenAudience.PORTAL,
                null, null, null, Set.of(), enabled);
    }

    // ===== 个人资料（P-M01 / P-M02） =====

    public PortalProfileResponse getProfile(long studentId) {
        Student student = studentMapper.selectById(studentId);
        if (student == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        List<StudentPracticeStats> practiceList =
                practiceStatsService.statsByStudents(List.of(studentId));
        StudentPracticeStats practice = practiceList.isEmpty() ? null : practiceList.get(0);
        long practiceCount = practice == null ? 0L : practice.getPracticeCount();
        long correctCount = practice == null ? 0L : practice.getCorrectCount();
        long totalDays = practice == null ? 0L : practice.getStudyDays();
        // 正确率整数百分比，无作答记 0（A-U06 同口径）
        long accuracyRate = practiceCount == 0 ? 0L : Math.round(correctCount * 100.0 / practiceCount);
        long interviewCount = interviewRecordReadService.countByStudent(studentId);
        long wrongQuestionCount = wrongQuestionReadService.countByStudent(studentId);

        return new PortalProfileResponse(
                student.getId(),
                student.getNickname(),
                MaskingUtil.maskMobile(student.getMobile()),
                student.getEmail(),
                student.getGender(),
                student.getPreferredSubjectId(),
                student.getAvatar(),
                Integer.valueOf(1).equals(student.getGuideFinished()),
                new PortalProfileResponse.Stats(practiceCount, interviewCount, wrongQuestionCount),
                new PortalProfileResponse.Study(totalDays, accuracyRate)
        );
    }

    public void updateProfile(long studentId, PortalProfileUpdateRequest request) {
        String email = normalizeEmail(request.email());
        String avatar = normalizeAvatar(request.avatar());

        if (email != null) {
            Long occupied = studentMapper.selectCount(Wrappers.<Student>lambdaQuery()
                    .eq(Student::getEmail, email)
                    .ne(Student::getId, studentId));
            if (occupied != null && occupied > 0) {
                throw new BizException(ErrorCode.STUDENT_CONTACT_OCCUPIED, "邮箱已被他人使用");
            }
        }

        // 显式 set：邮箱留空须写入 NULL（updateById 会忽略 null 字段，无法清空）
        LambdaUpdateWrapper<Student> update = Wrappers.<Student>lambdaUpdate()
                .eq(Student::getId, studentId)
                .set(Student::getNickname, request.nickname().trim())
                .set(Student::getEmail, email);
        if (request.gender() != null) {
            update.set(Student::getGender, request.gender());
        }
        if (request.preferredSubjectId() != null) {
            update.set(Student::getPreferredSubjectId, request.preferredSubjectId());
        }
        if (request.avatar() != null) {
            update.set(Student::getAvatar, avatar);
        }
        try {
            studentMapper.update(null, update);
        } catch (DuplicateKeyException ex) {
            // 并发写入同邮箱：uk_student_email 兜底
            throw new BizException(ErrorCode.STUDENT_CONTACT_OCCUPIED, "邮箱已被他人使用");
        }
    }

    private static String normalizeEmail(String email) {
        if (email == null) {
            return null;
        }
        String trimmed = email.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    /** 头像仅允许站内 /files 直链（P-M02，防外链注入）；空串按未设置处理。 */
    private static String normalizeAvatar(String avatar) {
        if (avatar == null || avatar.isBlank()) {
            return null;
        }
        String trimmed = avatar.trim();
        if (!trimmed.startsWith(AVATAR_URL_PREFIX)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "头像必须为站内上传的图片地址");
        }
        return trimmed;
    }
}
