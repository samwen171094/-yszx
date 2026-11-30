package com.yunshu.zhixue.modules.question.service;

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
import com.yunshu.zhixue.modules.question.dto.QuestionImportConfirmRequest;
import com.yunshu.zhixue.modules.question.dto.QuestionImportConfirmResponse;
import com.yunshu.zhixue.modules.question.dto.QuestionImportPayload;
import com.yunshu.zhixue.modules.question.dto.QuestionImportPreviewResponse;
import com.yunshu.zhixue.modules.question.dto.QuestionImportWarning;
import com.yunshu.zhixue.modules.question.entity.Question;
import com.yunshu.zhixue.modules.question.entity.QuestionOption;
import com.yunshu.zhixue.modules.question.mapper.QuestionMapper;
import com.yunshu.zhixue.modules.question.mapper.QuestionOptionMapper;
import com.yunshu.zhixue.modules.subject.dto.StageCard;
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
import java.util.TreeSet;
import java.util.UUID;

/**
 * 题库 Excel 导入（A-Q12/A-Q13/A-Q14）。单张工作表混排四种题型；必需列 学科/阶段/题干/题型/难度；
 * 任一行无效整份拒绝（30005 + fileErrors）；警告行照常入库；不查重。
 */
@Service
public class QuestionImportServiceImpl implements QuestionImportService {

    private static final Logger log = LoggerFactory.getLogger(QuestionImportServiceImpl.class);
    private static final long MAX_IMPORT_SIZE = 5L * 1024 * 1024;
    private static final int MAX_IMPORT_ROWS = 500;
    private static final int WARNING_ROW_LIMIT = 200;
    private static final Duration PREVIEW_TTL = Duration.ofMinutes(30);

    private static final int TYPE_SINGLE = 1;
    private static final int TYPE_MULTI = 2;
    private static final int TYPE_JUDGE = 3;
    private static final int TYPE_SHORT = 4;

    private final QuestionMapper questionMapper;
    private final QuestionOptionMapper questionOptionMapper;
    private final SubjectDirectoryService subjectDirectoryService;
    private final OperationLogService operationLogService;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public QuestionImportServiceImpl(QuestionMapper questionMapper,
                                     QuestionOptionMapper questionOptionMapper,
                                     SubjectDirectoryService subjectDirectoryService,
                                     OperationLogService operationLogService,
                                     StringRedisTemplate redisTemplate,
                                     ObjectMapper objectMapper) {
        this.questionMapper = questionMapper;
        this.questionOptionMapper = questionOptionMapper;
        this.subjectDirectoryService = subjectDirectoryService;
        this.operationLogService = operationLogService;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    // ------------------------------------------------------------------
    // A-Q12 两段式① 预览
    // ------------------------------------------------------------------

    @Override
    public QuestionImportPreviewResponse previewImport(MultipartFile file, LoginUser current) {
        ParsedExcel parsed = parseExcel(file);

        Map<String, Long> subjectIdByName = new HashMap<>();
        for (SubjectCard card : subjectDirectoryService.listCards()) {
            subjectIdByName.put(card.name(), card.id());
        }
        Map<String, Long> stageIdByKey = new HashMap<>();
        for (StageCard stage : subjectDirectoryService.listStages()) {
            stageIdByKey.put(stage.subjectId() + "|" + stage.name(), stage.id());
        }

        List<FileErrorItem> rowErrors = new ArrayList<>();
        List<ImportDraft> drafts = new ArrayList<>();
        for (RawRow rawRow : parsed.rows()) {
            List<FileErrorItem> errors = new ArrayList<>();
            List<String> warnings = new ArrayList<>();
            ImportDraft draft = parseRow(rawRow, subjectIdByName, stageIdByKey, errors, warnings);
            if (draft == null) {
                rowErrors.addAll(errors);
            } else {
                drafts.add(draft);
            }
        }
        // 任一行无效 → 整份拒绝，一行不写库
        if (!rowErrors.isEmpty()) {
            throw new ImportValidationException(rowErrors);
        }

        int warningCount = 0;
        boolean truncated = false;
        List<QuestionImportWarning> warningRows = new ArrayList<>();
        for (ImportDraft draft : drafts) {
            if (!draft.warnings().isEmpty()) {
                warningCount++;
                if (warningRows.size() < WARNING_ROW_LIMIT) {
                    warningRows.add(new QuestionImportWarning(draft.row(), String.join("；", draft.warnings())));
                } else {
                    truncated = true;
                }
            }
        }

        String token = UUID.randomUUID().toString().replace("-", "");
        QuestionImportPayload payload = new QuestionImportPayload(
                parsed.fileName(),
                drafts.stream().map(draft -> new QuestionImportPayload.QuestionImportRow(
                        draft.row(),
                        draft.stageId(),
                        draft.type(),
                        draft.difficulty(),
                        draft.content(),
                        draft.optionTexts(),
                        draft.correctIndexes(),
                        draft.answer(),
                        draft.analysis(),
                        draft.tags()
                )).toList());
        try {
            redisTemplate.opsForValue().set(
                    RedisKeys.questionImportPreview(current.getUserId(), token),
                    objectMapper.writeValueAsString(payload),
                    PREVIEW_TTL
            );
        } catch (JsonProcessingException ex) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "导入预览暂存失败");
        }

