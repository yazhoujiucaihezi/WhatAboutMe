package com.box.agent;

import com.box.mapper.ScreenTaskMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@RequiredArgsConstructor
@Component
public class AgentWorker {

    private final ScreenTaskMapper taskMapper;
    private final ThreadPoolTaskExecutor agentExecutor;

    public void submit(Long taskId){
        agentExecutor.execute(() -> {
            int update = taskMapper.claimPending(taskId, LocalDateTime.now());
            if (update == 1){
                run(taskId);
            }
        });
    }

    public void run(Long taskId) {
        try {
            runLoopSafety(taskId);
        }catch (Throwable e){
            taskMapper.failFromRunning(taskId, e.getMessage(), LocalDateTime.now());
        }
    }

    public void runLoopSafety(Long taskId){
        throw new UnsupportedOperationException(taskId+"引擎尚未完成");
    }

}
