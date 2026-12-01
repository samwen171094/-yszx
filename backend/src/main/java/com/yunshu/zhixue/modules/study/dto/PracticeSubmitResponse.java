package com.yunshu.zhixue.modules.study.dto;

import java.util.List;

/**
 * 提交作答响应（P-P02）：与请求 answers 同序返回判分结果。
 */
public record PracticeSubmitResponse(List<PracticeResultItem> results) {
}
