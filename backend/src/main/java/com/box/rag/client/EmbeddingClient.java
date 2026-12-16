package com.box.rag.client;

import com.box.rag.config.RagProperties;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Map;

@Component
public class EmbeddingClient {


    private final RestClient restClient;
    private final RagProperties ragProperties;


    public EmbeddingClient(
            @Qualifier("ragRestClient") RestClient restClient,
            RagProperties ragProperties) {
        this.restClient = restClient;
        this.ragProperties = ragProperties;
    }


    public double[] embed(String text){
        JsonNode node = restClient.post()
                .uri(ragProperties.getEmbeddingUrl())
                .header("Authorization", "Bearer " + ragProperties.getApiKey())
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("model", ragProperties.getEmbeddingModel(), "input", text))
                .retrieve().body(JsonNode.class);
        JsonNode data = null;
        if (node != null) {
            data = node.path("data");
        }
        if (data != null && (!data.isArray() || data.isEmpty())) {
            throw new RuntimeException("mj");
        }

        JsonNode emb = null;
        if (data != null) {
            emb = data.get(0).path("embedding");
        }
        double[] result = null;
        if (emb != null) {
            result = new double[emb.size()];
        }
        if (emb != null) {
            for (int i = 0; i<emb.size(); i++){
                result[i] = emb.get(i).asDouble();
            }
        }
        return result;

    }
}
