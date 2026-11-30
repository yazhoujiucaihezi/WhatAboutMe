package com.box.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Agent 单步轨迹，对应表 {@code agent_step}。
 *
 * <p><b>为什么必须记全：</b>
 * <ul>
 *   <li>挂起唤醒时，靠这张表把历史重建回 messages（含每步 thought / tool / args / toolObservation）；</li>
 *   <li>线上结论错了，靠它定位到"哪一步、哪次工具返回"导致的，而不是重跑一遍碰运气。</li>
 * </ul>
 *
 * <p>{@code toolObservation} 存工具返回的<b>原文</b>（可截断，但不要改写），
 * 否则回放时模型看到的世界和当时不一样，排查就失去意义。
 */
@Data
@TableName("agent_step")
public class AgentStep {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 关联 agent_task.id */
    private Long taskId;

    /** 步号，从 1 递增，(taskId, seq) 唯一 */
    private Integer seq;

    /** 阶段：PLAN / TOOL_CALL / ASK_USER / FINISH / REJECT */
    private String phase;

    /** 本轮模型推理。首轮必须是条件清单（硬条件 / 软条件 / 缺失信息） */
    private String thought;

    /** 调用的工具名；phase 非 TOOL_CALL 时为 null */
    private String toolName;

    /** 工具入参 JSON 原文，便于复现 */
    private String argsJson;

    /** 工具返回原文（可截断） */
    private String toolObservation;

    /** 引用校验驳回原因（phase=REJECT 时写入） */
    private String rejectReason;

    /** 本步耗时（毫秒） */
    private Integer latencyMs;

    /** 创建时间，由数据库默认值填充 */
    private LocalDateTime createdAt;
}
