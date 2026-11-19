package com.box.agent;

import com.box.common.exception.ErrorCode;
import com.box.config.AgentProperties;
import com.box.entity.ScreenTask;
import com.box.mapper.ScreenTaskMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@EnableScheduling
@RequiredArgsConstructor
@Component
public class AgentSchedulerJob {

    private final ScreenTaskMapper taskMapper;
    private final AgentProperties agentProperties;
    private final AgentWorker worker;

    @Scheduled(fixedDelay = 60_000)
    public void fixZombieAgents() {
        List<ScreenTask> tasks = taskMapper.selectZombies(LocalDateTime.now().minusMinutes(agentProperties.getHeartbeatTimeoutMinutes()), agentProperties.getBatchMaxSize());
        for (ScreenTask task : tasks) {
            int i = taskMapper.resetToPending(task.getId());
            if (i > 0) {
                worker.submit(task.getId());
            }
        }
    }

    @Scheduled(fixedDelay = 300_000)
    public void failFromConfirm() {
        List<ScreenTask> tasks = taskMapper.selectConfirmTimeout(LocalDateTime.now(), agentProperties.getBatchMaxSize());
        for (ScreenTask task : tasks) {
            taskMapper.failFromConfirm(task.getId(), ErrorCode.TIMEOUT, LocalDateTime.now());
        }
    }

}
