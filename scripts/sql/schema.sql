-- =============================================================================
-- 云枢智学 · 数据库初始化脚本（设计阶段唯一建表脚本 / 基线）
-- -----------------------------------------------------------------------------
-- 依据：docs/design/03.数据库设计.md（表结构、索引、枚举、种子）
--       docs/design/04.API接口设计.md 附录 A（权限码 9 组 33 项）
-- 规范：docs/rules/database-rules.md
--   · 统一自增主键 id BIGINT UNSIGNED
--   · 禁止物理外键（FOREIGN KEY），表间用 <实体>_id 逻辑关联，由应用层校验
--   · 业务唯一值使用唯一约束（uk_）
--   · 全站逻辑删除 delete_flag（例外：operation_log / role_permission / system_setting）
--   · DATETIME 统一 UTC 存储，展示层转 Asia/Shanghai
-- 交付：设计阶段唯一产物；实施阶段增量迁移脚本放
--       backend/src/main/resources/db/migration，不在此复制
-- 用法：空库初始化执行一次；种子使用显式主键，重复执行会因唯一键冲突失败（不做覆盖更新）
-- =============================================================================

CREATE DATABASE IF NOT EXISTS `yszx`
    DEFAULT CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

USE `yszx`;

SET NAMES utf8mb4;
SET time_zone = '+00:00';

-- =============================================================================
-- 1. 学员端账号（auth / student）
-- =============================================================================

