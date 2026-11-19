package com.box.agent;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class ToolRegistry {

    private final Map<String, AgentTool> tools = new ConcurrentHashMap<>();

    public ToolRegistry(List<AgentTool> toolList){
        for (AgentTool tool : toolList) {
            this.tools.put(tool.name(), tool);
        }
    }

    public String execute(String toolName, Long userId, Map<String, Object> args){

        AgentTool tool = tools.get(toolName);

        if (tool == null) {
            return "{\"found\": false, \"error\": \"未识别的工具\"}";
        }
        return tool.execute(userId, args);
    }

}
