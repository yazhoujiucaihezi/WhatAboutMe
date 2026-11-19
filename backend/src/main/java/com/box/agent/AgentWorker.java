package com.box.agent;

import com.box.mapper.ScreenTaskMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.LocalDateTime;

@RequiredArgsConstructor
@Component
public class AgentWorker {

    private final ScreenTaskMapper taskMapper;
    private final ThreadPoolTaskExecutor agentExecutor;
    private final AgentEngine agentEngine;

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
        } catch (Throwable e) {
            String msg = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            if (msg.length() > 500) {
                msg = msg.substring(0, 500);
            }
            taskMapper.failFromRunning(taskId, msg, LocalDateTime.now());
        }
    }

    public void runLoopSafety(Long taskId) throws IOException, InterruptedException {
        agentEngine.runLoop(taskId);
    }

    public void submitResume(Long taskId) {
        agentExecutor.execute(() -> run(taskId));
    }
}
