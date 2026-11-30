package com.box.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

/**
 * 全局 RestClient 配置（统一管理连接与读取超时）。
 */
@Configuration
public class RestClientConfig {

    @Bean
    public RestClient llmRestClient(AgentProperties agentProperties) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(10));
        factory.setReadTimeout(Duration.ofSeconds(agentProperties.getLlmTimeoutSeconds()));
        return RestClient.builder()
                .requestFactory(factory)
                .build();
    }
}
