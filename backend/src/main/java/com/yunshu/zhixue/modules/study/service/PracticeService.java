package com.yunshu.zhixue.modules.study.service;

import com.yunshu.zhixue.modules.study.dto.PracticeStartRequest;
import com.yunshu.zhixue.modules.study.dto.PracticeStartResponse;
import com.yunshu.zhixue.modules.study.dto.PracticeSubmitRequest;
import com.yunshu.zhixue.modules.study.dto.PracticeSubmitResponse;

import java.util.Collection;

/**
 * 刷题练习（04 §4.4 P-P01 / P-P02）：组卷、判分、作答落库与错题 upsert。
 */
public interface PracticeService {

    /** P-P01 组卷（不含答案与解析；practiceId 原样回传）。 */
    PracticeStartResponse start(long studentId, PracticeStartRequest request);

    /** 按指定题目 ID 组卷（P-W03 错题重做复用）：题卡不含答案；已下架/已删除题目自动剔除，空池 20009。 */
    PracticeStartResponse startByQuestionIds(long studentId, String practiceId,
                                             Collection<Long> questionIds, String title);

    /** P-P02 判分（客观题代码判定、简答 AI 批改）、写作答明细并 upsert 错题。 */
    PracticeSubmitResponse submit(long studentId, String practiceId, PracticeSubmitRequest request);
}
