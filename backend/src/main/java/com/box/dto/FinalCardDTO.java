package com.box.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.util.List;

/**
 * 结论卡片：Agent 最终交付给用户的东西。
 *
 * <p>这个类同时出现在两个位置：
 * <ol>
 *   <li>{@link AgentActionDTO#getFinalCard()}——模型输出；</li>
 *   <li>{@code TaskVO#getCard()}——接口返回，前端直接渲染。</li>
 * </ol>
 *
 * <p><b>{@code evidenceQuotes} 是整个项目的可信度来源</b>：
 * 每条引用必须逐字出现在 {@code notice.raw_text} 中，由后端程序校验，
 * 不依赖模型自觉。校验不过就打回重写，超过次数直接 FAILED。
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class FinalCardDTO {

    /**
     * 这条通知是否适用于本人。
     * <p>用 Boolean 包装类型而不是 boolean：模型漏输出时必须能被识别为 null 并打回，
     * 用基本类型会默认成 false，等于悄悄给出一个"不适用"的错误结论。
     */
    private Boolean applicable;

    /**
     * 截止日期，格式 {@code yyyy-MM-dd}；通知里没写则为 null。
     * <p>用 String 接收而不是 LocalDate：模型经常输出"2026年11月25日"或"11月25日前"，
     * 直接反序列化成 LocalDate 会整轮解析失败。这里先收原文，再由服务端宽松解析。
     */
    private String deadline;

    /** 需要准备的材料清单，逐条列出，不要合并成一段话 */
    private List<String> materials;

    /** 是否与本人已有日程冲突；未查日程工具时留 null，不要默认 false */
    private Boolean scheduleConflict;

    /**
     * 原文引用，至少一条。
     * <p>{@code applicable = false} 时同样必填——"因为要求困难生认定而你不是"这种结论
     * 也需要原文支撑，否则模型可以随便说不适用。
     */
    private List<String> evidenceQuotes;

    /** 一句话理由，指明命中了哪条条件、或违反了哪条条件 */
    private String reason;
}
