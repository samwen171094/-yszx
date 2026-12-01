package com.yunshu.zhixue.modules.route.service;

import com.yunshu.zhixue.modules.route.dto.PortalRouteDetailResponse;
import com.yunshu.zhixue.modules.route.dto.PortalRouteProgressResponse;
import com.yunshu.zhixue.modules.route.dto.PortalRouteSubjectItem;

import java.util.List;

/**
 * 学员端学习路线（04 §4.6 P-R01 ~ P-R03，D4-24 口径）。
 */
public interface PortalRouteService {

    /** P-R01 学科与路线列表：全量学科节点 + 启用路线 + 学员完成统计。 */
    List<PortalRouteSubjectItem> listSubjects(long studentId);

    /** P-R02 路线详情：有序课程与完成状态；路线不存在/已删除/未启用按 10003 处理。 */
    PortalRouteDetailResponse getRouteDetail(long studentId, long routeId);

    /** P-R03 标记课程完成（幂等、不可取消），返回该路线最新进度。 */
    PortalRouteProgressResponse markCourseComplete(long studentId, long routeCourseId, Long courseId);
}
