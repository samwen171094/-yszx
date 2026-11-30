package com.yunshu.zhixue.modules.interviewbank.service;

import com.yunshu.zhixue.modules.interviewbank.dto.InterviewImportConfirmRequest;
import com.yunshu.zhixue.modules.interviewbank.dto.InterviewImportConfirmResponse;
import com.yunshu.zhixue.modules.interviewbank.dto.InterviewImportPreviewResponse;
import com.yunshu.zhixue.security.LoginUser;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.multipart.MultipartFile;

/**
 * 面试题库 Excel 两段式导入与模板下载（A-I07/A-I08/A-I15）。
 */
public interface InterviewQuestionImportService {

    InterviewImportPreviewResponse previewImport(MultipartFile file, LoginUser current);

    InterviewImportConfirmResponse confirmImport(InterviewImportConfirmRequest request,
                                                 LoginUser current, String ip);

    void writeImportTemplate(HttpServletResponse response);
}
