package com.box.rag.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Agentic RAG 校规知识库配置项，绑定 application.yml 中的 rag.*
 */
@Data
@Component
@ConfigurationProperties(prefix = "rag")
public class RagProperties {

    private String apiKey;
    private String embeddingUrl;
    private String embeddingModel;

    private String proxyHost;
    private int proxyPort;

    private int chunkSize = 300;
    private int chunkOverlap = 50;

    private int topK = 3;
    private int rrfK = 60;

    private String indexPath = "data/policy-rag-index.json";
}
