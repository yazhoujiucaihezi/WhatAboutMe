package com.box.vo;

import com.box.dto.FinalCardDTO;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 任务列表 / 任务概要视图。
 *
 * <p>刻意<b>不包含</b> {@code agentStep} 明细：列表页一次可能返回 40 条任务，
 * 每条后面挂 8 步轨迹会让响应体膨胀十倍。要看明细请用
 * {@link TaskDetailVO}（{@code GET /api/tasks/{id}}）。
 */
@Data
public class TaskVO {

    /** 任务 ID */
    private Long id;

    /** 通知 ID */
    private Long noticeId;

    /** 通知标题，列表页直接展示，避免前端再查一次 */
    private String noticeTitle;

    /**
     * 状态原始值：PENDING / RUNNING / WAITING_CONFIRM / DONE / FAILED。
     * <p>保留原始值是因为前端做样式和逻辑判断要用它，不要用它做展示。
     */
    private String status;

    /**
     * 状态中文文案，如"等待你确认"。
     * <p>由后端统一映射，避免前端和维护者各自硬编码一套中文，改文案要改两个仓库。
     */
    private String statusText;

    /** 已执行步数，可用于展示"推理中 3/8" */
    private Integer stepCnt;

    /** 挂起时展示给用户的追问；非 WAITING_CONFIRM 状态为 null */
    private String confirmQuestion;

    /** 结论卡片；只有 DONE 状态才有值 */
    private FinalCardDTO card;

    /** 失败原因：step_limit / quote_invalid / ambiguous / timeout / llm_error */
    private String errorMsg;

    /**
     * 端到端耗时（毫秒）= finishedAt - startedAt。
     * <p>失败或未结束的任务为 null，统计平均耗时时要跳过 null，别当 0 算。
     */
    private Long costMs;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 进入终态时间 */
    private LocalDateTime finishedAt;
}
