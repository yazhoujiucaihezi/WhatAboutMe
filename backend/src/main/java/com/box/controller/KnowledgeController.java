package com.box.controller;

import com.box.common.Result;
import com.box.service.PolicyKnowledgeService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/knowledge")
@RequiredArgsConstructor
public class KnowledgeController {

    private final PolicyKnowledgeService policyKnowledgeService;

    public record IngestRequest(String docName, String content) {}

    //查看库里面是否有文件
    @GetMapping("/stats")
    public Result<Map<String, Object>> stats() {
        return Result.success(policyKnowledgeService.stats());
    }


    @PostMapping("/ingest")
    public Result<Map<String, Object>> ingest(@RequestBody IngestRequest req) {
        return Result.success(policyKnowledgeService.ingestForApi(
                req == null ? null : req.docName(),
                req == null ? null : req.content()
        ));
    }

    @GetMapping("/search")
    public Result<List<Map<String, Object>>> search(
            @RequestParam("q") String q,
            @RequestParam(value = "topK", defaultValue = "3") int topK) {
        return Result.success(policyKnowledgeService.searchForApi(q, topK));
    }

}
