package com.yunshu.zhixue.modules.subject.controller.admin;

import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.modules.subject.dto.SortRequest;
import com.yunshu.zhixue.modules.subject.dto.StageRequest;
import com.yunshu.zhixue.modules.subject.dto.StageStatusRequest;
import com.yunshu.zhixue.modules.subject.dto.SubjectItem;
import com.yunshu.zhixue.modules.subject.dto.SubjectRequest;
import com.yunshu.zhixue.modules.subject.dto.SubjectStatsResponse;
import com.yunshu.zhixue.modules.subject.service.SubjectService;
import com.yunshu.zhixue.security.RequirePermission;
import com.yunshu.zhixue.support.log.OperationLog;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理端-学科与阶段（A-S01 ~ A-S11）。
 */
@RestController
@RequestMapping("/api/admin/v1/subjects")
@Tag(name = "管理端-学科管理")
public class AdminSubjectController {

    private final SubjectService subjectService;

    public AdminSubjectController(SubjectService subjectService) {
        this.subjectService = subjectService;
    }

    @GetMapping("/stats")
    @RequirePermission("subject:view")
    @Operation(summary = "学科统计卡")
    public ApiResponse<SubjectStatsResponse> stats() {
        return ApiResponse.ok(subjectService.stats());
    }

    @GetMapping
    @RequirePermission("subject:view")
    @Operation(summary = "学科卡片列表（含阶段）")
    public ApiResponse<List<SubjectItem>> list() {
        return ApiResponse.ok(subjectService.list());
    }

    @PostMapping
    @RequirePermission("subject:add")
    @OperationLog(action = "新增", targetType = "学科", targetName = "#p0.name")
    @Operation(summary = "新增学科")
    public ApiResponse<Void> create(@Valid @RequestBody SubjectRequest request) {
        subjectService.create(request);
        return ApiResponse.ok();
    }

    @PutMapping("/sort")
    @RequirePermission("subject:edit")
    @OperationLog(action = "修改", targetType = "学科", targetName = "#p0.id")
    @Operation(summary = "学科上移/下移")
    public ApiResponse<Void> sort(@Valid @RequestBody SortRequest request) {
        subjectService.sort(request);
        return ApiResponse.ok();
    }

    @PutMapping("/{id}")
    @RequirePermission("subject:edit")
    @OperationLog(action = "修改", targetType = "学科", targetName = "#p1.name")
    @Operation(summary = "编辑学科")
    public ApiResponse<Void> update(@PathVariable long id, @Valid @RequestBody SubjectRequest request) {
        subjectService.update(id, request);
        return ApiResponse.ok();
    }

    @DeleteMapping("/{id}")
    @RequirePermission("subject:delete")
    @OperationLog(action = "删除", targetType = "学科", targetName = "#p0")
    @Operation(summary = "删除学科")
    public ApiResponse<Void> delete(@PathVariable long id) {
        subjectService.delete(id);
        return ApiResponse.ok();
    }

    @PostMapping("/{subjectId}/stages")
    @RequirePermission("subject:add")
    @OperationLog(action = "新增", targetType = "阶段", targetName = "#p1.name")
    @Operation(summary = "新增阶段")
    public ApiResponse<Void> createStage(@PathVariable long subjectId,
                                         @Valid @RequestBody StageRequest request) {
        subjectService.createStage(subjectId, request);
        return ApiResponse.ok();
    }

    @PutMapping("/{subjectId}/stages/sort")
    @RequirePermission("subject:edit")
    @OperationLog(action = "修改", targetType = "阶段", targetName = "#p1.id")
    @Operation(summary = "阶段上移/下移")
    public ApiResponse<Void> sortStage(@PathVariable long subjectId,
                                       @Valid @RequestBody SortRequest request) {
        subjectService.sortStage(subjectId, request);
        return ApiResponse.ok();
    }

    @PutMapping("/{subjectId}/stages/{id}")
    @RequirePermission("subject:edit")
    @OperationLog(action = "修改", targetType = "阶段", targetName = "#p2.name")
    @Operation(summary = "编辑阶段")
    public ApiResponse<Void> updateStage(@PathVariable long subjectId,
                                         @PathVariable long id,
                                         @Valid @RequestBody StageRequest request) {
        subjectService.updateStage(subjectId, id, request);
        return ApiResponse.ok();
    }

    @PutMapping("/{subjectId}/stages/{id}/status")
    @RequirePermission("subject:edit")
    @OperationLog(action = "禁用启用", targetType = "阶段", targetName = "#p1")
    @Operation(summary = "启用/停用阶段")
    public ApiResponse<Void> updateStageStatus(@PathVariable long subjectId,
                                               @PathVariable long id,
                                               @Valid @RequestBody StageStatusRequest request) {
        subjectService.updateStageStatus(subjectId, id, request);
        return ApiResponse.ok();
    }

    @DeleteMapping("/{subjectId}/stages/{id}")
    @RequirePermission("subject:delete")
    @OperationLog(action = "删除", targetType = "阶段", targetName = "#p1")
    @Operation(summary = "删除阶段")
    public ApiResponse<Void> deleteStage(@PathVariable long subjectId, @PathVariable long id) {
        subjectService.deleteStage(subjectId, id);
        return ApiResponse.ok();
    }
}
