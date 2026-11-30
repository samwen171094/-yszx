package com.yunshu.zhixue.common.response;

/**
 * 参数校验的字段级错误（04.API接口设计 §2.3）。
 *
 * @param field  字段名
 * @param reason 失败原因
 */
public record FieldErrorItem(String field, String reason) {
}
