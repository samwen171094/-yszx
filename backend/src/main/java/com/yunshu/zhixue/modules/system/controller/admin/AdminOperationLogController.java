package com.yunshu.zhixue.modules.system.controller.admin;

import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.common.util.ClientIpUtils;
import com.yunshu.zhixue.common.util.ShanghaiTime;
import com.yunshu.zhixue.modules.system.dto.LogQuery;
import com.yunshu.zhixue.modules.system.dto.OperationLogItem;
import com.yunshu.zhixue.modules.system.service.OperationLogService;
import com.yunshu.zhixue.security.LoginUser;
import com.yunshu.zhixue.security.RequirePermission;
import com.yunshu.zhixue.support.log.OperationLog;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 管理端-操作日志（A-G01 ~ A-G04）。
 */
@RestController
@RequestMapping("/api/admin/v1/logs")
@Tag(name = "管理端-操作日志")
public class AdminOperationLogController {

    private static final DateTimeFormatter EXPORT_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter FILENAME_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final OperationLogService operationLogService;

    public AdminOperationLogController(OperationLogService operationLogService) {
        this.operationLogService = operationLogService;
    }

    @GetMapping
    @RequirePermission("system:log_view")
    @Operation(summary = "操作日志列表")
    public ApiResponse<PageResult<OperationLogItem>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String operationType,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize) {
        return ApiResponse.ok(operationLogService.list(
                new LogQuery(keyword, operationType, startDate, endDate, page, pageSize)));
    }

    @GetMapping("/{id}")
    @RequirePermission("system:log_view")
    @Operation(summary = "操作日志详情")
    public ApiResponse<OperationLogItem> detail(@PathVariable long id) {
        return ApiResponse.ok(operationLogService.detail(id));
    }

    @GetMapping("/export")
    @RequirePermission("system:log_view")
    @OperationLog(action = "导出", targetType = "操作日志", targetName = "'全部日志'")
    @Operation(summary = "导出操作日志 CSV")
    public void export(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String operationType,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            HttpServletResponse response) throws IOException {
        List<OperationLogItem> rows = operationLogService.exportList(
                new LogQuery(keyword, operationType, startDate, endDate, 1, 100));

        String filename = "操作日志_" + LocalDateTime.now(ShanghaiTime.SHANGHAI).format(FILENAME_TIME) + ".csv";
        String encoded = URLEncoder.encode(filename, StandardCharsets.UTF_8).replace("+", "%20");
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encoded);

        try (Writer writer = new OutputStreamWriter(response.getOutputStream(), StandardCharsets.UTF_8)) {
            writer.write('﻿');
            writer.write("用户,操作,目标,IP地址,时间\r\n");
            for (OperationLogItem row : rows) {
                writer.write(String.join(",",
                        csv(row.username()),
                        csv(row.action()),
                        csv(row.targetType() + " / " + row.targetName()),
                        csv(row.ip()),
                        csv(row.createdAt() == null ? "" : row.createdAt()
                                .atZone(ShanghaiTime.UTC)
                                .withZoneSameInstant(ShanghaiTime.SHANGHAI)
                                .format(EXPORT_TIME))
                ));
                writer.write("\r\n");
            }
            writer.flush();
        }
    }

    @DeleteMapping
    @RequirePermission("system:log_view")
    @Operation(summary = "清空操作日志（物理删除并留痕）")
    public ApiResponse<Void> clear(@AuthenticationPrincipal LoginUser current,
                                   HttpServletRequest request) {
        operationLogService.clear(current, ClientIpUtils.resolve(request));
        return ApiResponse.ok();
    }

    private static String csv(String value) {
        if (value == null) {
            return "";
        }
        String escaped = value.replace("\"", "\"\"");
        if (escaped.contains(",") || escaped.contains("\"") || escaped.contains("\n") || escaped.contains("\r")) {
            return "\"" + escaped + "\"";
        }
        return escaped;
    }
}
