package com.yunshu.zhixue.modules.question.service;

import java.util.List;

/**
 * 题库 Excel 14 列契约（A-Q12/A-Q14/A-Q15 共用，列结构导入导出一致、可回灌）。
 * 列顺序可变、按表头名识别；兼容旧表头别名「题目→题干」「类型→题型」。
 */
public final class QuestionColumns {

    public static final String COL_SUBJECT = "学科";
    public static final String COL_STAGE = "阶段";
    public static final String COL_CONTENT = "题干";
    public static final String COL_TYPE = "题型";
    public static final String COL_DIFFICULTY = "难度";
    public static final String COL_ANSWER = "正确答案";
    public static final String COL_ANALYSIS = "解析";
    public static final String COL_TAGS = "标签";

    public static final List<String> OPTION_COLUMNS =
            List.of("选项A", "选项B", "选项C", "选项D", "选项E", "选项F");

    /** 表头顺序：学科、阶段、题干、题型、难度、选项A~F、正确答案、解析、标签。 */
    public static final List<String> HEAD = List.of(
            COL_SUBJECT, COL_STAGE, COL_CONTENT, COL_TYPE, COL_DIFFICULTY,
            "选项A", "选项B", "选项C", "选项D", "选项E", "选项F",
            COL_ANSWER, COL_ANALYSIS, COL_TAGS);

    private QuestionColumns() {
    }

    /** 表头别名归一（兼容旧表头）。 */
    public static String applyAlias(String header) {
        return switch (header) {
            case "题目" -> COL_CONTENT;
            case "类型" -> COL_TYPE;
            default -> header;
        };
    }

    public static String typeLabel(Integer type) {
        return switch (type) {
            case 1 -> "单选";
            case 2 -> "多选";
            case 3 -> "判断";
            case 4 -> "简答";
            default -> "";
        };
    }

    public static String difficultyLabel(Integer difficulty) {
        return switch (difficulty) {
            case 1 -> "简单";
            case 2 -> "中等";
            case 3 -> "困难";
            default -> "";
        };
    }
}
