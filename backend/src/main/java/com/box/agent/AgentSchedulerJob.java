package com.box.agent;

import com.box.common.exception.ErrorCode;
import com.box.config.AgentProperties;
import com.box.entity.AgentTask;
import com.box.mapper.AgentTaskMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@RequiredArgsConstructor
@Component
public class AgentSchedulerJob {

    private final AgentTaskMapper taskMapper;
    private final AgentProperties agentProperties;
    private final AgentWorker worker;

    @Scheduled(fixedDelay = 60_000)
    public void fixZombieAgents() {
        List<AgentTask> agentTasks = taskMapper.selectZombies(
                LocalDateTime.now().minusMinutes(agentProperties.getHeartbeatTimeoutMinutes()),
                100);
        for (AgentTask agentTask : agentTasks) {
            int i = taskMapper.resetToPending(agentTask.getId());
            if (i == 1){
                worker.submit(agentTask.getId());
            }
        }
    }

    @Scheduled(fixedDelay = 300_000)
    public void failFromConfirm() {
        for (AgentTask task : taskMapper.selectConfirmTimeout(LocalDateTime.now(), 100)) {
            taskMapper.failFromConfirm(task.getId(), ErrorCode.TIMEOUT,LocalDateTime.now());
        }
    }
}
