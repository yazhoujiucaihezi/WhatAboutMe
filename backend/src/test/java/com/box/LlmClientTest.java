package com.box;

import com.box.agent.LlmClient;
import com.box.common.agent.ChatRequest;
import com.box.common.agent.Decision;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest
public class LlmClientTest {

    @Autowired
    private LlmClient llmClient;

    @Test
    void testChat() throws Exception {
        List<ChatRequest.ChatMessage> messages = List.of(
                ChatRequest.ChatMessage.system("你是一个测试助手，严谨直接。你必须且只能返回纯 JSON，严禁任何额外文本或 Markdown 标记。"),
                ChatRequest.ChatMessage.user("测试连通性，请严格返回如下 JSON 结构：{\"thought\":\"连通测试成功\",\"action\":\"PLAN\"}")
        );

        System.out.println("====== 开始请求大模型 ======");
        Decision response = llmClient.chat(messages);
        System.out.println("====== 大模型返回原始报文 ======");
        System.out.println(response);

        assertNotNull(response);
    }
}
