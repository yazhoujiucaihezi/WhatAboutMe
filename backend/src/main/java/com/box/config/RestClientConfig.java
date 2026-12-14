package com.box.config;

import com.box.rag.config.RagProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.InetSocketAddress;
import java.net.ProxySelector;
import java.net.http.HttpClient;
import java.time.Duration;

/**
 * 全局 RestClient 配置：
 * - llmRestClient（@Primary）：直连主对话大模型（DeepSeek 等）
 * - ragRestClient：支持本地代理，供 RAG EmbeddingClient 使用
 */
@Configuration
public class RestClientConfig {

    @Bean
    @Primary
    public RestClient llmRestClient(AgentProperties agentProperties) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(10));
        factory.setReadTimeout(Duration.ofSeconds(agentProperties.getLlmTimeoutSeconds()));
        return RestClient.builder()
                .requestFactory(factory)
                .build();
    }

    @Bean("ragRestClient")
    public RestClient ragRestClient(RagProperties props) {
        HttpClient.Builder httpBuilder = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10));
        if (props.getProxyHost() != null && !props.getProxyHost().isBlank() && props.getProxyPort() > 0) {
            httpBuilder.proxy(ProxySelector.of(new InetSocketAddress(props.getProxyHost(), props.getProxyPort())));
        }
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpBuilder.build());
        factory.setReadTimeout(Duration.ofSeconds(30));
        return RestClient.builder()
                .requestFactory(factory)
                .build();
    }
}
