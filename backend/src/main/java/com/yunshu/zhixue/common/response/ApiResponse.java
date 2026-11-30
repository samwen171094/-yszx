package com.yunshu.zhixue.common.response;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

/**
 * 统一响应结构（04.API接口设计 §2.3，D4-1 方案 A）。
 *
 * <pre>
 * 成功：{ "code": 0, "message": "ok", "data": ... }
 * 失败：{ "code": 20001, "message": "手机号已注册", "data": null, "fieldErrors": null }
 * </pre>
 *
 * <p>HTTP 状态码由调用方（Controller / 异常处理器）与业务码保持一致设置，
 * 不存在「HTTP 200 + 业务失败」。</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiResponse<T>(
        int code,
        String message,
        T data,
        List<FieldErrorItem> fieldErrors,
        List<FileErrorItem> fileErrors
) {

    public static final int SUCCESS_CODE = 0;
    public static final String SUCCESS_MESSAGE = "ok";

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(SUCCESS_CODE, SUCCESS_MESSAGE, data, null, null);
    }

    public static ApiResponse<Void> ok() {
        return ok(null);
    }

    public static ApiResponse<Void> fail(int code, String message) {
        return new ApiResponse<>(code, message, null, null, null);
    }

    /** 参数校验失败（业务码 10000），返回字段级错误。 */
    public static ApiResponse<Void> validationFail(List<FieldErrorItem> fieldErrors) {
        return new ApiResponse<>(10000, "参数校验失败", null, fieldErrors, null);
    }

    /** 批量导入校验失败（业务码 30005），返回行级错误。 */
    public static ApiResponse<Void> importFail(List<FileErrorItem> fileErrors) {
        return new ApiResponse<>(30005, "导入校验失败", null, null, fileErrors);
    }
}
