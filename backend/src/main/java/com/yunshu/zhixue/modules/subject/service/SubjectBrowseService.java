package com.yunshu.zhixue.modules.subject.service;

import com.yunshu.zhixue.modules.subject.dto.StageBrowseItem;
import com.yunshu.zhixue.modules.subject.dto.SubjectBrowseItem;

import java.util.List;

/**
 * 学员端题库浏览·学科与阶段（04 §4.3 P-B01 / P-B02，公开）。
 */
public interface SubjectBrowseService {

    /** P-B01 学科列表（含启用阶段数）。 */
    List<SubjectBrowseItem> listSubjects();

    /** P-B02 学科下启用阶段列表（含已上架题目数）。 */
    List<StageBrowseItem> listStages(long subjectId);
}
