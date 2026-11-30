package com.box.common.exception;

import lombok.experimental.UtilityClass;

/**
 * 任务失败时写入 agent_task.error_msg 的标准错误码。
 *
 * <p>只写这里的值，不要写中文；前端拿 labelOf 转成可读文案。
 * 判断"为什么失败"时直接比对常量，不要比对字符串字面量。
 */
@UtilityClass
public class ErrorCode {

    /** 步数超限：step_cnt 达到 max-steps（默认 8），含工具调用与引用打回。 */
    public static final String STEP_LIMIT = "step_limit";

    /** 重复调用：同一工具 + 同一参数（归一化后）第 4 次出现。第 3 次只回注纠偏提示，不中断。 */
    public static final String TOOL_REPEAT = "tool_repeat";

    /** 输出格式错：模型连续 2 轮返回的不是可解析的 JSON，或 action 不在白名单内。 */
    public static final String BAD_FORMAT = "bad_format";

    /** 模型超时：连接 10s / 读 90s 超时，且重试 2 次后仍失败。 */
    public static final String LLM_TIMEOUT = "llm_timeout";

    /** 模型服务异常：返回 5xx 或 429，重试 2 次后仍失败。4xx（除 429）不重试，直接落这个码。 */
    public static final String LLM_ERROR = "llm_error";

    /** 引用不通过：六步校验失败且 quote_reject_cnt 达到 max-quote-reject（默认 2）。 */
    public static final String QUOTE_INVALID = "quote_invalid";

    /** 信息不足：存在影响结论的 MISSING 条件，但已经追问过一次（ask_count 达到上限）。 */
    public static final String AMBIGUOUS = "ambiguous";

    /** 追问超时：WAITING_CONFIRM 超过 expire_at 仍没人回答，由定时任务置失败。 */
    public static final String TIMEOUT = "timeout";

    /** 任务超时：单条任务总耗时超过 15 分钟（防止模型或工具卡死的兜底）。 */
    public static final String TASK_TIMEOUT = "task_timeout";

    /** 内部错误：推理循环里抛了未捕获异常，由 AgentWorker 兜底写入。出现这个码说明是代码 bug，不是业务问题。 */
    public static final String INTERNAL_ERROR = "internal_error";

    /** 给前端展示的中文说明；未知码原样返回，避免把 null 或空串显示给用户。 */
    public static String labelOf(String code) {
        if (code == null) {
            return null;
        }
        return switch (code) {
            case STEP_LIMIT -> "推理步数超限";
            case TOOL_REPEAT -> "重复调用同一工具";
            case BAD_FORMAT -> "模型输出格式错误";
            case LLM_TIMEOUT -> "模型调用超时";
            case LLM_ERROR -> "模型服务异常";
            case QUOTE_INVALID -> "引用原文校验未通过";
            case AMBIGUOUS -> "信息不足无法判定";
            case TIMEOUT -> "等待确认超时";
            case TASK_TIMEOUT -> "任务执行超时";
            case INTERNAL_ERROR -> "系统内部错误";
            default -> code;
        };
    }
}
