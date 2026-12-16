package com.box.service.impl;

import com.box.common.exception.BizException;
import com.box.rag.client.EmbeddingClient;
import com.box.rag.config.RagProperties;
import com.box.rag.core.KeywordRetriever;
import com.box.rag.core.RrfFusion;
import com.box.rag.core.TextChunker;
import com.box.rag.model.DocumentChunk;
import com.box.rag.store.VectorStore;
import com.box.service.PolicyKnowledgeService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class PolicyKnowledgeServiceImpl implements PolicyKnowledgeService {

    private final RagProperties properties;
    private final TextChunker chunker;
    private final EmbeddingClient client;
    private final KeywordRetriever retriever;
    private final RrfFusion rrfFusion;
    private final VectorStore vectorStore;

    @Override
    public int ingest(String docName, String content) {

        List<String> split = chunker.split(content, properties.getChunkSize(), properties.getChunkOverlap());
        List<DocumentChunk> chunks = new ArrayList<>();
        int i = 0;
        for (String s : split) {
            i++;
            double[] embedding = client.embed(s);

            DocumentChunk chunk = new DocumentChunk();
            chunk.setId(docName+"#"+i);
            chunk.setContent(s);
            chunk.setEmbedding(embedding);
            chunk.setDocName(docName);
            chunks.add(chunk);
        }
        vectorStore.saveAll(docName,chunks);
        return chunks.size();
    }

    @Override
    public Map<String, Object> ingestForApi(String docName, String content) {
        if (docName == null || docName.isBlank() || content == null || content.isBlank()) {
            throw new BizException("文档名称和正文内容不能为空");
        }
        String trimmedDocName = docName.trim();
        int chunkCount = ingest(trimmedDocName, content.trim());
        return Map.of("docName", trimmedDocName, "chunkCount", chunkCount);
    }

    @Override
    public List<VectorStore.ScoredChunk> search(String query, int topK) {

        if (query == null || query.isBlank() || vectorStore.getAll().isEmpty()){
            return List.of();
        }

        int k = topK > 0 ? topK : properties.getTopK();
        int candidateK = k *2;

        return rrfFusion.fuse(
                vectorStore.search(client.embed(query),candidateK),
                retriever.search(query,vectorStore.getAll(),candidateK),
                properties.getRrfK(),k);

    }

    @Override
    public List<Map<String, Object>> searchForApi(String query, int topK) {
        if (query == null || query.isBlank()) {
            return List.of();
        }
        List<VectorStore.ScoredChunk> hits = search(query.trim(), topK);
        List<Map<String, Object>> result = new ArrayList<>();
        for (VectorStore.ScoredChunk sc : hits) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("docName", sc.chunk().getDocName());
            item.put("content", sc.chunk().getContent());
            item.put("score", sc.score());
            result.add(item);
        }
        return result;
    }

    @Override
    public Map<String, Object> stats() {

        List<Map<String,Object>> docs = new ArrayList<>();
        Map<String,Integer> countMap = new LinkedHashMap<>();
        List<DocumentChunk> all = vectorStore.getAll();
        for (DocumentChunk chunk : all) {
         countMap.merge(chunk.getDocName(),1, Integer::sum);
        }
        for (Map.Entry<String, Integer> entry : countMap.entrySet()) {
            docs.add(Map.of("docName",entry.getKey(),"chunkCount",entry.getValue()));
        }
        return Map.of("docCount",countMap.size(),"chunkCount",all.size(),"docs",docs);

    }


}
