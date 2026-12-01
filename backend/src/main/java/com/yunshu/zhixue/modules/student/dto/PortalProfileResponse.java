package com.yunshu.zhixue.modules.student.dto;

/**
 * 学员个人信息（P-M01）。
 *
 * @param id                 学员 ID
 * @param nickname           用户名
 * @param mobile             手机号（脱敏 138****1234，只读）
 * @param email              邮箱（可空）
 * @param gender             性别：0 保密 / 1 男 / 2 女
 * @param preferredSubjectId 偏好学科（可空）
 * @param avatar             头像直链（可空，空时前端回退默认头像）
 * @param guideFinished      新手引导是否已完成
 * @param stats              账号统计（做题数 / 面试数 / 错题数）
 * @param study              学习数据（学习天数 / 正确率）
 */
public record PortalProfileResponse(
        Long id,
        String nickname,
        String mobile,
        String email,
        Integer gender,
        Long preferredSubjectId,
        String avatar,
        boolean guideFinished,
        Stats stats,
        Study study
) {

    /** 账号统计：做题数 / 面试数 / 错题数。 */
    public record Stats(long practiceCount, long interviewCount, long wrongQuestionCount) {
    }

    /** 学习数据：学习天数（上海日界去重）/ 正确率（整数百分比，无作答记 0）。 */
    public record Study(long totalDays, long accuracyRate) {
    }
}