-- 学员表
CREATE TABLE IF NOT EXISTS `student` (
    `id`                   BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `mobile`               VARCHAR(11)     NOT NULL COMMENT '手机号（11 位），登录账号',
    `password_hash`        VARCHAR(100)    NOT NULL COMMENT 'BCrypt 哈希',
    `nickname`             VARCHAR(50)     NOT NULL COMMENT '用户名（注册时应用层赋默认值，个人中心可编辑）',
    `avatar`               VARCHAR(500)    NULL COMMENT '头像 URL（MinIO）',
    `email`                VARCHAR(100)    NULL COMMENT '邮箱（全局唯一，允许多行 NULL）',
    `gender`               TINYINT         NOT NULL DEFAULT 0 COMMENT '0 保密 / 1 男 / 2 女',
    `preferred_subject_id` BIGINT UNSIGNED NULL COMMENT '偏好学科 → subject.id（新手引导）',
    `guide_finished`       TINYINT         NOT NULL DEFAULT 0 COMMENT '新手引导是否已看过：0 否 / 1 是',
    `status`               TINYINT         NOT NULL DEFAULT 1 COMMENT '1 已启用 / 0 已禁用',
    `last_login_at`        DATETIME        NULL COMMENT '最后登录时间（UTC）',
    `created_at`           DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
    `updated_at`           DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
    `delete_flag`          TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 否 / 1 是',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_student_mobile` (`mobile`),
    UNIQUE KEY `uk_student_email` (`email`),
    KEY `idx_student_created_at` (`created_at`),
    KEY `idx_student_status` (`status`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '学员';

-- =============================================================================
-- 2. 内容管理（subject / course / question / interviewbank / route）
-- =============================================================================

-- 学科表
CREATE TABLE IF NOT EXISTS `subject` (
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `name`        VARCHAR(50)     NOT NULL COMMENT '学科名称',
    `icon`        VARCHAR(50)     NOT NULL COMMENT '图标（Emoji）',
    `description` VARCHAR(255)    NOT NULL COMMENT '描述',
    `theme_color` VARCHAR(20)     NOT NULL DEFAULT '#000000' COMMENT '主题色',
    `sort_order`  INT             NOT NULL DEFAULT 0 COMMENT '排序（越小越靠前）',
    `created_at`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
    `updated_at`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
    `delete_flag` TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 否 / 1 是',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_subject_name` (`name`),
    KEY `idx_subject_sort` (`sort_order`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '学科';

-- 阶段表
CREATE TABLE IF NOT EXISTS `stage` (
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `subject_id`  BIGINT UNSIGNED NOT NULL COMMENT '学科 → subject.id',
    `name`        VARCHAR(50)     NOT NULL COMMENT '阶段名称',
    `icon`        VARCHAR(50)     NULL COMMENT '图标（留空取默认）',
    `sort_order`  INT             NOT NULL DEFAULT 0 COMMENT '排序',
    `status`      TINYINT         NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 禁用',
    `created_at`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
    `updated_at`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
    `delete_flag` TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 否 / 1 是',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_stage_subject_name` (`subject_id`, `name`),
    KEY `idx_stage_subject` (`subject_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '学科阶段';

-- B 站课程库
CREATE TABLE IF NOT EXISTS `course` (
    `id`               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `name`             VARCHAR(100)    NOT NULL COMMENT '课程名称',
    `cover_url`        VARCHAR(500)    NULL COMMENT '封面 URL（外链）',
    `duration_minutes` INT             NOT NULL DEFAULT 0 COMMENT '时长（分钟）',
    `source`           TINYINT         NOT NULL DEFAULT 1 COMMENT '1 B站 / 2 其他',
    `link`             VARCHAR(500)    NULL COMMENT '课程链接',
    `bvid`             VARCHAR(20)     NULL COMMENT 'BV 号（唯一；非 B 站来源为空）',
    `subject_id`       BIGINT UNSIGNED NULL COMMENT '主学科 → subject.id；NULL=其他学科',
    `sort_order`       INT             NULL COMMENT '展示排序号（导入批次按 Excel 行序；NULL=非导入批次）',
    `created_at`       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
    `updated_at`       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
    `delete_flag`      TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 否 / 1 是',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_course_bvid` (`bvid`),
    KEY `idx_course_subject` (`subject_id`),
    KEY `idx_course_source` (`source`),
    KEY `idx_course_sort` (`sort_order`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = 'B 站课程库';

-- 课程-学科多学科关联表（本表存额外学科，主学科在 course.subject_id）
CREATE TABLE IF NOT EXISTS `course_subject` (
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `course_id`   BIGINT UNSIGNED NOT NULL COMMENT '课程 → course.id',
    `subject_id`  BIGINT UNSIGNED NOT NULL COMMENT '学科 → subject.id',
    `created_at`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
    `updated_at`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
    `delete_flag` TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 否 / 1 是',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_course_subject` (`course_id`, `subject_id`),
    KEY `idx_course_subject_subject` (`subject_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '课程-学科关联（额外学科）';

-- 题库题目表
CREATE TABLE IF NOT EXISTS `question` (
    `id`            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `stage_id`      BIGINT UNSIGNED NOT NULL COMMENT '阶段 → stage.id',
    `type`          TINYINT         NOT NULL COMMENT '1 单选 / 2 多选 / 3 判断 / 4 简答',
    `difficulty`    TINYINT         NOT NULL DEFAULT 2 COMMENT '1 简单 / 2 中等 / 3 困难',
    `content`       TEXT            NOT NULL COMMENT '题干',
    `answer`        TEXT            NULL COMMENT '判断题正确/错误文本、简答参考答案（保留换行，可空）；单选/多选为 NULL',
    `analysis`      TEXT            NULL COMMENT '解析',
    `tags`          VARCHAR(255)    NULL COMMENT '逗号分隔多标签',
    `status`        TINYINT         NOT NULL DEFAULT 3 COMMENT '1 已上架 / 2 已下架 / 3 待审核 / 4 草稿（预留不启用） / 5 已驳回',
    `reject_reason` VARCHAR(255)    NULL COMMENT '驳回原因（审核不通过写入，通过或重新提交时清空）',
    `created_at`    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
    `updated_at`    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
    `delete_flag`   TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 否 / 1 是',
    PRIMARY KEY (`id`),
    KEY `idx_question_stage` (`stage_id`),
    KEY `idx_question_status` (`status`),
    KEY `idx_question_type_difficulty` (`type`, `difficulty`),
    KEY `idx_question_created` (`created_at`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '题库题目';

-- 题目选项表
CREATE TABLE IF NOT EXISTS `question_option` (
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `question_id` BIGINT UNSIGNED NOT NULL COMMENT '题目 → question.id',
    `option_key`  VARCHAR(4)      NOT NULL COMMENT '选项键 A/B/C/D/E/F（最多 6 项，从 A 起连续）',
    `option_text` VARCHAR(500)    NOT NULL COMMENT '选项内容',
    `is_correct`  TINYINT         NOT NULL DEFAULT 0 COMMENT '1 正确 / 0 否',
    `sort_order`  INT             NOT NULL DEFAULT 0 COMMENT '选项排序',
    `created_at`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
    `updated_at`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
    `delete_flag` TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 否 / 1 是',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_question_option` (`question_id`, `option_key`),
    KEY `idx_question_option_qid` (`question_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '题目选项';

-- 面试题库表
CREATE TABLE IF NOT EXISTS `interview_question` (
    `id`                BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `subject_id`        BIGINT UNSIGNED NOT NULL COMMENT '学科 → subject.id',
    `content`           TEXT            NOT NULL COMMENT '题干',
    `reference_answer`  TEXT            NULL COMMENT '参考答案（可留空）',
    `topic`             VARCHAR(50)     NULL COMMENT '主题（自由文本，不比对词表；NULL=未分类）',
    `difficulty`        TINYINT         NOT NULL DEFAULT 2 COMMENT '1 简单 / 2 中等 / 3 困难',
    `tags`              VARCHAR(255)    NULL COMMENT '逗号分隔',
    `source_type`       TINYINT         NOT NULL DEFAULT 2 COMMENT '1 知识库文档解析（历史值，不再产生） / 2 手工录入 / 3 手动导入（Excel）',
    `source_doc_name`   VARCHAR(255)    NULL COMMENT '来源文档名（Excel 为上传文件名；文件不入库）',
    `source_seq`        INT             NULL COMMENT '文档内第 N 题（Excel 数据行序号，从 1 开始）',
    `status`            TINYINT         NOT NULL DEFAULT 1 COMMENT '1 已上架 / 2 已下架',
    `created_at`        DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
    `updated_at`        DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
    `delete_flag`       TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 否 / 1 是',
    PRIMARY KEY (`id`),
    KEY `idx_interview_question_subject_status` (`subject_id`, `status`),
    KEY `idx_interview_question_topic` (`topic`),
    KEY `idx_interview_question_difficulty` (`difficulty`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '面试题库';

-- 面试题主题词表（本轮主题维护暂缓，表结构保留不动）
CREATE TABLE IF NOT EXISTS `interview_topic` (
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `subject_id`  BIGINT UNSIGNED NULL COMMENT '学科 → subject.id；NULL=全局主题',
    `name`        VARCHAR(50)     NOT NULL COMMENT '主题名称（同学科内唯一；全局主题名由应用层校验）',
    `sort_order`  INT             NOT NULL DEFAULT 0 COMMENT '排序',
    `created_at`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
    `updated_at`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
    `delete_flag` TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 否 / 1 是',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_interview_topic_subject_name` (`subject_id`, `name`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '面试题主题词表';

-- 学习路线表
CREATE TABLE IF NOT EXISTS `learning_route` (
    `id`               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `name`             VARCHAR(100)    NOT NULL COMMENT '路线名称',
    `subject_id`       BIGINT UNSIGNED NOT NULL COMMENT '关联学科 → subject.id（单学科）',
    `status`           TINYINT         NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 禁用',
    `icon`             VARCHAR(50)     NULL COMMENT '路线图标',
    `target_education` VARCHAR(100)    NULL COMMENT '适合学历',
    `description`      TEXT            NULL COMMENT '路线描述',
    `created_at`       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
    `updated_at`       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
    `delete_flag`      TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 否 / 1 是',
    PRIMARY KEY (`id`),
    KEY `idx_learning_route_subject` (`subject_id`),
    KEY `idx_learning_route_status` (`status`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '学习路线';

-- 路线-课程关联表
CREATE TABLE IF NOT EXISTS `route_course` (
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `route_id`    BIGINT UNSIGNED NOT NULL COMMENT '路线 → learning_route.id',
    `course_id`   BIGINT UNSIGNED NOT NULL COMMENT '课程 → course.id（含跨学科补充课程）',
    `sort_order`  INT             NOT NULL DEFAULT 0 COMMENT '课程顺序（即学习顺序）',
    `created_at`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
    `updated_at`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
    `delete_flag` TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 否 / 1 是',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_route_course` (`route_id`, `course_id`),
    KEY `idx_route_course_course` (`course_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '路线-课程关联';

-- 学员课程完成表
CREATE TABLE IF NOT EXISTS `route_course_completion` (
    `id`              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `student_id`      BIGINT UNSIGNED NOT NULL COMMENT '学员 → student.id',
    `route_course_id` BIGINT UNSIGNED NOT NULL COMMENT '路线课程 → route_course.id',
    `completed_at`    DATETIME        NOT NULL COMMENT '完成时间（UTC）',
    `created_at`      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
    `updated_at`      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
    `delete_flag`     TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 否 / 1 是',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_route_course_completion` (`student_id`, `route_course_id`),
    KEY `idx_route_course_completion_student` (`student_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '学员课程完成';

-- =============================================================================
-- 3. 学习训练（study）
-- =============================================================================

-- 刷题作答明细表（学习统计/错题/题目统计的事实来源）
CREATE TABLE IF NOT EXISTS `practice_record` (
    `id`               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `student_id`       BIGINT UNSIGNED NOT NULL COMMENT '学员 → student.id',
    `question_id`      BIGINT UNSIGNED NOT NULL COMMENT '题目 → question.id',
    `mode`             TINYINT         NOT NULL DEFAULT 1 COMMENT '1 顺序 / 2 随机',
    `is_correct`       TINYINT         NOT NULL DEFAULT 0 COMMENT '1 对 / 0 错',
    `duration_seconds` INT             NULL COMMENT '该题已用时长（秒）',
    `practiced_at`     DATETIME        NOT NULL COMMENT '作答时间（UTC）',
    `created_at`       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
    `updated_at`       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
    `delete_flag`      TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 否 / 1 是',
    PRIMARY KEY (`id`),
    KEY `idx_practice_record_student_time` (`student_id`, `practiced_at`),
    KEY `idx_practice_record_student_question` (`student_id`, `question_id`),
    KEY `idx_practice_record_question` (`question_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '刷题作答明细';

-- 错题本表（每人每题一行）
CREATE TABLE IF NOT EXISTS `wrong_question` (
    `id`              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `student_id`      BIGINT UNSIGNED NOT NULL COMMENT '学员 → student.id',
    `question_id`     BIGINT UNSIGNED NOT NULL COMMENT '题目 → question.id',
    `error_count`     INT             NOT NULL DEFAULT 1 COMMENT '错误次数（≥3 高频 / =2 多次 / <2 偶尔，查询推导）',
    `corrected_count` INT             NOT NULL DEFAULT 0 COMMENT '连续答对次数（达 3 自动已掌握）',
    `status`          TINYINT         NOT NULL DEFAULT 1 COMMENT '1 待复习 / 2 已掌握',
    `last_wrong_at`   DATETIME        NULL COMMENT '最近答错时间（UTC，列表倒序）',
    `last_answer`     TEXT            NULL COMMENT '最近一次错误作答快照',
    `created_at`      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
    `updated_at`      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
    `delete_flag`     TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 否 / 1 是',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_wrong_question` (`student_id`, `question_id`),
    KEY `idx_wrong_question_student_status` (`student_id`, `status`),
    KEY `idx_wrong_question_last_wrong` (`last_wrong_at`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '错题本';

-- =============================================================================
-- 4. AI 面试（interview）
-- =============================================================================

-- 面试记录表（仅已完成会话落库）
CREATE TABLE IF NOT EXISTS `interview_record` (
    `id`             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `student_id`     BIGINT UNSIGNED NOT NULL COMMENT '学员 → student.id',
    `subject_id`     BIGINT UNSIGNED NOT NULL COMMENT '学科 → subject.id',
    `difficulty`     TINYINT         NOT NULL COMMENT '1 简单 / 2 中等 / 3 困难',
    `question_count` INT             NOT NULL COMMENT '题数（3/5/8/10/15）',
    `overall_score`  DECIMAL(3,1)   NULL COMMENT '综合评分（0.0-10.0）',
    `total_duration` INT             NULL COMMENT '累计时长（秒）',
    `started_at`     DATETIME        NOT NULL COMMENT '开始时间（UTC）',
    `completed_at`   DATETIME        NOT NULL COMMENT '结束时间（UTC）',
    `created_at`     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
    `updated_at`     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
    `delete_flag`    TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 否 / 1 是',
    PRIMARY KEY (`id`),
    KEY `idx_interview_record_student_time` (`student_id`, `created_at`),
    KEY `idx_interview_record_subject` (`subject_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '面试记录';

-- 面试逐题评分表（含题干快照，支撑回放）
CREATE TABLE IF NOT EXISTS `interview_question_score` (
    `id`                 BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `interview_record_id` BIGINT UNSIGNED NOT NULL COMMENT '面试记录 → interview_record.id',
    `question_order`     INT             NOT NULL COMMENT '第 N 题（从 1 起）',
    `question_id`        BIGINT UNSIGNED NULL COMMENT '面试题 → interview_question.id（NULL=快照题）',
    `question_text`      TEXT            NOT NULL COMMENT '题干快照',
    `student_answer`     TEXT            NULL COMMENT '学员作答',
    `score`              DECIMAL(3,1)   NOT NULL COMMENT '本题得分（0.0-10.0）',
    `ai_feedback`        TEXT            NULL COMMENT 'AI 评分理由/反馈',
    `created_at`         DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
    `updated_at`         DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
    `delete_flag`        TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 否 / 1 是',
    PRIMARY KEY (`id`),
    KEY `idx_interview_score_record` (`interview_record_id`, `question_order`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '面试逐题评分';

-- 面试报告表（与面试记录 1:1）
CREATE TABLE IF NOT EXISTS `interview_report` (
    `id`                    BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `interview_record_id`   BIGINT UNSIGNED NOT NULL COMMENT '面试记录 → interview_record.id',
    `radar_json`            TEXT            NULL COMMENT '6 维能力分析（JSON）',
    `strengths`             TEXT            NULL COMMENT '优点',
    `weaknesses`            TEXT            NULL COMMENT '待提升',
    `suggestions`           TEXT            NULL COMMENT '改进建议',
    `improvement_cards_json` TEXT           NULL COMMENT '3 张能力提升卡（JSON）',
    `created_at`            DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
    `updated_at`            DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
    `delete_flag`           TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 否 / 1 是',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_interview_report_record` (`interview_record_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '面试报告';

-- =============================================================================
-- 5. 系统管理（system）
-- =============================================================================

-- 后台用户表
CREATE TABLE IF NOT EXISTS `admin_user` (
    `id`            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `username`      VARCHAR(50)     NOT NULL COMMENT '用户名（登录账号）',
    `password_hash` VARCHAR(100)    NOT NULL COMMENT 'BCrypt 哈希',
    `mobile`        VARCHAR(11)     NULL COMMENT '手机号（常规用户必填，应用层校验）',
    `email`         VARCHAR(100)    NULL COMMENT '邮箱（选填）',
    `role_id`       BIGINT UNSIGNED NOT NULL COMMENT '角色 → role.id（单角色）',
    `status`        TINYINT         NOT NULL DEFAULT 1 COMMENT '1 已启用 / 0 已禁用',
    `is_builtin`    TINYINT         NOT NULL DEFAULT 0 COMMENT '1 内置（超级管理员，不可删除/改角色） / 0 否',
    `last_login_at` DATETIME        NULL COMMENT '最后登录时间（UTC）',
    `created_at`    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
    `updated_at`    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
    `delete_flag`   TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 否 / 1 是',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_admin_user_username` (`username`),
    UNIQUE KEY `uk_admin_user_mobile` (`mobile`),
    KEY `idx_admin_user_role` (`role_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '后台用户';

-- 角色表
CREATE TABLE IF NOT EXISTS `role` (
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `name`        VARCHAR(50)     NOT NULL COMMENT '角色名称',
    `code`        VARCHAR(50)     NOT NULL COMMENT '角色编码',
    `description` VARCHAR(255)    NULL COMMENT '描述',
    `created_at`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
    `updated_at`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
    `delete_flag` TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 否 / 1 是',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_role_code` (`code`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '角色';

-- 权限表（权限树：9 组 + 33 项操作点，两层级）
CREATE TABLE IF NOT EXISTS `permission` (
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `parent_id`   BIGINT UNSIGNED NULL COMMENT '父节点（NULL=组节点）',
    `name`        VARCHAR(50)     NOT NULL COMMENT '组名/权限点名',
    `code`        VARCHAR(100)    NOT NULL COMMENT '权限编码（如 question:view）',
    `type`        TINYINT         NOT NULL COMMENT '1 组（菜单级） / 2 操作点',
    `sort_order`  INT             NOT NULL DEFAULT 0 COMMENT '排序',
    `created_at`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
    `updated_at`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
    `delete_flag` TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 否 / 1 是',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_permission_code` (`code`),
    KEY `idx_permission_parent` (`parent_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '权限';

-- 角色-权限关联表（无 delete_flag：编辑权限为物理覆盖）
CREATE TABLE IF NOT EXISTS `role_permission` (
    `id`            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `role_id`       BIGINT UNSIGNED NOT NULL COMMENT '角色 → role.id',
    `permission_id` BIGINT UNSIGNED NOT NULL COMMENT '权限 → permission.id',
    `created_at`    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_role_permission` (`role_id`, `permission_id`),
    KEY `idx_role_permission_permission` (`permission_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '角色-权限关联';

-- 操作日志表（无 delete_flag：清空日志为物理删除）
CREATE TABLE IF NOT EXISTS `operation_log` (
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`     BIGINT UNSIGNED NOT NULL COMMENT '操作人 → admin_user.id',
    `username`    VARCHAR(50)     NOT NULL COMMENT '用户名快照',
    `action`      VARCHAR(50)     NOT NULL COMMENT '登录/登出/新增/修改/删除/禁用启用/导出/其他',
    `target_type` VARCHAR(50)     NOT NULL COMMENT '操作对象类型（中文枚举，直传前端展示）',
    `target_name` VARCHAR(255)    NOT NULL COMMENT '操作对象描述',
    `ip`          VARCHAR(64)     NOT NULL COMMENT 'IP 地址',
    `created_at`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间（UTC）',
    PRIMARY KEY (`id`),
    KEY `idx_operation_log_user` (`user_id`),
    KEY `idx_operation_log_time` (`created_at`),
    KEY `idx_operation_log_action` (`action`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '操作日志';

-- 系统设置表（key-value，无 delete_flag）
CREATE TABLE IF NOT EXISTS `system_setting` (
    `id`           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `config_key`   VARCHAR(50)     NOT NULL COMMENT '配置键',
    `config_value` TEXT            NULL COMMENT '配置值（文本/JSON）',
    `remark`       VARCHAR(255)    NULL COMMENT '说明',
    `created_at`   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
    `updated_at`   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_system_setting_key` (`config_key`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '系统设置';

-- =============================================================================
-- 6. 种子数据
-- =============================================================================

-- 6.1 学科（8 个 AI 学科；AI应用与智能体开发默认第一；图标/主题色取自原型，可运营调整）
INSERT INTO `subject` (`id`, `name`, `icon`, `description`, `theme_color`, `sort_order`)
VALUES (1, 'AI应用与智能体开发', '🤖', 'AI应用开发、RAG检索增强、Agent智能体、MCP协议、后端工程', '#667eea', 1),
       (2, 'AI大模型开发', '🧠', '大模型微调与部署、机器学习、深度学习、NLP/CV', '#ff758c', 2),
       (3, 'AI具身智能机器人开发', '🦾', '具身智能、机器人控制、传感器融合、仿真环境', '#fa709a', 3),
       (4, 'AI嵌入式_机器人开发', '🔩', '嵌入式Linux、ROS机器人、边缘AI部署、ARM架构', '#43e97b', 4),
       (5, 'AI测试', '🧪', 'AI驱动测试、自动化测试、性能与安全测试、智能断言', '#20c997', 5),
       (6, 'AI运维', '🔧', '云原生、容器化、CI/CD、AIops智能运维、监控告警', '#4facfe', 6),
       (7, 'AI视觉设计', '🎨', 'AI辅助UI设计、AIGC视觉创作、前端工程化', '#a18cd1', 7),
       (8, 'AI视频与短剧创作', '🎬', 'AI视频生成、短剧制作、AIGC内容创作、数字人', '#f093fb', 8);

-- 6.2 角色（3 个预置角色；超级管理员为内置唯一）
INSERT INTO `role` (`id`, `name`, `code`, `description`)
VALUES (1, '超级管理员', 'super_admin', '拥有全部权限，含系统管理'),
       (2, '内容审核', 'content_reviewer', '只把关不生产：可查看全部内容并审核题目，无增删改权限'),
       (3, '运营人员', 'operator', '除系统管理、用户管理外的全部操作，含内容维护与学员管理，不具备审核权限');

-- 6.3 权限（9 组 33 项；id 22 为已删除的 interviewbank:upload，不复用、不重排）
INSERT INTO `permission` (`id`, `parent_id`, `name`, `code`, `type`, `sort_order`)
VALUES
    -- 组节点（9 组）
    (1, NULL, '学科管理', 'subject', 1, 1),
    (2, NULL, '课程库', 'course', 1, 2),
    (3, NULL, '题库管理', 'question', 1, 3),
    (4, NULL, '面试题库', 'interviewbank', 1, 4),
    (5, NULL, '学习路线', 'route', 1, 5),
    (6, NULL, '学员管理', 'student', 1, 6),
    (7, NULL, '用户管理', 'user', 1, 7),
    (8, NULL, '系统管理', 'system', 1, 8),
    (9, NULL, '数据看板', 'dashboard', 1, 9),
    -- 学科管理（4）
    (71, 1, '查看', 'subject:view', 2, 1),
    (72, 1, '新增（含阶段）', 'subject:add', 2, 2),
    (73, 1, '编辑/排序/阶段启停', 'subject:edit', 2, 3),
    (74, 1, '删除', 'subject:delete', 2, 4),
    -- 课程库（4）
    (75, 2, '查看', 'course:view', 2, 1),
    (76, 2, '新增/导入', 'course:add', 2, 2),
    (77, 2, '编辑', 'course:edit', 2, 3),
    (78, 2, '删除', 'course:delete', 2, 4),
    -- 题库管理（7）
    (11, 3, '查看', 'question:view', 2, 1),
    (12, 3, '新增', 'question:add', 2, 2),
    (13, 3, '编辑/上下架/重新提交', 'question:edit', 2, 3),
    (14, 3, '删除', 'question:delete', 2, 4),
    (15, 3, '导入', 'question:import', 2, 5),
    (16, 3, '导出', 'question:export', 2, 6),
    (17, 3, '审核', 'question:audit', 2, 7),
    -- 面试题库（4）
    (21, 4, '查看', 'interviewbank:view', 2, 1),
    (23, 4, '编辑/导入', 'interviewbank:edit', 2, 2),
    (24, 4, '删除', 'interviewbank:delete', 2, 3),
    (25, 4, '检索测试（本轮无对应功能，保留）', 'interviewbank:search_test', 2, 4),
    -- 学习路线（4）
    (41, 5, '查看', 'route:view', 2, 1),
    (42, 5, '新增', 'route:add', 2, 2),
    (43, 5, '编辑/发布', 'route:edit', 2, 3),
    (44, 5, '删除', 'route:delete', 2, 4),
    -- 学员管理（3）
    (51, 6, '查看/导出', 'student:view', 2, 1),
    (52, 6, '编辑/禁用', 'student:edit', 2, 2),
    (53, 6, '删除', 'student:delete', 2, 3),
    -- 用户管理（4）
    (31, 7, '查看', 'user:view', 2, 1),
    (32, 7, '新增', 'user:add', 2, 2),
    (33, 7, '编辑/重置密码', 'user:edit', 2, 3),
    (34, 7, '启用/禁用，及删除用户', 'user:disable', 2, 4),
    -- 系统管理（2）
    (61, 8, '操作日志查看/导出/清空', 'system:log_view', 2, 1),
    (62, 8, '系统设置', 'system:setting', 2, 2),
    -- 数据看板（1）
    (79, 9, '查看', 'dashboard:view', 2, 1);

-- 6.4 角色-权限（组节点行表示「该组可见」，随叶子授权派生；保存时全量覆盖）
-- 超级管理员：全部 9 组 + 33 项
INSERT INTO `role_permission` (`role_id`, `permission_id`)
SELECT 1, `id`
FROM `permission`;

-- 内容审核：9 个叶子 + 8 个组节点（仅 question:view 一个题库叶子）
INSERT INTO `role_permission` (`role_id`, `permission_id`)
VALUES (2, 1), (2, 2), (2, 3), (2, 4), (2, 5), (2, 6), (2, 8), (2, 9), -- 组节点：学科/课程库/题库/面试题库/学习路线/学员/系统/看板
       (2, 71), (2, 75), (2, 11), (2, 17), (2, 21), (2, 41), (2, 51), (2, 61), (2, 79);

-- 运营人员：26 个叶子 + 7 个组节点（排除用户管理、系统管理与题目审核）
INSERT INTO `role_permission` (`role_id`, `permission_id`)
VALUES (3, 1), (3, 2), (3, 3), (3, 4), (3, 5), (3, 6), (3, 9), -- 组节点：排除 user(7)、system(8)
       (3, 71), (3, 72), (3, 73), (3, 74),                         -- 学科管理
       (3, 75), (3, 76), (3, 77), (3, 78),                         -- 课程库
       (3, 11), (3, 12), (3, 13), (3, 14), (3, 15), (3, 16),        -- 题库管理（不含 audit 17）
       (3, 21), (3, 23), (3, 24), (3, 25),                         -- 面试题库
       (3, 41), (3, 42), (3, 43), (3, 44),                         -- 学习路线
       (3, 51), (3, 52), (3, 53),                                  -- 学员管理
       (3, 79);                                                    -- 数据看板

-- 6.5 系统设置（4 项；后 3 项初始为空，待运营填写）
INSERT INTO `system_setting` (`id`, `config_key`, `config_value`, `remark`)
VALUES (1, 'site_name', '云枢智学', '平台名称（浏览器标题与 Logo 旁）'),
       (2, 'site_description', NULL, '平台描述'),
       (3, 'logo_url', NULL, '平台 Logo URL'),
       (4, 'default_avatar', NULL, '默认头像 URL');

-- 6.6 内置管理员（占位哈希非法 BCrypt；启动时由 BuiltinAdminInitializer 按
--     APP_DEFAULT_PASSWORD 生成有效哈希，明文不入库；占位值不可用于登录）
INSERT INTO `admin_user` (`id`, `username`, `password_hash`, `mobile`, `email`, `role_id`, `status`, `is_builtin`)
VALUES (1, 'admin', 'PLACEHOLDER_NOT_A_VALID_BCRYPT_HASH', NULL, NULL, 1, 1, 1);
