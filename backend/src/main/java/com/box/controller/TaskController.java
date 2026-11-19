package com.box.controller;

import com.box.common.Result;
import com.box.dto.BatchTaskCreateDTO;
import com.box.service.TaskService;
import com.box.vo.AgentStepVO;
import com.box.vo.BatchCreateVO;
import com.box.vo.TaskVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/tasks")
@RequiredArgsConstructor
public class TaskController {

    private final TaskService taskService;

    @PostMapping({"", "/batch"})
    public Result<BatchCreateVO> batchCreateTasks(@Valid @RequestBody BatchTaskCreateDTO dto) {
        return Result.success(taskService.batchCreateTasks(dto));
    }

    @GetMapping
    public Result<List<TaskVO>> listTasks(@RequestParam Long userId) {
        return Result.success(taskService.listTasksByUserId(userId));
    }

    @GetMapping("/{taskId}/steps")
    public Result<List<AgentStepVO>> getSteps(@PathVariable Long taskId) {
        return Result.success(taskService.listSteps(taskId));
    }

    @PostMapping("/{taskId}/confirm")
    public Result<Void> confirm(@PathVariable Long taskId, @RequestBody Map<String, String> body) {
        String answer = body != null ? body.get("answer") : null;
        taskService.confirm(taskId, answer);
        return Result.success(null);
    }

    @PostMapping("/{taskId}/retry")
    public Result<Void> retry(@PathVariable Long taskId) {
        taskService.retry(taskId);
        return Result.success(null);
    }
}

