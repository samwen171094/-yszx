package com.yunshu.zhixue.modules.study.dto;

import java.util.List;

/**
 * 错题重做入参（P-W03）。
 *
 * @param ids 勾选的错题记录 ID（wrong_question.id）；为空表示「重做模式」按全部待复习错题组卷
 */
public record WrongRedoStartRequest(List<Long> ids) {
}
