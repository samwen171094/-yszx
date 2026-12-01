package com.yunshu.zhixue.modules.route.controller.portal;

import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.modules.route.dto.PortalRouteCourseCompleteRequest;
import com.yunshu.zhixue.modules.route.dto.PortalRouteDetailResponse;
import com.yunshu.zhixue.modules.route.dto.PortalRouteProgressResponse;
import com.yunshu.zhixue.modules.route.dto.PortalRouteSubjectItem;
import com.yunshu.zhixue.modules.route.service.PortalRouteService;
import com.yunshu.zhixue.security.LoginUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 学员端学习路线接口（04 §4.6 P-R01 ~ P-R03）。
 */
@RestController
@RequestMapping("/api/portal/v1")
@Tag(name = "学员端-学习路线")
public class PortalRouteController {

    private final PortalRouteService portalRouteService;

    public PortalRouteController(PortalRouteService portalRouteService) {
        this.portalRouteService = portalRouteService;
    }

    @GetMapping("/routes")
    @Operation(summary = "学科与路线列表（P-R01）")
    public ApiResponse<List<PortalRouteSubjectItem>> listRoutes(@AuthenticationPrincipal LoginUser current) {
        return ApiResponse.ok(portalRouteService.listSubjects(requireStudentId(current)));
    }

    @GetMapping("/routes/{id}")
    @Operation(summary = "路线详情（P-R02）")
    public ApiResponse<PortalRouteDetailResponse> getRoute(@AuthenticationPrincipal LoginUser current,
                                                           @PathVariable("id") long id) {
        return ApiResponse.ok(portalRouteService.getRouteDetail(requireStudentId(current), id));
    }

    @PostMapping("/route-courses/{id}/complete")
    @Operation(summary = "标记课程完成（P-R03，幂等）")
    public ApiResponse<PortalRouteProgressResponse> completeCourse(
            @AuthenticationPrincipal LoginUser current,
            @PathVariable("id") long id,
            @Valid @RequestBody PortalRouteCourseCompleteRequest request) {
        return ApiResponse.ok(
                portalRouteService.markCourseComplete(requireStudentId(current), id, request.courseId()));
    }

    private static long requireStudentId(LoginUser current) {
        if (current == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return current.getUserId();
    }
}
