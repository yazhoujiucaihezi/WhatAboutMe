package com.box.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 单步轨迹视图，用于前端展示"推理过程"和开发阶段单步排障。
 *
 * <p>这个 VO 是"可解释"的落点：用户点开一条结论，能看到模型每一步查了什么、
 * 拿到了什么、为什么这么判断。没有它，"带原文引用"就只是一句口号。
 */
@Data
public class AgentStepVO {

    /** 步号，从 1 开始 */
    private Integer seq;

    /** 阶段原始值：PLAN / TOOL_CALL / ASK_USER / FINISH / REJECT */
    private String phase;

    /** 阶段中文文案，如"调用工具""等待确认""校验打回" */
    private String phaseText;

    /** 本轮推理。首轮是条件清单（硬条件 / 软条件 / 缺失信息） */
    private String thought;

    /** 工具名；非 TOOL_CALL 阶段为 null */
    private String toolName;

    /**
     * 工具入参 JSON 原文。
     * <p>这里保持 String 而不是反序列化成对象：不同工具参数结构不同，
     * 且排障时原文字符串比结构化对象更好看、更容易复制去复现。
     */
    private String toolArgs;

    /** 工具返回原文（可能已截断）；REJECT 阶段是校验失败原因 */
    private String observation;

    /** 本步耗时（毫秒） */
    private Integer latencyMs;

    /** 该步发生时间 */
    private LocalDateTime createdAt;
}
