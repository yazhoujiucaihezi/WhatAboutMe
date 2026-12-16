package com.box.rag.core;

import com.box.rag.model.DocumentChunk;
import com.box.rag.store.VectorStore;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class KeywordRetriever {

    private static final Pattern TOKEN_PATTERN = Pattern.compile("[a-z0-9]+|[\\u4e00-\\u9fa5]+");

    public List<VectorStore.ScoredChunk> search(String query, List<DocumentChunk> chunks, int topK) {
        Set<String> queryTerms = new HashSet<>(tokenize(query));
        if (queryTerms.isEmpty() || chunks == null || chunks.isEmpty()) {
            return List.of();
        }

        List<List<String>> docTokensList = new ArrayList<>();
        Map<String, Integer> dfMap = new HashMap<>();
        for (DocumentChunk chunk : chunks) {
            List<String> tokens = tokenize(chunk.getContent());
            docTokensList.add(tokens);
            for (String s : new HashSet<>(tokens)) {
                dfMap.merge(s, 1, Integer::sum);
            }
        }

        List<VectorStore.ScoredChunk> scored = new ArrayList<>();
        for (int i = 0; i < docTokensList.size(); i++) {
            List<String> docTokens = docTokensList.get(i);
            double score = 0.0;
            for (String term : queryTerms) {
                int tf = Collections.frequency(docTokens, term);
                if (tf > 0) {
                    int df = dfMap.getOrDefault(term, 0);
                    double idf = Math.log((chunks.size() + 1.0) / (df + 1.0)) + 1.0;
                    score += tf * idf;
                }
            }
            if (score > 0) {
                scored.add(new VectorStore.ScoredChunk(chunks.get(i), score));
            }
        }

        scored.sort(Comparator.comparingDouble(VectorStore.ScoredChunk::score).reversed());
        return scored.stream().limit(topK).toList();
    }

    private List<String> tokenize(String text) {
        List<String> tokens = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return tokens;
        }
        Matcher m = TOKEN_PATTERN.matcher(text.toLowerCase());
        while (m.find()) {
            String part = m.group();
            if (part.charAt(0) >= 0x4e00 && part.charAt(0) <= 0x9fa5) {
                if (part.length() == 1) {
                    tokens.add(part);
                    continue;
                }
                for (int i = 0; i < part.length() - 1; i++) {
                    tokens.add(part.substring(i, i + 2));
                }
                continue;
            }
            tokens.add(part);
        }
        return tokens;
    }
}
