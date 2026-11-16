package com.box.controller;

import com.box.common.Result;
import com.box.dto.BatchTaskCreateDTO;
import com.box.service.TaskService;
import com.box.vo.BatchCreateVO;
import com.box.vo.TaskVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/tasks")
@RequiredArgsConstructor
public class TaskController {

    private final TaskService taskService;

    @PostMapping({"","/batch"})
    public Result<BatchCreateVO> batchCreateTasks(@Valid @RequestBody BatchTaskCreateDTO dto) {
        return Result.success(taskService.batchCreateTasks(dto));
    }

    @GetMapping
    public Result<List<TaskVO>> listTasks(@RequestParam Long userId){
        return Result.success(taskService.listTasksByUserId(userId));
    }

}
