package com.box.agent;

import com.box.mapper.AgentTaskMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@RequiredArgsConstructor
@Component
public class AgentWorker {

    private final AgentTaskMapper taskMapper;
    private final ThreadPoolTaskExecutor agentExecutor;
    private final AgentEngine agentEngine;

    //提交任务到runLoop循环判定
    public void submit(Long taskId) {

        //新建异步任务
        agentExecutor.execute(()-> {
                    //把pending改成running
                    int i = taskMapper.claimPending(taskId, LocalDateTime.now());
                    if (i == 1) {
                        try {
                            //如果占了位置，把task扔进循环任务
                            agentEngine.runLoop(taskId);
                        } catch (Throwable e) {
                            String s = e.getMessage() != null
                                    ? e.getMessage() : e.getClass().getSimpleName();

                            if (s.length() > 500){
                                s = s.substring(0,500);
                            }
                            taskMapper.failFromRunning(taskId, s, LocalDateTime.now());
                        }
                    }
                }
        );

    }

    //用户回答问题后恢复被挂起的任务
    public void submitResume(Long taskId) {
        //新建异步任务
        agentExecutor.execute(()->{
          //由于状态已经在impl被改成running了所以不用改status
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
