package com.box.agent.tool;


import com.box.rag.config.RagProperties;
import com.box.rag.store.VectorStore;
import com.box.service.PolicyKnowledgeService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class PolicyRagTool implements AgentTool{

    private final PolicyKnowledgeService policyKnowledgeService;
    private final ObjectMapper objectMapper;
    private final RagProperties ragProperties;

    public String name(){
        return "search_policy";
    }

    public String description(){
        return  "检索校规、奖学金评定细则等知识库原文（当通知正文未写全评定条件或引用外部细则时调用）";
    }

    public String execute(Long userId, Map<String,Object> args){

        Object rawQuery = args == null ? null : args.get("query");
        String query = rawQuery == null ? "" : String.valueOf(rawQuery).trim();
        if (query.isEmpty()) {
            return "{\"error\":\"缺少 query 参数\"}";
        }

        List<Map<String, Object>> maps = new ArrayList<>();
        int topK = (args.get("topK") instanceof Number n && n.intValue() > 0) ? n.intValue() : ragProperties.getTopK();
        List<VectorStore.ScoredChunk> chunks = policyKnowledgeService.search(query, topK);

        for (VectorStore.ScoredChunk chunk : chunks) {
            maps.add(Map.of("docName",chunk.chunk().getDocName(),
                    "content",chunk.chunk().getContent(),
                    "score",chunk.score()));
        }

        try {
            return objectMapper.writeValueAsString(Map.of("query",query,"hitCount",maps.size(),"hits",maps));
        } catch (JsonProcessingException e) {
            throw new RuntimeException("mj"+e);
        }

    }

}
