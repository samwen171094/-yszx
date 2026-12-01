package com.yunshu.zhixue.modules.system.service;

import com.yunshu.zhixue.modules.system.dto.ImageUploadResponse;
import org.springframework.web.multipart.MultipartFile;

public interface ImageUploadService {

    /** 图片软校验后上传至 image 分类目录（A-F01）。 */
    ImageUploadResponse upload(MultipartFile file);

    /** 图片软校验后上传至指定分类目录（如 avatar，P-M05）。 */
    ImageUploadResponse upload(MultipartFile file, String category);
}
