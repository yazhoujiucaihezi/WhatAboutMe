package com.box.rag.store;

import com.box.rag.config.RagProperties;
import com.box.rag.model.DocumentChunk;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

@Component
@RequiredArgsConstructor
public class VectorStore {

    private final RagProperties properties;
    private final ObjectMapper objectMapper;
    private final List<DocumentChunk> chunks = new ArrayList<>();

    @PostConstruct
    public void load(){
        File file = new File(properties.getIndexPath());

        if (!file.exists() || file.length() == 0) return;

        try {
            List<DocumentChunk> loaded = objectMapper.readValue(file, new TypeReference<>() {
            });
            chunks.addAll(loaded);

        } catch (IOException e) {
            throw new RuntimeException("mj"+e);
        }
    }

    public void saveAll(String docName, List<DocumentChunk> newChunks){
        //如果有旧的同名文件先remove
        chunks.removeIf(chunk -> Objects.equals(chunk.getDocName(),docName));
        //把新的chunks全都add进chunks中
        chunks.addAll(newChunks);

        //新增文件夹在IndexPath
        File file = new File(properties.getIndexPath());
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()){
            parent.mkdirs();
        }

        try {
            objectMapper.writerWithDefaultPrettyPrinter().writeValue(file,chunks);
        } catch (IOException e) {
            throw new RuntimeException("保存向量索引失败", e);
        }
    }

    public record ScoredChunk(DocumentChunk chunk, double score) {}

    public List<ScoredChunk> search(double[] queryVector, int topK) {
        List<ScoredChunk> scoredChunks = new ArrayList<>();
        for (DocumentChunk chunk : chunks) {
            if (chunk.getEmbedding() == null) {
                continue;
            }
            double score = cosineSimilarity(chunk.getEmbedding(), queryVector);
            scoredChunks.add(new ScoredChunk(chunk, score));
        }
        scoredChunks.sort(Comparator.comparingDouble(ScoredChunk::score).reversed());
        return scoredChunks.stream().limit(topK).toList();
    }

    public List<DocumentChunk> getAll() {
        return List.copyOf(chunks);
    }

    private double cosineSimilarity(double[] a, double[] b){
        if (a == null || b == null || a.length != b.length || a.length == 0){
            return 0.0;
        }

        double dot = 0.0;
        double normA = 0.0;
        double normB = 0.0;

        for (int i = 0; i < a.length; i++){
            dot += a[i] * b[i];
            normA += a[i] * a[i];
            normB += b[i] * b[i];
        }

        if (normA == 0 || normB == 0) return 0.0;
        return dot / (Math.sqrt(normA) * Math.sqrt(normB));

    }

}
