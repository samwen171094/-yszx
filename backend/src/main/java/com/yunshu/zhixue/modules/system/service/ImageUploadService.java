package com.yunshu.zhixue.modules.system.service;

import com.yunshu.zhixue.modules.system.dto.ImageUploadResponse;
import org.springframework.web.multipart.MultipartFile;

public interface ImageUploadService {

    ImageUploadResponse upload(MultipartFile file);
}
