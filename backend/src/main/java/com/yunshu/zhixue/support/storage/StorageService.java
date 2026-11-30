package com.yunshu.zhixue.support.storage;

import org.springframework.web.multipart.MultipartFile;

/**
 * 对象存储抽象（02 §2.2 基础设施层）：业务模块只依赖本接口，
 * 不感知 MinIO / 云 OSS 的具体客户端。
 */
public interface StorageService {

    /**
     * 上传文件，返回可直接访问的直链：
     * {@code /files/{bucket}/{category}/{yyyy/MM/dd}/{uuid}.{ext}}。
     *
     * @param file     上传文件
     * @param category 业务分类目录（如 avatar、logo），仅允许小写字母、数字、下划线与短横线
     */
    String upload(MultipartFile file, String category);

    /** 删除对象（传入直链中的对象键或完整直链均可）。 */
    void delete(String objectKey);

    /** 对象键转公网直链。 */
    String publicUrl(String objectKey);
}
