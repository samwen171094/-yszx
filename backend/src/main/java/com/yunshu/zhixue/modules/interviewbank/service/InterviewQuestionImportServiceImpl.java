package com.yunshu.zhixue.modules.interviewbank.service;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.context.AnalysisContext;
import com.alibaba.excel.event.AnalysisEventListener;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yunshu.zhixue.common.constant.RedisKeys;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.exception.ImportValidationException;
import com.yunshu.zhixue.common.response.FileErrorItem;
import com.yunshu.zhixue.modules.interviewbank.dto.InterviewImportConfirmRequest;
import com.yunshu.zhixue.modules.interviewbank.dto.InterviewImportConfirmResponse;
import com.yunshu.zhixue.modules.interviewbank.dto.InterviewImportPayload;
import com.yunshu.zhixue.modules.interviewbank.dto.InterviewImportPreviewResponse;
import com.yunshu.zhixue.modules.interviewbank.dto.InterviewImportRow;
import com.yunshu.zhixue.modules.interviewbank.dto.InterviewImportSubjectSummary;
import com.yunshu.zhixue.modules.interviewbank.dto.InterviewImportWarning;
import com.yunshu.zhixue.modules.interviewbank.entity.InterviewQuestion;
import com.yunshu.zhixue.modules.interviewbank.mapper.InterviewQuestionMapper;
import com.yunshu.zhixue.modules.subject.dto.SubjectCard;
import com.yunshu.zhixue.modules.subject.service.SubjectDirectoryService;
import com.yunshu.zhixue.modules.system.service.OperationLogService;
import com.yunshu.zhixue.security.LoginUser;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 面试题库 Excel 导入（A-I07/A-I08/A-I15）。表头 6 列按名称识别、列顺序可变；必需列 所属学科/题干；
 * 任一行无效整份拒绝（30005 + fileErrors）；警告行照常入库（当前仅「难度留空」）；不查重；
 * 入库即已上架（status=1），来源三字段留痕（source_type=3 / 文件名 / 数据行序号）。
 */
@Service
public class InterviewQuestionImportServiceImpl implements InterviewQuestionImportService {

    private static final Logger log = LoggerFactory.getLogger(InterviewQuestionImportServiceImpl.class);
    private static final long MAX_IMPORT_SIZE = 5L * 1024 * 1024;
    private static final int MAX_IMPORT_ROWS = 500;
    private static final int PREVIEW_ROW_LIMIT = 200;
    private static final int WARNING_ROW_LIMIT = 200;
    private static final Duration PREVIEW_TTL = Duration.ofMinutes(30);
    private static final int SOURCE_IMPORT = 3;

    private static final String COL_SUBJECT = "所属学科";
    private static final String COL_CONTENT = "题干";
    private static final String COL_DIFFICULTY = "难度";
    private static final String COL_TOPIC = "主题";
    private static final String COL_TAGS = "标签";
    private static final String COL_ANSWER = "参考答案";

    private static final List<String> HEAD = List.of(COL_SUBJECT, COL_CONTENT, COL_DIFFICULTY, COL_TOPIC, COL_TAGS, COL_ANSWER);

