package com.yunshu.zhixue.common.response;

/**
 * 批量导入的行级错误（业务码 30005 专用，04.API接口设计 §2.3）。
 *
 * @param row    Excel 行号
 * @param field  字段名
 * @param reason 失败原因
 */
public record FileErrorItem(int row, String field, String reason) {
}
