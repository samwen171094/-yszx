package com.yunshu.zhixue.modules.student.controller.portal;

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
 * 学员端文件上传（04 §4.8 P-M05）：头像软校验口径与 A-F01 相同
 * （JPG/PNG 魔数 + ≤5MB + ≤1024×1024，服务端不裁剪），落 avatar 分类目录。
 */
@RestController
@RequestMapping("/api/portal/v1/files")
@Tag(name = "学员端-文件")
public class PortalFileController {

    private final ImageUploadService imageUploadService;

    public PortalFileController(ImageUploadService imageUploadService) {
        this.imageUploadService = imageUploadService;
    }

    @PostMapping("/avatar")
    @Operation(summary = "上传头像（P-M05）")
    public ApiResponse<ImageUploadResponse> uploadAvatar(@RequestParam("file") MultipartFile file) {
        return ApiResponse.ok(imageUploadService.upload(file, "avatar"));
    }
}
