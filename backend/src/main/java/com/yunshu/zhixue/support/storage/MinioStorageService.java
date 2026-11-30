package com.yunshu.zhixue.support.storage;

import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.util.ShanghaiTime;
import io.minio.BucketExistsArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * MinIO 实现：对象键按天分目录、文件名由服务端生成，用户不可控路径（04 §2.10）。
 */
@Service
public class MinioStorageService implements StorageService {

    private static final Logger log = LoggerFactory.getLogger(MinioStorageService.class);
    private static final Pattern CATEGORY = Pattern.compile("[a-z0-9_-]{1,32}");
    private static final Pattern EXTENSION = Pattern.compile("[a-z0-9]{1,8}");
    private static final DateTimeFormatter DAY_PATH = DateTimeFormatter.ofPattern("yyyy/MM/dd");
    private static final String PUBLIC_PREFIX = "/files/";

    private final MinioClient minioClient;
    private final StorageProperties properties;

    public MinioStorageService(MinioClient minioClient, StorageProperties properties) {
        this.minioClient = minioClient;
        this.properties = properties;
    }

    @Override
    public String upload(MultipartFile file, String category) {
        if (file == null || file.isEmpty()) {
            throw new BizException(ErrorCode.FILE_INVALID, "上传文件不能为空");
        }
        String safeCategory = sanitizeCategory(category);
        String objectKey = safeCategory + "/"
                + LocalDate.now(ShanghaiTime.SHANGHAI).format(DAY_PATH) + "/"
                + UUID.randomUUID().toString().replace("-", "")
                + extensionOf(file.getOriginalFilename());

        String contentType = file.getContentType() == null
                ? "application/octet-stream"
                : file.getContentType();
        try (InputStream inputStream = file.getInputStream()) {
            minioClient.putObject(PutObjectArgs.builder()
                    .bucket(properties.bucket())
                    .object(objectKey)
                    .stream(inputStream, file.getSize(), -1)
                    .contentType(contentType)
                    .build());
        } catch (Exception ex) {
            log.error("上传对象失败: bucket={}, object={}", properties.bucket(), objectKey, ex);
            throw new BizException(ErrorCode.INTERNAL_ERROR, "文件存储服务暂不可用");
        }
        return publicUrl(objectKey);
    }

    @Override
    public void delete(String objectKey) {
        String normalized = normalizeObjectKey(objectKey);
        if (normalized.isEmpty()) {
            return;
        }
        try {
            minioClient.removeObject(RemoveObjectArgs.builder()
                    .bucket(properties.bucket())
                    .object(normalized)
                    .build());
        } catch (Exception ex) {
            log.warn("删除对象失败: bucket={}, object={}", properties.bucket(), normalized, ex);
        }
    }

    @Override
    public String publicUrl(String objectKey) {
        String normalized = normalizeObjectKey(objectKey);
        return PUBLIC_PREFIX + properties.bucket() + "/" + normalized;
    }

    /** 启动时检查桶是否存在；MinIO 暂不可用只告警，不阻断应用启动。 */
    @EventListener(ApplicationReadyEvent.class)
    public void ensureBucket() {
        try {
            boolean exists = minioClient.bucketExists(
                    BucketExistsArgs.builder().bucket(properties.bucket()).build());
            if (!exists) {
                minioClient.makeBucket(MakeBucketArgs.builder().bucket(properties.bucket()).build());
                log.info("已创建对象存储桶: {}", properties.bucket());
            }
        } catch (Exception ex) {
            log.warn("对象存储不可用，上传功能将在服务恢复后可用: endpoint={}, bucket={}",
                    properties.endpoint(), properties.bucket());
        }
    }

    private static String sanitizeCategory(String category) {
        if (category == null || !CATEGORY.matcher(category).matches()) {
            throw new IllegalArgumentException("非法的存储分类: " + category);
        }
        return category;
    }

    private static String extensionOf(String originalFilename) {
        if (originalFilename == null) {
            return "";
        }
        int dot = originalFilename.lastIndexOf('.');
        if (dot < 0 || dot == originalFilename.length() - 1) {
            return "";
        }
        String ext = originalFilename.substring(dot + 1).toLowerCase(Locale.ROOT);
        return EXTENSION.matcher(ext).matches() ? "." + ext : "";
    }

    private static String normalizeObjectKey(String objectKey) {
        if (objectKey == null) {
            return "";
        }
        String key = objectKey.trim();
        if (key.startsWith(PUBLIC_PREFIX)) {
            // 兼容完整直链：/files/{bucket}/{objectKey}
            String withoutFiles = key.substring(PUBLIC_PREFIX.length());
            int slash = withoutFiles.indexOf('/');
            return slash >= 0 ? withoutFiles.substring(slash + 1) : "";
        }
        return key;
    }
}