    private final InterviewQuestionMapper interviewQuestionMapper;
    private final SubjectDirectoryService subjectDirectoryService;
    private final OperationLogService operationLogService;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public InterviewQuestionImportServiceImpl(InterviewQuestionMapper interviewQuestionMapper,
                                              SubjectDirectoryService subjectDirectoryService,
                                              OperationLogService operationLogService,
                                              StringRedisTemplate redisTemplate,
                                              ObjectMapper objectMapper) {
        this.interviewQuestionMapper = interviewQuestionMapper;
        this.subjectDirectoryService = subjectDirectoryService;
        this.operationLogService = operationLogService;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    // ------------------------------------------------------------------
    // A-I07 两段式① 预览
    // ------------------------------------------------------------------

    @Override
    public InterviewImportPreviewResponse previewImport(MultipartFile file, LoginUser current) {
        ParsedExcel parsed = parseExcel(file);

        Map<String, SubjectCard> subjectByName = new LinkedHashMap<>();
        for (SubjectCard card : subjectDirectoryService.listCards()) {
            subjectByName.put(card.name(), card);
        }

        List<FileErrorItem> rowErrors = new ArrayList<>();
        List<SequencedDraft> drafts = new ArrayList<>();
        List<InterviewImportWarning> warningRows = new ArrayList<>();
        int warningCount = 0;
        int sourceSeq = 0;

        for (RawRow rawRow : parsed.rows()) {
            List<FileErrorItem> errors = new ArrayList<>();
            List<String> warnings = new ArrayList<>();
            ImportDraft draft = parseRow(rawRow, subjectByName, errors, warnings);
            if (draft == null) {
                rowErrors.addAll(errors);
                continue;
            }
            sourceSeq++;
            drafts.add(new SequencedDraft(sourceSeq, draft));
            if (!warnings.isEmpty()) {
                warningCount++;
                if (warningRows.size() < WARNING_ROW_LIMIT) {
                    warningRows.add(new InterviewImportWarning(rawRow.row(), String.join("；", warnings)));
                }
            }
        }
        // 任一行无效 → 整份拒绝，一行不写库
        if (!rowErrors.isEmpty()) {
            throw new ImportValidationException(rowErrors);
        }

        // rows 明细 ≤200 行，超出置 truncated
        boolean truncated = drafts.size() > PREVIEW_ROW_LIMIT;
        List<InterviewImportRow> previewRows = new ArrayList<>();
        for (int i = 0; i < drafts.size() && i < PREVIEW_ROW_LIMIT; i++) {
            ImportDraft draft = drafts.get(i).draft();
            previewRows.add(new InterviewImportRow(
                    draft.row(), draft.subjectName(), draft.content(), draft.topic(),
                    draft.difficulty(), draft.tags()));
        }

        List<InterviewImportSubjectSummary> subjectSummary = summarizeSubjects(drafts);

        String previewToken = UUID.randomUUID().toString().replace("-", "");
        InterviewImportPayload payload = new InterviewImportPayload(
                parsed.fileName(),
                drafts.stream().map(item -> new InterviewImportPayload.InterviewImportDraft(
                        item.sourceSeq(),
                        item.draft().subjectId(),
                        item.draft().content(),
                        item.draft().referenceAnswer(),
                        item.draft().topic(),
                        item.draft().difficulty(),
                        item.draft().tags()
                )).toList());
        try {
            redisTemplate.opsForValue().set(
                    RedisKeys.interviewImportPreview(current.getUserId(), previewToken),
                    objectMapper.writeValueAsString(payload),
                    PREVIEW_TTL
            );
        } catch (JsonProcessingException ex) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "导入预览暂存失败");
        }

