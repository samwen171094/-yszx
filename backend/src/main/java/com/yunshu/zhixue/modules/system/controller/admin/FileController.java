package com.yunshu.zhixue.modules.system.controller.admin;

import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.modules.system.dto.ImageUploadResponse;
import com.yunshu.zhixue.modules.system.service.ImageUploadService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 管理端-文件（A-F01）：登录即可，无独立权限码。
 */
@RestController
@RequestMapping("/api/admin/v1/files")
@Tag(name = "管理端-文件")
public class FileController {

    private final ImageUploadService imageUploadService;

    public FileController(ImageUploadService imageUploadService) {
        this.imageUploadService = imageUploadService;
    }

    @PostMapping("/image")
    @Operation(summary = "上传图片（Logo / 默认头像）")
    public ApiResponse<ImageUploadResponse> upload(
            @RequestParam(value = "file", required = false) MultipartFile file) {
        return ApiResponse.ok(imageUploadService.upload(file));
    }
}
