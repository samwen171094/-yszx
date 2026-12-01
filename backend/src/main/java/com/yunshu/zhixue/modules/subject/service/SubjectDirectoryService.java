package com.yunshu.zhixue.modules.subject.service;

import com.yunshu.zhixue.modules.subject.dto.StageCard;
import com.yunshu.zhixue.modules.subject.dto.SubjectCard;
import com.yunshu.zhixue.modules.subject.dto.SubjectOption;

import java.util.List;

/**
 * 学科只读字典：供课程库等模块筛选/表单使用，不依赖任何下游模块，避免循环依赖。
 */
public interface SubjectDirectoryService {

    /** 未删除学科，按 sort_order、id 升序。 */
    List<SubjectOption> listOptions();

    /** 未删除学科卡片（含图标），按 sort_order、id 升序。 */
    List<SubjectCard> listCards();

    /** 未删除阶段（含所属学科 id），按 sort_order、id 升序；供题库阶段字典与「学科+阶段」名称定位。 */
    List<StageCard> listStages();

    /** 仅启用（status=1）阶段；供学员端题库浏览（P-B02）与刷题组卷（P-P01）使用。 */
    List<StageCard> listEnabledStages();
}
