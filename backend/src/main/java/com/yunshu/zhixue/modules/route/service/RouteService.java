package com.yunshu.zhixue.modules.route.service;

import com.yunshu.zhixue.modules.route.dto.RouteCourseCandidatesResponse;
import com.yunshu.zhixue.modules.route.dto.RouteCoursePreviewItem;
import com.yunshu.zhixue.modules.route.dto.RouteCoursesAddRequest;
import com.yunshu.zhixue.modules.route.dto.RouteCoursesAddResponse;
import com.yunshu.zhixue.modules.route.dto.RouteCoursesSortRequest;
import com.yunshu.zhixue.modules.route.dto.RouteCreateResponse;
import com.yunshu.zhixue.modules.route.dto.RouteDetailResponse;
import com.yunshu.zhixue.modules.route.dto.RouteListItem;
import com.yunshu.zhixue.modules.route.dto.RouteRequest;
import com.yunshu.zhixue.modules.route.dto.RouteStatusRequest;
import com.yunshu.zhixue.modules.subject.dto.SubjectOption;

import java.util.List;

/**
 * 管理端-学习路线管理（A-R01 ~ A-R12）。
 */
public interface RouteService {

    /** 卡片列表：全量返回，按 id 倒序（A-R01）。 */
    List<RouteListItem> list();

    /** 新建路线基本信息，返回路线 id（A-R02）。 */
    RouteCreateResponse create(RouteRequest request);

    /** 编辑路线基本信息，全量覆盖（A-R03）。 */
    void update(long id, RouteRequest request);

    /** 启用/禁用（A-R04）。 */
    void updateStatus(long id, RouteStatusRequest request);

    /** 删除路线并级联逻辑删除路线课程（A-R05）。 */
    void delete(long id);

    /** 详情 + 课程管理表格数据（A-R06）。 */
    RouteDetailResponse detail(long id);

    /** 从课程库批量添加课程，已添加幂等跳过（A-R07）。 */
    RouteCoursesAddResponse addCourses(long id, RouteCoursesAddRequest request);

    /** 从路线移除课程（A-R08）。 */
    void removeCourse(long id, long courseId);

    /** 学习顺序全量重排（A-R09）。 */
    void sortCourses(long id, RouteCoursesSortRequest request);

    /** 学科字典（A-R10）。 */
    List<SubjectOption> subjectOptions();

    /** 「从课程库添加」候选课程，按本学科/其他学科分组（A-R11）。 */
    RouteCourseCandidatesResponse courseCandidates(long id, String keyword);

    /** 学科课程清单，供新建/编辑弹窗勾选（A-R12）。 */
    List<RouteCoursePreviewItem> subjectCourses(long subjectId, String keyword);
}
