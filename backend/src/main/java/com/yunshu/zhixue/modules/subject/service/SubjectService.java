package com.yunshu.zhixue.modules.subject.service;

import com.yunshu.zhixue.modules.subject.dto.SortRequest;
import com.yunshu.zhixue.modules.subject.dto.StageRequest;
import com.yunshu.zhixue.modules.subject.dto.StageStatusRequest;
import com.yunshu.zhixue.modules.subject.dto.SubjectItem;
import com.yunshu.zhixue.modules.subject.dto.SubjectRequest;
import com.yunshu.zhixue.modules.subject.dto.SubjectStatsResponse;

import java.util.List;

public interface SubjectService {

    SubjectStatsResponse stats();

    List<SubjectItem> list();

    void create(SubjectRequest request);

    void update(long id, SubjectRequest request);

    void sort(SortRequest request);

    void delete(long id);

    void createStage(long subjectId, StageRequest request);

    void updateStage(long subjectId, long id, StageRequest request);

    void sortStage(long subjectId, SortRequest request);

    void updateStageStatus(long subjectId, long id, StageStatusRequest request);

    void deleteStage(long subjectId, long id);
}
