package com.yunshu.zhixue.modules.subject.controller.portal;

import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.modules.subject.dto.StageBrowseItem;
import com.yunshu.zhixue.modules.subject.dto.SubjectBrowseItem;
import com.yunshu.zhixue.modules.subject.service.SubjectBrowseService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 学员端题库浏览·学科与阶段（04 §4.3 P-B01 / P-B02，公开）。
 */
@RestController
@RequestMapping("/api/portal/v1")
@Tag(name = "学员端-题库浏览")
public class PortalSubjectController {

    private final SubjectBrowseService subjectBrowseService;

    public PortalSubjectController(SubjectBrowseService subjectBrowseService) {
        this.subjectBrowseService = subjectBrowseService;
    }

    @GetMapping("/subjects")
    @Operation(summary = "学科列表（P-B01，公开）")
    public ApiResponse<List<SubjectBrowseItem>> listSubjects() {
        return ApiResponse.ok(subjectBrowseService.listSubjects());
    }

    @GetMapping("/subjects/{subjectId}/stages")
    @Operation(summary = "阶段列表（P-B02，公开）")
    public ApiResponse<List<StageBrowseItem>> listStages(@PathVariable("subjectId") long subjectId) {
        return ApiResponse.ok(subjectBrowseService.listStages(subjectId));
    }
}