        return new QuestionImportPreviewResponse(
                token,
                parsed.fileName(),
                drafts.size(),
                drafts.size() - warningCount,
                warningCount,
                warningRows,
                truncated);
    }

    // ------------------------------------------------------------------
    // A-Q13 两段式② 确认入库
    // ------------------------------------------------------------------

    @Override
    @Transactional
    public QuestionImportConfirmResponse confirmImport(QuestionImportConfirmRequest request,
                                                       LoginUser current, String ip) {
        String key = RedisKeys.questionImportPreview(current.getUserId(), request.token());
        String json = redisTemplate.opsForValue().get(key);
        if (json == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "导入预览 token 已失效，请重新上传");
        }
        QuestionImportPayload payload;
        try {
            payload = objectMapper.readValue(json, QuestionImportPayload.class);
        } catch (JsonProcessingException ex) {
            throw new BizException(ErrorCode.NOT_FOUND, "导入预览 token 已失效，请重新上传");
        }
        if (payload.rows().isEmpty()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "预览数据为空，请重新上传");
        }

        for (QuestionImportPayload.QuestionImportRow row : payload.rows()) {
            Question question = new Question();
            question.setStageId(row.stageId());
            question.setType(row.type());
            question.setDifficulty(row.difficulty());
            question.setContent(row.content());
            question.setAnswer(row.answer());
            question.setAnalysis(row.analysis());
            question.setTags(row.tags());
            question.setStatus(3);
            question.setDeleteFlag(0);
            questionMapper.insert(question);

            for (int i = 0; i < row.optionTexts().size(); i++) {
                QuestionOption option = new QuestionOption();
                option.setQuestionId(question.getId());
                option.setOptionKey(String.valueOf((char) ('A' + i)));
                option.setOptionText(row.optionTexts().get(i));
                option.setIsCorrect(row.correctIndexes().contains(i) ? 1 : 0);
                option.setSortOrder(i + 1);
                option.setDeleteFlag(0);
                questionOptionMapper.insert(option);
            }
        }

        operationLogService.recordAsync(
                current.getUserId(),
                current.getAccount(),
                "新增",
                "题目",
                "导入 " + payload.fileName() + "（共 " + payload.rows().size() + " 题）",
                ip
        );
        redisTemplate.delete(key);
        return new QuestionImportConfirmResponse(payload.rows().size());
    }

    // ------------------------------------------------------------------
    // A-Q14 模板下载
    // ------------------------------------------------------------------

    @Override
    public void writeImportTemplate(HttpServletResponse response) {
        List<List<String>> head = QuestionColumns.HEAD.stream().map(List::of).toList();
        List<List<String>> data = List.of(
                List.of("AI应用与智能体开发", "阶段名称示例",
                        "示例：下列哪种类型不是 Collection 类型的集合？", "单选", "简单",
                        "List", "Set", "Map", "Queue", "", "",
                        "C", "Map 接口是与 Collection 并列的顶级接口", "标签示例"),
                List.of("AI应用与智能体开发", "阶段名称示例",
                        "示例：下列哪些说法是正确的？", "多选", "中等",
                        "选项一", "选项二", "选项三", "", "", "",
                        "A,B", "示例解析", "标签示例"),
                List.of("AI应用与智能体开发", "阶段名称示例",
                        "示例：1 + 1 = 2。", "判断", "简单",
                        "", "", "", "", "", "",
                        "正确", "", ""),
                List.of("AI应用与智能体开发", "阶段名称示例",
                        "示例：请简述面向对象的三大特性。", "简答", "中等",
                        "", "", "", "", "", "",
                        "封装、继承、多态", "", "")
        );

        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=\"question_import_template.xlsx\"");
        try {
            EasyExcel.write(response.getOutputStream())
                    .head(head)
                    .sheet("题库导入模板")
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
                            headers.put(index, QuestionColumns.applyAlias(normalizeHeader(value))));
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
        for (String required : List.of(QuestionColumns.COL_SUBJECT, QuestionColumns.COL_STAGE,
                QuestionColumns.COL_CONTENT, QuestionColumns.COL_TYPE, QuestionColumns.COL_DIFFICULTY)) {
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
        return new ParsedExcel(fileName, rows);
    }

    /**
     * 非 Excel 内容 → 10008（A-Q12 文件级失败口径）。EasyExcel 对任意文本会按 CSV 容错解析，
     * 不校验魔数时垃圾文件会误报「缺少必需列」；这里按 xlsx=PK、xls=OLE2 文件头兜底。
     */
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
    // 逐行校验（题型/答案取值、阶段定位、标签口径）
    // ------------------------------------------------------------------

    private ImportDraft parseRow(RawRow rawRow,
                                 Map<String, Long> subjectIdByName,
                                 Map<String, Long> stageIdByKey,
                                 List<FileErrorItem> errors,
                                 List<String> warnings) {
        int row = rawRow.row();
        Map<String, String> values = rawRow.values();
        int errorCountBefore = errors.size();

        String subjectName = value(values, QuestionColumns.COL_SUBJECT);
        if (subjectName.isEmpty()) {
            errors.add(new FileErrorItem(row, QuestionColumns.COL_SUBJECT, "学科不能为空"));
        }
        String stageName = value(values, QuestionColumns.COL_STAGE);
        if (stageName.isEmpty()) {
            errors.add(new FileErrorItem(row, QuestionColumns.COL_STAGE, "阶段不能为空"));
        }
        String content = value(values, QuestionColumns.COL_CONTENT);
        if (content.isEmpty()) {
            errors.add(new FileErrorItem(row, QuestionColumns.COL_CONTENT, "题干不能为空"));
        } else if (content.length() > 10000) {
            errors.add(new FileErrorItem(row, QuestionColumns.COL_CONTENT, "题干不能超过 10000 位"));
        }
        Integer type = parseType(value(values, QuestionColumns.COL_TYPE));
        if (type == null) {
            errors.add(new FileErrorItem(row, QuestionColumns.COL_TYPE, "题型不正确（单选/多选/判断/简答）"));
        }
        Integer difficulty = parseDifficulty(value(values, QuestionColumns.COL_DIFFICULTY));
        if (difficulty == null) {
            errors.add(new FileErrorItem(row, QuestionColumns.COL_DIFFICULTY, "难度不正确（简单/中等/困难）"));
        }

        // 阶段定位：学科名全局唯一命中 → 学科下阶段名唯一命中；不自动创建（阶段定位口径）
        Long stageId = null;
        if (!subjectName.isEmpty()) {
            Long subjectId = subjectIdByName.get(subjectName);
            if (subjectId == null) {
                errors.add(new FileErrorItem(row, QuestionColumns.COL_SUBJECT, "学科「" + subjectName + "」不存在"));
            } else if (!stageName.isEmpty()) {
                stageId = stageIdByKey.get(subjectId + "|" + stageName);
                if (stageId == null) {
                    errors.add(new FileErrorItem(row, QuestionColumns.COL_STAGE,
                            "阶段「" + stageName + "」在学科「" + subjectName + "」下不存在"));
                }
            }
        }

        List<String> optionTexts = List.of();
        List<Integer> correctIndexes = List.of();
        String answer = null;
        if (type != null && (type == TYPE_SINGLE || type == TYPE_MULTI)) {
            List<String> filled = new ArrayList<>();
            List<Integer> filledColumns = new ArrayList<>();
            for (int i = 0; i < QuestionColumns.OPTION_COLUMNS.size(); i++) {
                String cell = value(values, QuestionColumns.OPTION_COLUMNS.get(i));
                if (!cell.isEmpty()) {
                    filled.add(cell);
                    filledColumns.add(i);
                }
            }
            if (filled.size() < 2) {
                errors.add(new FileErrorItem(row, QuestionColumns.COL_TYPE, "单选/多选至少填写 2 个选项"));
            }
            for (String text : filled) {
                if (text.length() > 500) {
                    errors.add(new FileErrorItem(row, QuestionColumns.COL_TYPE, "选项内容不能超过 500 位"));
                    break;
                }
            }
            String answerCell = value(values, QuestionColumns.COL_ANSWER);
            List<Integer> letters = parseAnswerLetters(answerCell);
            if (answerCell.isEmpty()) {
                errors.add(new FileErrorItem(row, QuestionColumns.COL_ANSWER, "正确答案不能为空"));
            } else if (letters == null) {
                errors.add(new FileErrorItem(row, QuestionColumns.COL_ANSWER, "正确答案须为选项字母（如 C 或 A,B）"));
            } else {
                for (int letter : letters) {
                    if (!filledColumns.contains(letter)) {
                        errors.add(new FileErrorItem(row, QuestionColumns.COL_ANSWER,
                                "正确答案「" + (char) ('A' + letter) + "」未命中已填写的选项列"));
                    }
                }
                if (type == TYPE_SINGLE && letters.size() != 1) {
                    errors.add(new FileErrorItem(row, QuestionColumns.COL_ANSWER, "单选题正确答案须恰有 1 个"));
                }
            }
            if (letters != null) {
                optionTexts = filled;
                correctIndexes = letters.stream().map(filledColumns::indexOf).toList();
            }
        } else if (type != null && type == TYPE_JUDGE) {
            if (optionsAnyFilled(values)) {
                warnings.add("判断题选项列已忽略");
            }
            String cell = value(values, QuestionColumns.COL_ANSWER);
            answer = normalizeJudgeAnswer(cell);
            if (answer == null) {
                errors.add(new FileErrorItem(row, QuestionColumns.COL_ANSWER, cell.isEmpty()
                        ? "判断题正确答案不能为空"
                        : "正确答案须为「正确」或「错误」（支持 对/错、是/否、√/×、T/F）"));
            }
        } else if (type != null) {
            if (optionsAnyFilled(values)) {
                warnings.add("简答题选项列已忽略");
            }
            answer = trimToNull(value(values, QuestionColumns.COL_ANSWER));
            if (answer != null && answer.length() > 10000) {
                errors.add(new FileErrorItem(row, QuestionColumns.COL_ANSWER, "参考答案不能超过 10000 位"));
            }
        }

        String analysis = trimToNull(value(values, QuestionColumns.COL_ANALYSIS));
        if (analysis != null && analysis.length() > 10000) {
            errors.add(new FileErrorItem(row, QuestionColumns.COL_ANALYSIS, "解析不能超过 10000 位"));
        }
        String tags = parseTags(value(values, QuestionColumns.COL_TAGS));
        if (tags != null && tags.length() > 255) {
            errors.add(new FileErrorItem(row, QuestionColumns.COL_TAGS, "标签拆分后拼接不能超过 255 位"));
        }

        if (errors.size() != errorCountBefore) {
            return null;
        }
        return new ImportDraft(row, stageId, type, difficulty, content,
                optionTexts, correctIndexes, answer, analysis, tags, warnings);
    }

    /** 正确答案字母容错：分隔符 , ， 、 ; ； 空格 与连写（ABC）均可，大小写不敏感、去重升序。 */
    private static List<Integer> parseAnswerLetters(String cell) {
        if (cell.isEmpty()) {
            return null;
        }
        String cleaned = cell.replaceAll("[,，、;；\\s]", "");
        if (cleaned.isEmpty() || !cleaned.matches("(?i)[A-F]+")) {
            return null;
        }
        Set<Integer> letters = new TreeSet<>();
        for (char c : cleaned.toUpperCase(Locale.ROOT).toCharArray()) {
            letters.add(c - 'A');
        }
        return new ArrayList<>(letters);
    }

    /** 判断题答案容错文本统一落「正确/错误」。 */
    private static String normalizeJudgeAnswer(String cell) {
        return switch (cell) {
            case "正确", "对", "是", "√", "T", "t", "TRUE", "true" -> "正确";
            case "错误", "错", "否", "×", "X", "x", "F", "f", "FALSE", "false" -> "错误";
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

    private static Integer parseType(String text) {
        return switch (text) {
            case "单选", "单选题" -> TYPE_SINGLE;
            case "多选", "多选题" -> TYPE_MULTI;
            case "判断", "判断题" -> TYPE_JUDGE;
            case "简答", "简答题" -> TYPE_SHORT;
            default -> null;
        };
    }

    private static Integer parseDifficulty(String text) {
        return switch (text) {
            case "简单", "易", "1" -> 1;
            case "中等", "中", "2" -> 2;
            case "困难", "难", "3" -> 3;
            default -> null;
        };
    }

    private static boolean optionsAnyFilled(Map<String, String> values) {
        for (String column : QuestionColumns.OPTION_COLUMNS) {
            if (!value(values, column).isEmpty()) {
                return true;
            }
        }
        return false;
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

    private record ParsedExcel(String fileName, List<RawRow> rows) {
    }

    private record ImportDraft(
            int row,
            Long stageId,
            Integer type,
            Integer difficulty,
            String content,
            List<String> optionTexts,
            List<Integer> correctIndexes,
            String answer,
            String analysis,
            String tags,
            List<String> warnings
    ) {
    }
}
