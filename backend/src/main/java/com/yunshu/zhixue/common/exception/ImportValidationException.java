package com.yunshu.zhixue.common.exception;

import com.yunshu.zhixue.common.response.FileErrorItem;

import java.util.List;

/**
 * 批量导入行级校验失败（业务码 30005）：由全局异常处理器输出 fileErrors。
 */
public class ImportValidationException extends RuntimeException {

    private final List<FileErrorItem> fileErrors;

    public ImportValidationException(List<FileErrorItem> fileErrors) {
        super("导入校验失败");
        this.fileErrors = List.copyOf(fileErrors);
    }

    public List<FileErrorItem> getFileErrors() {
        return fileErrors;
    }
}
