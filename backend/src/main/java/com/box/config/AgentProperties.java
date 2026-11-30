package com.box.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** 对应 application.yml 的 whataboutme 组，键名转驼峰即字段名。 */
@Data
@Component
@ConfigurationProperties(prefix = "whataboutme")
public class AgentProperties {

    // ---- 模型 ----
    private String llmBaseUrl = "https://open.bigmodel.cn/api/paas/v4/chat/completions";
    private String llmApiKey;                  // 只从环境变量 LLM_API_KEY 来
    private String llmModel = "glm-4-flash";   // 写进 agent_task.model
    private int llmTimeoutSeconds = 90;

    // ---- 熔断 ----
    private int maxSteps = 8;             // 超限 FAILED(step_limit)
    private int maxQuoteReject = 2;       // 超限 FAILED(quote_invalid)，与步数独立计
    private int maxAskUser = 1;           // 超限 FAILED(ambiguous)
    private int maxNoticeChars = 8000;    // 提示词截断长度

    // ---- 任务与巡检 ----
    private int confirmTimeoutMinutes = 1440;
    private int heartbeatTimeoutMinutes = 2;
    private int batchMaxSize = 50;
    private String promptVersion = "v1";   // 写进 agent_task.prompt_version
    private String systemPrompt;           // 从 application.yml 的 whataboutme.system-prompt 绑定
}
