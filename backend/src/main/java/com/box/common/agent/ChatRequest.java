package com.box.common.agent;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 兼容 OpenAI / 智谱标准协议的 Chat Completion 请求体。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatRequest {

    /** 模型名称（如 glm-4-flash） */
    private String model;

    /** 采样温度，严谨研判场景固定 0.1 */
    @Builder.Default
    private Double temperature = 0.1;

    /** 对话上下文消息列表 */
    private List<ChatMessage> messages;

    /**
     * 单条对话消息
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChatMessage {
        /** 角色：system / user / assistant */
        private String role;
        /** 消息内容 */
        private String content;

        public static ChatMessage system(String content) {
            return new ChatMessage("system", content);
        }

        public static ChatMessage user(String content) {
            return new ChatMessage("user", content);
        }

        public static ChatMessage assistant(String content) {
            return new ChatMessage("assistant", content);
        }
    }
}
