-- =============================================================================
-- WhatAboutMe · 校园定向通知筛选 Agent
-- 环境：MySQL 8.0+ / InnoDB / utf8mb4
-- 原则：全部单表操作，不需要任何 JOIN，所有查询用 MyBatis-Plus 条件构造器即可
-- 约定：
--   1. 枚举值一律用 VARCHAR 存，不用 ENUM（改枚举时要 ALTER TABLE，成本太高）
--   2. 布尔语义用 TINYINT(1)，Java 侧映射为 Boolean
--   3. 时间字段：created_at / updated_at 交给数据库默认值，插入时留 NULL 即可
--      （MyBatis-Plus 默认 NOT_NULL 策略会跳过 null 字段，不会覆盖默认值）
-- =============================================================================

CREATE DATABASE IF NOT EXISTS `whataboutme`
    DEFAULT CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

USE `whataboutme`;


-- -----------------------------------------------------------------------------
-- 1. 学生基础档案
-- -----------------------------------------------------------------------------
-- 设计说明：
--   * 年级（大一/大二…）不落库，由 enroll_year + 当前学年在代码里换算。
--     原因：学年一换，库里的"年级"就是脏数据，且无法回放历史任务。
--   * 是否有挂科不落库，由 completed_course 中 is_pass = 0 的记录计算，
--     保证"单一事实来源"，避免两处数据打架。
-- -----------------------------------------------------------------------------
DROP TABLE IF EXISTS `user_profile`;
CREATE TABLE `user_profile`
(
    `id`           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_code`    VARCHAR(32)  NOT NULL COMMENT '学号，业务唯一标识',
    `name`         VARCHAR(32)  NOT NULL COMMENT '姓名，仅展示用，不参与任何资格判定',
    `enroll_year`  INT          NOT NULL COMMENT '入学年份，如 2024 表示 2024 级',
    `college`      VARCHAR(64)           DEFAULT NULL COMMENT '学院',
    `major`        VARCHAR(64)  NOT NULL COMMENT '专业名称',
    `gpa`          DECIMAL(3, 2)         DEFAULT NULL COMMENT '平均绩点，满分 5.00',
    `gpa_rank_pct` INT                   DEFAULT NULL COMMENT '专业排名百分比：前 10% 存 10，前 30% 存 30',
    `is_needy`     TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '是否已通过家庭经济困难认定：1 是 0 否',
    `cet4_score`   INT                   DEFAULT NULL COMMENT '四级成绩，未考为 NULL',
    `cet6_score`   INT                   DEFAULT NULL COMMENT '六级成绩，未考为 NULL',
    `created_at`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_code` (`user_code`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='学生基础档案';


-- -----------------------------------------------------------------------------
-- 2. 已修课程
-- -----------------------------------------------------------------------------
-- 用途：核验"已修过可免修""需先修某课""是否修过某门课"这类条件。
-- 由 Agent 通过 query_completed_courses 工具按需查询，不预先塞进 prompt。
-- -----------------------------------------------------------------------------
DROP TABLE IF EXISTS `completed_course`;
CREATE TABLE `completed_course`
(
    `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`     BIGINT       NOT NULL COMMENT '关联 user_profile.id',
    `course_name` VARCHAR(64)  NOT NULL COMMENT '课程名称',
    `course_type` VARCHAR(16)  NOT NULL DEFAULT 'REQUIRED' COMMENT '课程性质：REQUIRED 必修 / ELECTIVE 选修 / GENERAL 通识',
    `credits`     DECIMAL(3, 1)         DEFAULT NULL COMMENT '学分',
    `score`       DECIMAL(5, 1)         DEFAULT NULL COMMENT '百分制成绩；等级制课程（优秀/良好）为 NULL',
    `is_pass`     TINYINT(1)   NOT NULL DEFAULT 1 COMMENT '是否通过：1 通过 0 不及格。等级制课程以此字段为准',
    `term`        VARCHAR(32)  NOT NULL COMMENT '修读学期，如 2025-2026-1',
    `created_at`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_course_term` (`user_id`, `course_name`, `term`) COMMENT '防止同一学期重复导入',
    KEY `idx_user_course_name` (`user_id`, `course_name`) COMMENT '按课程名模糊查询走这条索引的前缀',
    KEY `idx_user_pass` (`user_id`, `is_pass`) COMMENT '统计是否挂科'
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='学生已修课程记录';


-- -----------------------------------------------------------------------------
-- 3. 个人日程（固定课表 + 一次性事件）
-- -----------------------------------------------------------------------------
-- 为什么需要 specific_date：
--   通知里写的是"11 月 20 日 14:00 在信工楼宣讲"，这是一次性事件；
--   而固定课表是"每周三 5-6 节"。两种语义混在一个字段里会直接判错冲突。
--
-- 冲突判定分两支（工具实现时按这个走）：
--   A. specific_date IS NOT NULL  → 按具体日期比，同时还要比该日期对应的星期几的固定课
--   B. specific_date IS NULL      → 按 weekday 比每周重复的事项
-- -----------------------------------------------------------------------------
DROP TABLE IF EXISTS `user_schedule`;
CREATE TABLE `user_schedule`
(
    `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`       BIGINT       NOT NULL COMMENT '关联 user_profile.id',
    `specific_date` DATE                  DEFAULT NULL COMMENT '一次性事件的具体日期；为 NULL 表示按 weekday 每周重复',
    `weekday`       TINYINT               DEFAULT NULL COMMENT '星期几 1-7；specific_date 非空时本字段可为 NULL',
    `start_time`    TIME         NOT NULL COMMENT '开始时间，如 14:00:00',
    `end_time`      TIME         NOT NULL COMMENT '结束时间，如 15:40:00，约定必须大于 start_time',
    `event_type`    VARCHAR(16)  NOT NULL DEFAULT 'COURSE' COMMENT '事件类型：COURSE 课程 / EXAM 考试 / ACTIVITY 活动 / OTHER 其他',
    `note`          VARCHAR(128) NOT NULL COMMENT '事项说明，如"操作系统实验课"',
    `created_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_user_date` (`user_id`, `specific_date`) COMMENT '一次性事件冲突检测',
    KEY `idx_user_weekday` (`user_id`, `weekday`) COMMENT '每周重复事件冲突检测'
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='学生个人日程（固定课表与一次性事件）';


-- -----------------------------------------------------------------------------
-- 4. 通知原文
-- -----------------------------------------------------------------------------
-- 注意：评测真值不放在这张表里！
--   "同一条通知对不同学生适用性不同"，真值必须带 user_id，见 eval_case 表。
--   业务表里躺测试数据，生产环境就是脏的。
-- -----------------------------------------------------------------------------
DROP TABLE IF EXISTS `notice`;
CREATE TABLE `notice`
(
    `id`           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `title`        VARCHAR(128) NOT NULL COMMENT '通知标题',
    `dept`         VARCHAR(64)           DEFAULT NULL COMMENT '发布部门，如 教务处 / 学生工作处',
    `raw_text`     MEDIUMTEXT   NOT NULL COMMENT '通知完整正文。引用校验的唯一比对源，必须原样存储，不要做任何清洗',
    `source_url`   VARCHAR(512)          DEFAULT NULL COMMENT '原文链接，用于结论回溯与展示',
    `published_at` DATETIME              DEFAULT NULL COMMENT '发布时间',
    `deadline`     DATE                  DEFAULT NULL COMMENT '运营维护的权威截止日，可为空；模型抽取结果以 agent_task.card_json 为准，两者不混用',
    `created_at`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_published_at` (`published_at`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='校园通知原文';


-- -----------------------------------------------------------------------------
-- 5. 筛选任务（状态机主表）
-- -----------------------------------------------------------------------------
-- 状态流转：
--   无记录 --提交--> PENDING --线程池抢占--> RUNNING
--   RUNNING --模型输出 ASK_USER--> WAITING_CONFIRM --用户补充--> RUNNING
--   RUNNING --模型输出 FINISH 且引用校验通过--> DONE
--   RUNNING --步数超限/连续报错/引用打回超限--> FAILED
--
-- 幂等约定：
--   uk_user_notice 保证同一用户同一通知只有一条任务。
--   "失败重跑"必须走 UPDATE 重置状态，而不是再 INSERT 一条（会撞唯一索引）。
-- -----------------------------------------------------------------------------
DROP TABLE IF EXISTS `agent_task`;
CREATE TABLE `agent_task`
(
    `id`                BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`           BIGINT       NOT NULL COMMENT '关联 user_profile.id',
    `notice_id`         BIGINT       NOT NULL COMMENT '关联 notice.id',
    `batch_no`          VARCHAR(32)           DEFAULT NULL COMMENT '批次号，一次批量投递共用；SSE / 轮询进度按它聚合',
    `status`            VARCHAR(20)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING 待执行 / RUNNING 执行中 / WAITING_CONFIRM 等待用户确认 / DONE 完成 / FAILED 失败',
    `confirm_question`  TEXT                  DEFAULT NULL COMMENT '挂起时发给用户的追问，用 TEXT 因为可能是多条条件并列',
    `user_answer`       TEXT                  DEFAULT NULL COMMENT '用户补充回答，唤醒后追加进对话历史',
    `ask_count`         INT          NOT NULL DEFAULT 0 COMMENT '已追问次数，超过上限直接 FAILED(ambiguous)，防止无限追问',
    `card_json`         TEXT                  DEFAULT NULL COMMENT '结论卡片 FinalCardDTO 的 JSON，含 evidenceQuotes 原文引用',
    `step_cnt`          INT          NOT NULL DEFAULT 0 COMMENT '已执行步数，与 agent_step 最大 seq 保持一致（列表页快照，避免每次 count）',
    `quote_reject_cnt`  INT          NOT NULL DEFAULT 0 COMMENT '引用校验被打回次数。独立于 step_cnt 计数，超过 2 次判 quote_invalid',
    `prompt_tokens`     INT          NOT NULL DEFAULT 0 COMMENT '累计输入 token',
    `completion_tokens` INT          NOT NULL DEFAULT 0 COMMENT '累计输出 token',
    `prompt_version`    VARCHAR(16)  NOT NULL DEFAULT 'v1' COMMENT '提示词版本。挂起唤醒必须复用同一版本，否则行为漂移、回放不可信',
    `model`             VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '实际调用的模型标识，如 glm-4-flash',
    `error_msg`         VARCHAR(512)          DEFAULT NULL COMMENT '失败原因，如 step_limit / quote_invalid / ambiguous / timeout / llm_error',
    `heartbeat_at`      DATETIME              DEFAULT NULL COMMENT '心跳时间，每步提交事务时一起更新',
    `expire_at`         DATETIME              DEFAULT NULL COMMENT 'WAITING_CONFIRM 超时时间，超时置 FAILED(timeout)，防止任务永久悬挂',
    `started_at`        DATETIME              DEFAULT NULL COMMENT '开始执行时间',
    `finished_at`       DATETIME              DEFAULT NULL COMMENT '进入终态时间，用于统计平均耗时',
    `created_at`        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_notice` (`user_id`, `notice_id`) COMMENT '幂等：重复投递不会产生第二条任务',
    KEY `idx_status_heartbeat` (`status`, `heartbeat_at`) COMMENT '僵尸任务扫描：RUNNING 且心跳过期则重置为 PENDING',
    KEY `idx_batch_no` (`batch_no`) COMMENT '批次进度统计',
    KEY `idx_user_created` (`user_id`, `created_at`) COMMENT '用户任务列表分页'
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='通知筛选任务（状态机主表）';


-- -----------------------------------------------------------------------------
-- 6. Agent 单步轨迹（可回放）
-- -----------------------------------------------------------------------------
-- 这张表是"可恢复执行"的地基：
--   * 挂起唤醒时，靠它重建完整的对话历史；
--   * 线上出问题时，靠它定位到具体哪一步、哪次工具调用的返回值导致了错误结论。
-- 因此 tool_observation 必须存工具返回的原文（截断可以，但不要改写）。
-- -----------------------------------------------------------------------------
DROP TABLE IF EXISTS `agent_step`;
CREATE TABLE `agent_step`
(
    `id`               BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    `task_id`          BIGINT      NOT NULL COMMENT '关联 agent_task.id',
    `seq`              INT         NOT NULL COMMENT '步号，从 1 递增，与 agent_task.step_cnt 对应',
    `phase`            VARCHAR(16) NOT NULL COMMENT 'PLAN 首轮条件拆解 / TOOL_CALL 工具调用 / ASK_USER 追问用户 / FINISH 结案 / REJECT 被校验打回',
    `thought`          TEXT        NOT NULL COMMENT '本轮模型推理。首轮必须是条件清单（硬条件/软条件/缺失信息）',
    `tool_name`        VARCHAR(64)          DEFAULT NULL COMMENT '调用的工具名；phase 非 TOOL_CALL 时为 NULL',
    `args_json`        TEXT                 DEFAULT NULL COMMENT '工具入参 JSON 原文，便于复现',
    `tool_observation` TEXT                 DEFAULT NULL COMMENT '工具返回内容原文（可截断）',
    `reject_reason`    TEXT                 DEFAULT NULL COMMENT '引用校验驳回原因（phase=REJECT 时写入）',
    `latency_ms`  INT                  DEFAULT NULL COMMENT '本步耗时（毫秒）',
    `created_at`  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_task_seq` (`task_id`, `seq`) COMMENT '同一步不允许重复写入，天然防止重试时插两条'
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='Agent 单步执行轨迹';


-- -----------------------------------------------------------------------------
-- 7. 离线评测样本
-- -----------------------------------------------------------------------------
-- 与业务表解耦的三个理由：
--   1. 适用性真值必须带 user_id（同一条通知对不同人结论不同）；
--   2. 业务表不该出现测试字段，否则上线前要 ALTER 掉；
--   3. 规范：80 个样本 = 40 条通知 × 2 份档案，靠这张表的唯一键约束保证不漏不重。
-- -----------------------------------------------------------------------------
DROP TABLE IF EXISTS `eval_case`;
CREATE TABLE `eval_case`
(
    `id`                  BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `notice_id`           BIGINT       NOT NULL COMMENT '关联 notice.id',
    `user_id`             BIGINT       NOT NULL COMMENT '关联 user_profile.id',
    `expected_applicable` TINYINT(1)   NOT NULL COMMENT '【人工标注】是否适用：1 适用 0 不适用',
    `expected_deadline`   DATE                  DEFAULT NULL COMMENT '【人工标注】标准截止日期。与适用性解耦：即使不适用也要标，否则日期指标会被适用性错误污染',
    `label_note`          VARCHAR(255)          DEFAULT NULL COMMENT '标注理由，如「命中软条件优先，不构成不适用」。错误分析时必看',
    `created_at`          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_case` (`notice_id`, `user_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='离线评测样本（人工标注真值）';
