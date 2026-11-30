package com.yunshu.zhixue.modules.student.service;

import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.interview.dto.InterviewRecordItem;
import com.yunshu.zhixue.modules.student.dto.StudentBatchIdsRequest;
import com.yunshu.zhixue.modules.student.dto.StudentBatchStatusRequest;
import com.yunshu.zhixue.modules.student.dto.StudentDetailResponse;
import com.yunshu.zhixue.modules.student.dto.StudentListItem;
import com.yunshu.zhixue.modules.student.dto.StudentStatusRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 学员管理（A-U01~A-U08）。学员由前台注册产生，管理端只读资料、仅可改状态与删除。
 */
public interface StudentService {

    PageResult<StudentListItem> list(String keyword, Integer status, int page, int pageSize);

    void updateStatus(long id, StudentStatusRequest request);

    void batchStatus(StudentBatchStatusRequest request);

    void delete(long id);

    void batchDelete(StudentBatchIdsRequest request);

    StudentDetailResponse detail(long id);

    PageResult<InterviewRecordItem> interviewRecords(long id, int page, int pageSize);

    /** 按筛选导出（A-U08）：10 列全量、单次上限 1 万行、文件名 学员列表_*.xlsx（RFC 5987）。 */
    void writeExport(String keyword, Integer status, HttpServletResponse response);
}