        return new InterviewImportPreviewResponse(
                parsed.fileName(),
                parsed.fileSize(),
                drafts.size(),
                subjectSummary,
                warningCount,
                warningRows,
                previewRows,
                truncated,
                previewToken);
    }

    // ------------------------------------------------------------------
    // A-I08 两段式② 确认入库
    // ------------------------------------------------------------------

    @Override
    @Transactional
    public InterviewImportConfirmResponse confirmImport(InterviewImportConfirmRequest request,
                                                        LoginUser current, String ip) {
        String key = RedisKeys.interviewImportPreview(current.getUserId(), request.previewToken());
        String json = redisTemplate.opsForValue().get(key);
        if (json == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "导入预览 token 已失效，请重新上传");
        }
        InterviewImportPayload payload;
        try {
            payload = objectMapper.readValue(json, InterviewImportPayload.class);
        } catch (JsonProcessingException ex) {
            throw new BizException(ErrorCode.NOT_FOUND, "导入预览 token 已失效，请重新上传");
        }
        if (payload.rows().isEmpty()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "预览数据为空，请重新上传");
        }

        for (InterviewImportPayload.InterviewImportDraft row : payload.rows()) {
            InterviewQuestion question = new InterviewQuestion();
            question.setSubjectId(row.subjectId());
            question.setContent(row.content());
            question.setReferenceAnswer(row.referenceAnswer());
            question.setTopic(row.topic());
            question.setDifficulty(row.difficulty());
            question.setTags(row.tags());
            question.setSourceType(SOURCE_IMPORT);
            question.setSourceDocName(payload.fileName());
            question.setSourceSeq(row.sourceSeq());
            question.setStatus(1);
            question.setDeleteFlag(0);
            interviewQuestionMapper.insert(question);
        }

        operationLogService.recordAsync(
                current.getUserId(),
                current.getAccount(),
                "新增",
                "面试题",
                "导入 " + payload.fileName() + "（共 " + payload.rows().size() + " 题）",
                ip
        );
        redisTemplate.delete(key);
        return new InterviewImportConfirmResponse(payload.rows().size());
    }

    // ------------------------------------------------------------------
    // A-I15 模板下载（6 列表头 + 1 行示例）
    // ------------------------------------------------------------------

    @Override
    public void writeImportTemplate(HttpServletResponse response) {
        List<List<String>> head = HEAD.stream().map(List::of).toList();
        List<List<String>> data = List.of(List.of(
                "AI应用与智能体开发",
                "示例：请简述你对大模型的理解。",
                "中等",
                "主题示例",
                "标签示例",
                "参考答案示例文本（可多行，保留换行）"
        ));

        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=\"interview_question_import_template.xlsx\"");
        try {
            EasyExcel.write(response.getOutputStream())
                    .head(head)
                    .sheet("面试题导入模板")
                    .doWrite(data);
        } catch (IOException ex) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "模板生成失败");
        }
    }

    // ------------------------------------------------------------------
    // Excel 解析（按表头名识别列、列顺序可变、取首个工作表）
    // ------------------------------------------------------------------

    private ParsedExcel parseExcel(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException(ErrorCode.FILE_INVALID, "请选择 Excel 文件");
        }
        if (file.getSize() > MAX_IMPORT_SIZE) {
            throw new BizException(ErrorCode.FILE_INVALID, "Excel 文件不能超过 5MB");
        }
        String fileName = file.getOriginalFilename();
        if (fileName != null && fileName.length() > 255) {
            throw new BizException(ErrorCode.PARAM_INVALID, "文件名不能超过 255 位");
        }
        String lowerName = fileName == null ? "" : fileName.toLowerCase(Locale.ROOT);
        if (!lowerName.endsWith(".xlsx") && !lowerName.endsWith(".xls")) {
            throw new BizException(ErrorCode.FILE_INVALID, "仅支持 .xlsx/.xls 文件");
        }
        validateExcelMagic(file);

        Map<Integer, String> headers = new LinkedHashMap<>();
        List<RawRow> rows = new ArrayList<>();
        boolean[] tooMany = {false};

        try (InputStream inputStream = file.getInputStream()) {
            EasyExcel.read(inputStream, new AnalysisEventListener<Map<Integer, String>>() {
                @Override
                public void invokeHeadMap(Map<Integer, String> headMap, AnalysisContext context) {
                    headMap.forEach((index, value) ->
                            headers.put(index, applyAlias(normalizeHeader(value))));
                }

                @Override
                public void invoke(Map<Integer, String> data, AnalysisContext context) {
                    if (rows.size() >= MAX_IMPORT_ROWS) {
                        tooMany[0] = true;
                        context.interrupt();
                        return;
                    }
                    int rowNumber = context.readRowHolder().getRowIndex() + 1;
                    Map<String, String> values = new HashMap<>();
                    headers.forEach((index, name) -> values.put(name, normalizeCell(data.get(index))));
                    rows.add(new RawRow(rowNumber, values));
                }

                @Override
                public void doAfterAllAnalysed(AnalysisContext context) {
                    // no-op
                }
            }).headRowNumber(1).sheet(0).doRead();
        } catch (Exception ex) {
            log.warn("Excel 解析失败: {}", ex.getMessage(), ex);
            throw new BizException(ErrorCode.FILE_INVALID, "Excel 文件解析失败，请确认文件格式正确");
        }

        if (tooMany[0]) {
            throw new BizException(ErrorCode.PARAM_INVALID, "单次最多导入 " + MAX_IMPORT_ROWS + " 行，请分批导入");
        }
        if (headers.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "未识别到表头");
        }
        Set<String> headerNames = new LinkedHashSet<>(headers.values());
        List<String> missing = new ArrayList<>();
        for (String required : List.of(COL_SUBJECT, COL_CONTENT)) {
            if (!headerNames.contains(required)) {
                missing.add(required);
            }
        }
        if (!missing.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "缺少必需列：" + String.join("、", missing));
        }
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "Excel 中没有数据行");
        }
        return new ParsedExcel(fileName, file.getSize(), rows);
    }

    /** 非 Excel 内容 → 10008（口径同 A-Q12 魔数校验，堵 EasyExcel CSV 容错回退）。 */
    private void validateExcelMagic(MultipartFile file) {
        try (InputStream inputStream = file.getInputStream()) {
            byte[] magic = inputStream.readNBytes(4);
            boolean isXlsx = magic.length >= 2 && magic[0] == 'P' && magic[1] == 'K';
            boolean isXls = magic.length >= 4
                    && (magic[0] & 0xFF) == 0xD0 && (magic[1] & 0xFF) == 0xCF
                    && (magic[2] & 0xFF) == 0x11 && (magic[3] & 0xFF) == 0xE0;
            if (!isXlsx && !isXls) {
                throw new BizException(ErrorCode.FILE_INVALID, "文件类型或大小不符");
            }
        } catch (IOException ex) {
            throw new BizException(ErrorCode.FILE_INVALID, "文件类型或大小不符");
        }
    }

    // ------------------------------------------------------------------
    // 逐行校验（导入校验口径 ①~⑦）
    // ------------------------------------------------------------------

    private ImportDraft parseRow(RawRow rawRow,
                                 Map<String, SubjectCard> subjectByName,
                                 List<FileErrorItem> errors,
                                 List<String> warnings) {
        int row = rawRow.row();
        Map<String, String> values = rawRow.values();
        int errorCountBefore = errors.size();

        // ① 所属学科按 subject.name 唯一命中，不自动创建
        String subjectName = value(values, COL_SUBJECT);
        Long subjectId = null;
        if (subjectName.isEmpty()) {
            errors.add(new FileErrorItem(row, COL_SUBJECT, "所属学科不能为空"));
        } else {
            SubjectCard card = subjectByName.get(subjectName);
            if (card == null) {
                errors.add(new FileErrorItem(row, COL_SUBJECT, "所属学科「" + subjectName + "」不存在"));
            } else {
                subjectId = card.id();
            }
        }

        // ② 题干非空 ≤2000
        String content = value(values, COL_CONTENT);
        if (content.isEmpty()) {
            errors.add(new FileErrorItem(row, COL_CONTENT, "题干不能为空"));
        } else if (content.length() > 2000) {
            errors.add(new FileErrorItem(row, COL_CONTENT, "题干不能超过 2000 字符"));
        }

        // ③ 难度：留空默认中等（警告），无法识别该行无效
        Integer difficulty;
        String difficultyText = value(values, COL_DIFFICULTY);
        if (difficultyText.isEmpty()) {
            difficulty = 2;
            warnings.add("难度未填写，默认按中等处理");
        } else {
            difficulty = parseDifficulty(difficultyText);
            if (difficulty == null) {
                errors.add(new FileErrorItem(row, COL_DIFFICULTY, "难度不正确（简单/中等/困难）"));
            }
        }

        // ④ 主题 ≤50 原样落库，留空=未分类；不因主题取值拒绝行
        String topic = trimToNull(value(values, COL_TOPIC));
        if (topic != null && topic.length() > 50) {
            errors.add(new FileErrorItem(row, COL_TOPIC, "主题不能超过 50 字符"));
        }

        // ⑤ 标签口径
        String tags = parseTags(value(values, COL_TAGS));
        if (tags != null && tags.length() > 255) {
            errors.add(new FileErrorItem(row, COL_TAGS, "标签拆分后拼接不能超过 255 位"));
        }

        // ⑥ 参考答案自由文本、保留换行、可留空
        String referenceAnswer = trimToNull(value(values, COL_ANSWER));
        if (referenceAnswer != null && referenceAnswer.length() > 20000) {
            errors.add(new FileErrorItem(row, COL_ANSWER, "参考答案不能超过 20000 字符"));
        }

        if (errors.size() != errorCountBefore) {
            return null;
        }
        return new ImportDraft(row, subjectId, subjectName, content, referenceAnswer, topic, difficulty, tags);
    }

    /** ⑦ 涉及学科汇总，顺序对齐学科字典（sort_order 升序）。 */
    private List<InterviewImportSubjectSummary> summarizeSubjects(List<SequencedDraft> drafts) {
        Map<Long, Integer> counts = new LinkedHashMap<>();
        for (SequencedDraft item : drafts) {
            counts.merge(item.draft().subjectId(), 1, Integer::sum);
        }
        List<InterviewImportSubjectSummary> result = new ArrayList<>();
        for (SubjectCard card : subjectDirectoryService.listCards()) {
            Integer count = counts.get(card.id());
            if (count != null) {
                result.add(new InterviewImportSubjectSummary(card.id(), card.name(), count));
            }
        }
        return result;
    }

    private static Integer parseDifficulty(String text) {
        return switch (text) {
            case "简单", "易", "1" -> 1;
            case "中等", "中", "2" -> 2;
            case "困难", "难", "3" -> 3;
            default -> null;
        };
    }

    /** 标签口径：按 , ， 、 ; ； 拆分去重后以半角逗号拼接。 */
    private static String parseTags(String cell) {
        if (cell.isEmpty()) {
            return null;
        }
        Set<String> unique = new LinkedHashSet<>();
        for (String part : cell.split("[,，、;;；]+")) {
            String item = part.trim();
            if (!item.isEmpty()) {
                unique.add(item);
            }
        }
        return unique.isEmpty() ? null : String.join(",", unique);
    }

    /** 表头别名归一（方向→所属学科、题目→题干、知识点→主题）。 */
    private static String applyAlias(String header) {
        return switch (header) {
            case "方向" -> COL_SUBJECT;
            case "题目" -> COL_CONTENT;
            case "知识点" -> COL_TOPIC;
            default -> header;
        };
    }

    private static String value(Map<String, String> values, String key) {
        String value = values.get(key);
        return value == null ? "" : value.trim();
    }

    private static String normalizeHeader(String value) {
        return value == null ? "" : value.replace("﻿", "").trim();
    }

    private static String normalizeCell(String value) {
        return value == null ? "" : value.trim();
    }

    private static String trimToNull(String value) {
        if (value == null || value.isEmpty()) {
            return null;
        }
        return value;
    }

    private record RawRow(int row, Map<String, String> values) {
    }

    private record ParsedExcel(String fileName, long fileSize, List<RawRow> rows) {
    }

    private record ImportDraft(
            int row,
            Long subjectId,
            String subjectName,
            String content,
            String referenceAnswer,
            String topic,
            Integer difficulty,
            String tags
    ) {
    }

    /** 追踪数据行序号（source_seq，从 1 开始）。 */
    private record SequencedDraft(int sourceSeq, ImportDraft draft) {
    }
}
