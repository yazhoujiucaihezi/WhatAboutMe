package com.box.service;

import com.box.rag.store.VectorStore;

import java.util.List;
import java.util.Map;

public interface PolicyKnowledgeService {

    int ingest(String docName, String content);

    Map<String, Object> ingestForApi(String docName, String content);

    List<VectorStore.ScoredChunk> search(String query, int topK);

    List<Map<String, Object>> searchForApi(String query, int topK);

    Map<String, Object> stats();
}
