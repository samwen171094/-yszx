package com.yunshu.zhixue.modules.study.service;

import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.study.dto.PracticeStartResponse;
import com.yunshu.zhixue.modules.study.dto.WrongQuestionListItem;
import com.yunshu.zhixue.modules.study.dto.WrongQuestionStatsResponse;

import java.util.List;

/**
 * 错题本（04 §4.5 P-W01 ~ P-W05）：统计、浏览、重做、标记已掌握、移除。
 */
public interface WrongQuestionService {

    /** P-W01 错题统计（含高频错题 Top3）。 */
    WrongQuestionStatsResponse stats(long studentId);

    /** P-W02 错题分页列表（含组装的正确答案与学科/阶段展示字段）。 */
    PageResult<WrongQuestionListItem> list(long studentId, Integer status, Integer type, Integer days,
                                           String sort, int page, int pageSize);

    /** P-W03 错题重做组卷（复用 P-P01 口径）；ids 为空按全部待复习错题组卷。 */
    PracticeStartResponse redoStart(long studentId, List<Long> wrongIds);

    /** P-W04 标记已掌握（仅待复习可标记；已掌握为幂等空操作）。 */
    void markMastered(long studentId, long wrongId);

    /** P-W05 移除错题记录（不删除题目本身）。 */
    void remove(long studentId, long wrongId);
}
