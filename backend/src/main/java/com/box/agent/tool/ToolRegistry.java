package com.box.agent.tool;

import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class ToolRegistry {

    private final Map<String, AgentTool> tools = new HashMap<>();

    public ToolRegistry(List<AgentTool> toolList) {
        if (toolList != null) {
            for (AgentTool tool : toolList) {
                tools.put(tool.name(), tool);
            }
        }
    }

    public String execute(String toolName, Long userId, Map<String, Object> args) {
        if (toolName == null || toolName.isBlank()) {
            return "{\"error\":\"未指定工具名\",\"availableTools\":\"" + tools.keySet() + "\"}";
        }
        AgentTool tool = tools.get(toolName);
        if (tool == null) {
            return "{\"error\":\"未知工具: " + toolName.replace("\"", "'") + "\",\"availableTools\":\"" + tools.keySet() + "\"}";
        }
        try {
            return tool.execute(userId, args == null ? Map.of() : args);
        } catch (Exception e) {
            String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage().replace("\"", "'");
            return "{\"error\":\"工具执行异常: " + msg + "\"}";
        }
    }
}
