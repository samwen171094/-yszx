package com.yunshu.zhixue.support.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 对象存储配置（yszx.storage.*）。按 S3 兼容协议接入，本期为 MinIO；
 * 后续切换云 OSS/COS 只需改配置与实现。密钥只走配置文件/环境变量（02 §2.4）。
 */
@ConfigurationProperties(prefix = "yszx.storage")
public record StorageProperties(
        String endpoint,
        String accessKey,
        String secretKey,
        String bucket
) {
}
