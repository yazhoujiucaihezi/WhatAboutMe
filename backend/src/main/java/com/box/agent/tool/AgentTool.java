package com.box.agent.tool;

import java.util.Map;

/**
 * 只读核验工具统一接口。
 */
public interface AgentTool {

    /** 工具唯一名称，与大模型 Prompt 和 Decision.toolName 完全对齐 */
    String name();

    /** 工具说明，用于描述工具用途 */
    String description();

    /**
     * 执行工具调用。
     *
     * @param userId 外部强行注入的学生 ID（严禁信任模型参数传入，防止越权）
     * @param args   大模型传入的参数 Map
     * @return 返回纯 JSON 字符串，作为 agent_step.tool_observation 落库
     */
    String execute(Long userId, Map<String, Object> args);
}
