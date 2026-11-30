package com.yunshu.zhixue.modules.question.service;

import com.yunshu.zhixue.modules.question.dto.QuestionImportConfirmRequest;
import com.yunshu.zhixue.modules.question.dto.QuestionImportConfirmResponse;
import com.yunshu.zhixue.modules.question.dto.QuestionImportPreviewResponse;
import com.yunshu.zhixue.security.LoginUser;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.multipart.MultipartFile;

/**
 * 题库 Excel 两段式导入与模板下载（A-Q12~A-Q14）。
 */
public interface QuestionImportService {

    QuestionImportPreviewResponse previewImport(MultipartFile file, LoginUser current);

    QuestionImportConfirmResponse confirmImport(QuestionImportConfirmRequest request, LoginUser current, String ip);

    void writeImportTemplate(HttpServletResponse response);
}
