package com.box.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.util.Map;

/**
 * 大模型单轮输出的统一协议对象。
 *
 * <p>每轮模型只允许返回一个 JSON 对象，后端用 Jackson 直接反序列化成这个类，
 * <b>全程不做正则提取</b>。这一点很重要：正则抠 JSON 是这类项目最常见的崩点，
 * 模型只要换个换行或加个 ```json 就解析失败。
 *
 * <p><b>为什么 action 用 String 而不是枚举：</b>
 * 模型偶尔会输出 {@code "TOOL_CALL "}（带空格）或小写，
 * 用枚举会直接抛异常，整轮白跑。用 String 接收、在服务层 {@code trim + toUpperCase} 归一化，
 * 无法识别时当作格式错误打回，比抛异常可控。
 *
 * <p>字段含义见每个字段注释；示例：
 * <pre>{@code
 * {
 *   "thought": "第1轮：拆出 3 个条件……",
 *   "action": "TOOL_CALL",
 *   "toolName": "query_completed_courses",
 *   "toolArgs": {"keyword": "数据结构"},
 *   "question": null,
 *   "finalCard": null
 * }
 * }</pre>
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class AgentActionDTO {

    /** ---------- action 取值常量，避免全项目写裸字符串 ---------- */

    /** 首轮条件拆解，或中途重新规划 */
    public static final String ACTION_PLAN = "PLAN";
    /** 调用一个只读工具 */
    public static final String ACTION_TOOL_CALL = "TOOL_CALL";
    /** 条件存在歧义，挂起并追问用户 */
    public static final String ACTION_ASK_USER = "ASK_USER";
    /** 结案，输出结论卡片 */
    public static final String ACTION_FINISH = "FINISH";

    /**
     * 本轮推理过程。
     * <p>首轮必须是条件清单：把通知拆成"硬条件 / 软条件（优先、建议类）/ 缺失信息"三类，
     * 后续轮次写"当前核验到哪一条、结论是什么"。
     * <p>这个字段不只是给人看的——挂起唤醒重建上下文时，它决定了模型记不记得自己查过什么。
     */
    private String thought;

    /** 本步要做的动作：PLAN / TOOL_CALL / ASK_USER / FINISH */
    private String action;

    /** action = TOOL_CALL 时必填，其余情况为 null */
    private String toolName;

    /**
     * 工具入参。
     * <p>用 Map 而不是强类型，因为不同工具参数结构不同；
     * 执行前会按工具签名做一次参数校验，缺参直接返回错误文本给模型自己修正，不抛异常。
     */
    private Map<String, Object> toolArgs;

    /** action = ASK_USER 时必填，一句话追问，必须能被人直接回答 */
    private String question;

    /** action = FINISH 时必填，结论卡片 */
    private FinalCardDTO finalCard;
}
