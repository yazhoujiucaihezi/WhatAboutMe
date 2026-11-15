package com.box.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 通知筛选任务（状态机主表），对应表 {@code screen_task}。
 *
 * <pre>
 * 无记录 --提交--> PENDING --线程池抢占--> RUNNING
 * RUNNING --ASK_USER--> WAITING_CONFIRM --用户补充--> RUNNING
 * RUNNING --FINISH 且引用校验通过--> DONE
 * RUNNING --步数超限 / 连续报错 / 引用打回超限--> FAILED
 * </pre>
 *
 * <p><b>三条铁律：</b>
 * <ol>
 *   <li>状态迁移一律用条件更新（{@code WHERE id = ? AND status = '旧状态'}），
 *       影响行数为 0 就表示被别人抢先了，直接放弃，不要重试。</li>
 *   <li>幂等靠 {@code uk_user_notice} 唯一索引，失败重跑走 UPDATE 重置，不要 INSERT。</li>
 *   <li>LLM 调用是网络 I/O，绝对不能包在事务里；每步只用一个毫秒级短事务写 step + 更新主表。</li>
 * </ol>
 */
@Data
@TableName("screen_task")
public class ScreenTask {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 关联 user_profile.id */
    private Long userId;

    /** 关联 notice.id */
    private Long noticeId;

    /** 批次号，一次批量投递共用；进度按它聚合 */
    private String batchNo;

    /** 状态：PENDING / RUNNING / WAITING_CONFIRM / DONE / FAILED */
    private String status;

    /** 挂起时发给用户的追问，可能是多条条件并列，故用 TEXT */
    private String confirmQuestion;

    /** 用户补充回答，唤醒后追加进对话历史 */
    private String userAnswer;

    /** 已追问次数，超过 max-ask-user 直接 FAILED(ambiguous) */
    private Integer askCount;

    /** 结论卡片 FinalCardDTO 的 JSON 字符串 */
    private String cardJson;

    /** 已执行步数，与 agent_step 最大 seq 对齐（列表页快照，避免每次 count） */
    private Integer stepCnt;

    /** 引用校验被打回次数，独立于 stepCnt 计数 */
    private Integer quoteRejectCnt;

    /** 累计输入 token */
    private Integer promptTokens;

    /** 累计输出 token */
    private Integer completionTokens;

    /**
     * 提示词版本。
     * <p>挂起几天后唤醒时必须复用同一版本，否则 prompt 一改，行为漂移，回放不可信。
     */
    private String promptVersion;

    /** 实际调用的模型标识，如 glm-4-flash */
    private String model;

    /** 失败原因：step_limit / quote_invalid / ambiguous / timeout / llm_error */
    private String errorMsg;

    /**
     * 心跳时间，每步提交事务时一并更新。
     * <p>僵尸任务扫描依据：{@code status = 'RUNNING' AND heartbeat_at < NOW() - 2min}
     * 说明执行线程已经没了，应重置为 PENDING 重新投递。
     */
    private LocalDateTime heartbeatAt;

    /** WAITING_CONFIRM 超时时间，超时置 FAILED(timeout)，防止永久悬挂 */
    private LocalDateTime expireAt;

    /** 开始执行时间 */
    private LocalDateTime startedAt;

    /** 进入终态时间，用于统计平均耗时 */
    private LocalDateTime finishedAt;

    /** 创建时间，由数据库默认值填充 */
    private LocalDateTime createdAt;

    /** 更新时间，由数据库 ON UPDATE 维护 */
    private LocalDateTime updatedAt;
}
