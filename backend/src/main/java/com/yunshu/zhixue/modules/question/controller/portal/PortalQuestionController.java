package com.yunshu.zhixue.modules.question.controller.portal;

import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.question.dto.QuestionBrowseDetail;
import com.yunshu.zhixue.modules.question.dto.QuestionBrowseItem;
import com.yunshu.zhixue.modules.question.service.QuestionBrowseService;
import com.yunshu.zhixue.security.LoginUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 学员端题库浏览·题目（04 §4.3 P-B03 / P-B04，公开浏览）。
 * 未登录仅返回题干 + 选项；登录后请求解析（includeAnswer=1）才返回答案与解析。
 */
@RestController
@RequestMapping("/api/portal/v1/questions")
@Tag(name = "学员端-题库浏览")
public class PortalQuestionController {

    private final QuestionBrowseService questionBrowseService;

    public PortalQuestionController(QuestionBrowseService questionBrowseService) {
        this.questionBrowseService = questionBrowseService;
    }

    @GetMapping
    @Operation(summary = "题目列表（P-B03，公开浏览）")
    public ApiResponse<PageResult<QuestionBrowseItem>> list(
            @RequestParam(value = "subjectId", required = false) Long subjectId,
            @RequestParam(value = "stageId", required = false) Long stageId,
            @RequestParam(value = "type", required = false) Integer type,
            @RequestParam(value = "difficulty", required = false) Integer difficulty,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "pageSize", defaultValue = "10") int pageSize) {
        return ApiResponse.ok(questionBrowseService.list(subjectId, stageId, type, difficulty, keyword, page, pageSize));
    }

    @GetMapping("/{id}")
    @Operation(summary = "题目详情（P-B04）")
    public ApiResponse<QuestionBrowseDetail> detail(
            @AuthenticationPrincipal LoginUser current,
            @PathVariable("id") long id,
            @RequestParam(value = "includeAnswer", defaultValue = "false") boolean includeAnswer) {
        Long studentId = current == null ? null : current.getUserId();
        return ApiResponse.ok(questionBrowseService.detail(id, studentId, includeAnswer));
    }
}
