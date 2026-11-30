package com.box.agent;

import com.box.mapper.AgentTaskMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.LocalDateTime;

@RequiredArgsConstructor
@Component
public class AgentWorker {

    private final AgentTaskMapper taskMapper;
    private final ThreadPoolTaskExecutor agentExecutor;
    private final AgentEngine agentEngine;

    public void submit(Long taskId) {

        agentExecutor.execute(()-> {
                    int i = taskMapper.claimPending(taskId, LocalDateTime.now());
                    if (i == 1) {
                        try {
                            agentEngine.runLoop(taskId);
                        } catch (Throwable e) {
                            String s = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
                            if (s.length() > 500){
                                s = s.substring(0,500);
                            }
                            taskMapper.failFromRunning(taskId, s, LocalDateTime.now());
                        }
                    }
                }
        );

    }

    public void submitResume(Long taskId) {
        agentExecutor.execute(()->{
            try {
                agentEngine.runLoop(taskId);
            } catch (Throwable e) {
                String s = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
                if (s.length() > 500){
                    s = s.substring(0,500);
                }
                taskMapper.failFromRunning(taskId, s, LocalDateTime.now());
            }
        });
    }
}
