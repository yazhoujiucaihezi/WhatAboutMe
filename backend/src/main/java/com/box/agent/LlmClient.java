package com.box.agent;

import com.box.common.agent.ChatRequest;
import com.box.common.agent.Decision;
import com.box.config.AgentProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.util.List;

@RequiredArgsConstructor
@Component
public class LlmClient {

    private final AgentProperties agentProperties;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public Decision chat(List<ChatRequest.ChatMessage> messages) throws IOException {
        ChatRequest send = ChatRequest.builder().model(agentProperties.getLlmModel()).messages(messages).build();

        String authorization = restClient.post()
                .uri(agentProperties.getLlmBaseUrl())
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + agentProperties.getLlmApiKey())
                .body(send)
                .retrieve()
                .body(String.class);
        JsonNode jsonNode = objectMapper.readTree(authorization);
        String text = jsonNode.path("choices").path(0).path("message").path("content").asText();
        if (text == null || text.isBlank()){
            throw new RuntimeException("模型端错误或未返回信息");
        }
        text = text.trim();
        if (text.startsWith("```")){
            int i = text.indexOf('\n');
            if (i != -1) {
                text = text.substring(i + 1);
                if (text.endsWith("```")) {
                    text = text.substring(0, text.length() - 3);
                }
            }
        }
        text = text.trim();
        return objectMapper.readValue(text, Decision.class);
    }
}
