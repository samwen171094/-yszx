package com.yunshu.zhixue.modules.subject.dto;

/**
 * 阶段只读字典项（id/name/所属学科），供题库等模块按学科分组阶段、按名称定位阶段使用。
 */
public record StageCard(Long id, Long subjectId, String name) {
}
