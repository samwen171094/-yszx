package com.yunshu.zhixue.modules.student.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 修改资料入参（P-M02）。邮箱留空按 NULL 写入；头像仅允许站内 /files 直链。
 *
 * @param nickname           用户名（必填，1~20 字符）
 * @param email              邮箱（可空，留空清空）
 * @param gender             性别：0 保密 / 1 男 / 2 女
 * @param preferredSubjectId 偏好学科（可空）
 * @param avatar             头像直链（站内 /files/**，可空）
 */
public record PortalProfileUpdateRequest(
        @NotBlank(message = "请输入用户名")
        @Size(min = 1, max = 20, message = "用户名长度为 1~20 字符")
        String nickname,

        @Size(max = 100, message = "邮箱长度不能超过 100 字符")
        @Email(message = "邮箱格式不正确")
        String email,

        @Min(value = 0, message = "性别取值不合法")
        @Max(value = 2, message = "性别取值不合法")
        Integer gender,

        Long preferredSubjectId,

        @Size(max = 500, message = "头像地址过长")
        String avatar
) {
}
