package com.box.controller;

import com.box.common.Result;
import com.box.rag.store.VectorStore;
import com.box.service.PolicyKnowledgeService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/knowledge")
@RequiredArgsConstructor
public class KnowledgeController {

    private final PolicyKnowledgeService policyKnowledgeService;

    public record IngestRequest(String docName, String content) {}

    @GetMapping("/stats")
    public Result<Map<String, Object>> stats() {
        return Result.success(policyKnowledgeService.stats());
    }

    @PostMapping("/ingest")
    public Result<Map<String, Object>> ingest(@RequestBody IngestRequest req) {
        if (req == null || req.docName() == null || req.docName().isBlank()
                || req.content() == null || req.content().isBlank()) {
            return Result.fail(Result.CODE_BAD_REQUEST, "文档名称和正文内容不能为空");
        }
        String docName = req.docName().trim();
        int chunkCount = policyKnowledgeService.ingest(docName, req.content().trim());
        return Result.success(Map.of("docName", docName, "chunkCount", chunkCount));
    }

    @GetMapping("/search")
    public Result<List<Map<String, Object>>> search(
            @RequestParam("q") String q,
            @RequestParam(value = "topK", defaultValue = "3") int topK) {
        if (q == null || q.isBlank()) {
            return Result.success(List.of());
        }
        List<VectorStore.ScoredChunk> hits = policyKnowledgeService.search(q.trim(), topK);
        List<Map<String, Object>> result = new ArrayList<>();
        for (VectorStore.ScoredChunk sc : hits) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("docName", sc.chunk().getDocName());
            item.put("content", sc.chunk().getContent());
            item.put("score", sc.score());
            result.add(item);
        }
        return Result.success(result);
    }

}
