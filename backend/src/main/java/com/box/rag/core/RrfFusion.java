package com.box.rag.core;

import com.box.rag.model.DocumentChunk;
import com.box.rag.store.VectorStore;
import org.springframework.stereotype.Component;

import java.util.*;

@Component
public class RrfFusion {

    public List<VectorStore.ScoredChunk> fuse(
            List<VectorStore.ScoredChunk> vectorList,
            List<VectorStore.ScoredChunk> keywordList,
            int rrfK,
            int topK) {

        Map<String, Double> scoreMap = new HashMap<>();
        Map<String, DocumentChunk> chunkMap = new HashMap<>();

        getScore(vectorList, rrfK, scoreMap, chunkMap);
        getScore(keywordList, rrfK, scoreMap, chunkMap);

        List<VectorStore.ScoredChunk> result = new ArrayList<>();
        for (Map.Entry<String, Double> entry : scoreMap.entrySet()) {
            String chunkId = entry.getKey();
            Double score = entry.getValue();
            DocumentChunk chunk = chunkMap.get(chunkId);
            result.add(new VectorStore.ScoredChunk(chunk, score));
        }
        result.sort(Comparator.comparingDouble(VectorStore.ScoredChunk::score).reversed());
        return result.stream().limit(topK).toList();
    }

    private void getScore(List<VectorStore.ScoredChunk> list, int rrfK, Map<String, Double> scoreMap, Map<String, DocumentChunk> chunkMap) {
        if (list == null) {
            return;
        }
        for (int i = 0; i < list.size(); i++) {
            DocumentChunk chunk = list.get(i).chunk();
            scoreMap.merge(chunk.getId(), 1.0 / (rrfK + i + 1), Double::sum);
            chunkMap.put(chunk.getId(), chunk);
        }
    }
}
