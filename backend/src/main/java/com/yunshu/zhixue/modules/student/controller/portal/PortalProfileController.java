package com.yunshu.zhixue.modules.student.controller.portal;

import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.modules.student.dto.PortalProfileResponse;
import com.yunshu.zhixue.modules.student.dto.PortalProfileUpdateRequest;
import com.yunshu.zhixue.modules.student.service.StudentAccountService;
import com.yunshu.zhixue.security.LoginUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 学员个人中心接口（04 §4.8 P-M01/P-M02）。
 * P-M03 修改密码、P-M04 新手引导本轮未实现（契约保留）。
 */
@RestController
@RequestMapping("/api/portal/v1")
@Tag(name = "学员端-个人中心")
public class PortalProfileController {

    private final StudentAccountService studentAccountService;

    public PortalProfileController(StudentAccountService studentAccountService) {
        this.studentAccountService = studentAccountService;
    }

    @GetMapping("/profile")
    @Operation(summary = "个人信息（P-M01）")
    public ApiResponse<PortalProfileResponse> getProfile(@AuthenticationPrincipal LoginUser current) {
        return ApiResponse.ok(studentAccountService.getProfile(requireStudentId(current)));
    }

    @PutMapping("/profile")
    @Operation(summary = "修改资料（P-M02）")
    public ApiResponse<Void> updateProfile(@AuthenticationPrincipal LoginUser current,
                                           @Valid @RequestBody PortalProfileUpdateRequest request) {
        studentAccountService.updateProfile(requireStudentId(current), request);
        return ApiResponse.ok();
    }

    private static long requireStudentId(LoginUser current) {
        if (current == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return current.getUserId();
    }
}
