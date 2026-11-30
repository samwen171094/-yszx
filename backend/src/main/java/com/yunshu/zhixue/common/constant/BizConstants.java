package com.yunshu.zhixue.common.constant;

import java.time.Duration;

/**
 * 固定业务阈值（D13：不做后台可配置，统一收敛为常量）。
 */
public final class BizConstants {

    private BizConstants() {
    }

    /** 面试每日配额（次）。 */
    public static final int INTERVIEW_DAILY_QUOTA = 5;

    /** 面试默认 / 最少 / 最多题量。 */
    public static final int INTERVIEW_DEFAULT_QUESTION_COUNT = 10;
    public static final int INTERVIEW_MIN_QUESTION_COUNT = 3;
    public static final int INTERVIEW_MAX_QUESTION_COUNT = 15;

    /** 单题作答超时。 */
    public static final Duration INTERVIEW_QUESTION_TIMEOUT = Duration.ofMinutes(5);

    /** 简答批改通过分。 */
    public static final int SIMPLE_ANSWER_PASS_SCORE = 6;

    /** 批量导入单次上限（行）。 */
    public static final int MAX_IMPORT_ROWS = 500;

    /** 分页默认值与上限（04 §2.4）。 */
    public static final int DEFAULT_PAGE = 1;
    public static final int DEFAULT_PAGE_SIZE = 10;
    public static final int MAX_PAGE_SIZE = 100;
}
