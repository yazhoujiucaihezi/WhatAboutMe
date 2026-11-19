package com.box.agent;

import com.box.common.agent.ChatRequest;
import com.box.common.agent.Decision;
import com.box.common.exception.BizException;
import com.box.config.AgentProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

@RequiredArgsConstructor
@Component
public class LlmClient {

    private final AgentProperties agentProperties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient =
            HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(10))
                    .build();

    public Decision chat(List<ChatRequest.ChatMessage> messages) throws IOException, InterruptedException {
        ChatRequest chatRequest = new ChatRequest();
        chatRequest.setModel(agentProperties.getLlmModel());
        chatRequest.setMessages(messages);
        String jsonRequest = objectMapper.writeValueAsString(chatRequest);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(agentProperties.getLlmBaseUrl()))
                .header("Content-Type","application/json")
                .header("Authorization","Bearer " + agentProperties.getLlmApiKey())
                .timeout(Duration.ofSeconds(agentProperties.getLlmTimeoutSeconds()))
                .POST(HttpRequest.BodyPublishers.ofString(jsonRequest, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() == 200){
            String text = objectMapper.readTree(response.body()).path("choices")
                    .get(0).path("message").path("content").asText().trim();
            String clean = cleanJsonMarkdown(text);
            return objectMapper.readValue(clean, Decision.class);

        } else {
            throw new BizException("模型调用失败: HTTP " + response.statusCode() + ", " + response.body());
        }

    }


    private String cleanJsonMarkdown(String raw) {
        if (raw == null) {
            return "";
        }
        String text = raw.trim();
        // 判断是否被 ``` 包裹
        if (text.startsWith("```")) {
            // 找到第一行结束的位置（跳过 ``` 或 ```json）
            int firstLineEnd = text.indexOf('\n');
            // 找到最后出现的 ``` 的起始位置
            int lastFence = text.lastIndexOf("```");

            if (firstLineEnd != -1 && lastFence > firstLineEnd) {
                text = text.substring(firstLineEnd + 1, lastFence);
            }
        }
        return text.trim();
    }
}
