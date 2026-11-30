package com.yunshu.zhixue.modules.course.service;

import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.course.dto.CourseImportConfirmRequest;
import com.yunshu.zhixue.modules.course.dto.CourseImportConfirmResponse;
import com.yunshu.zhixue.modules.course.dto.CourseImportPreviewResponse;
import com.yunshu.zhixue.modules.course.dto.CourseItem;
import com.yunshu.zhixue.modules.course.dto.CourseRequest;
import com.yunshu.zhixue.modules.course.dto.CourseStatsResponse;
import com.yunshu.zhixue.security.LoginUser;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.multipart.MultipartFile;

public interface CourseService {

    CourseStatsResponse stats();

    PageResult<CourseItem> list(String keyword, Long subjectId, Integer source, int page, int pageSize);

    void create(CourseRequest request);

    void update(long id, CourseRequest request);

    void delete(long id);

    CourseImportPreviewResponse previewImport(MultipartFile file, LoginUser current);

    CourseImportConfirmResponse confirmImport(CourseImportConfirmRequest request, LoginUser current, String ip);

    void writeImportTemplate(HttpServletResponse response);
}
