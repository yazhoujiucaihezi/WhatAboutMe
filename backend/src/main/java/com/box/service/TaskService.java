package com.box.service;

import com.box.dto.BatchTaskCreateDTO;
import com.box.vo.AgentStepVO;
import com.box.vo.BatchCreateVO;
import com.box.vo.TaskVO;

import java.util.List;

public interface TaskService {
    BatchCreateVO batchCreateTasks(BatchTaskCreateDTO dto);

    List<TaskVO> listTasksByUserId(Long userId);

    List<AgentStepVO> listSteps(Long taskId);

    void confirm(Long taskId, String answer);

    void retry(Long taskId);
}
