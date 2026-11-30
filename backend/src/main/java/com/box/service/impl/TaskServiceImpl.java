package com.box.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.box.agent.AgentWorker;
import com.box.common.constant.TaskStatus;
import com.box.common.exception.BizException;
import com.box.config.AgentProperties;
import com.box.converter.TaskConverter;
import com.box.dto.BatchTaskCreateDTO;
import com.box.entity.AgentStep;
import com.box.entity.AgentTask;
import com.box.entity.Notice;
import com.box.mapper.AgentStepMapper;
import com.box.mapper.NoticeMapper;
import com.box.mapper.AgentTaskMapper;
import com.box.service.TaskService;
import com.box.vo.AgentStepVO;
import com.box.vo.BatchCreateVO;
import com.box.vo.TaskVO;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TaskServiceImpl implements TaskService {

    private final AgentTaskMapper taskMapper;
    private final NoticeMapper noticeMapper;
    private final AgentWorker worker;
    private final AgentStepMapper agentStepMapper;
    private final AgentProperties properties;

    @Override
    public BatchCreateVO batchCreateTasks(BatchTaskCreateDTO dto) {
        BatchCreateVO vo = new BatchCreateVO();
        List<Long> noticeIds = dto.getNoticeIds();
        int total = 0;
        int create = 0;
        String batchNo = UUID.randomUUID().toString().substring(0, 4);
        LinkedHashSet<Long> longs = new LinkedHashSet<>(dto.getNoticeIds());
        List<Long> taskIds = new ArrayList<>();
        for (Long noticeId : longs) {
            total++;
            AgentTask task = new AgentTask();
            task.setBatchNo(batchNo);
            task.setNoticeId(noticeId);
            task.setUserId(dto.getUserId());
            task.setStatus(TaskStatus.PENDING);
            task.setStepCnt(0);
            task.setModel(properties.getLlmModel());
            task.setCreatedAt(LocalDateTime.now());
            task.setUpdatedAt(LocalDateTime.now());
            task.setPromptVersion(properties.getPromptVersion());
            try {
                int insert = taskMapper.insert(task);
                if (insert == 1){
                    create++;
                    taskIds.add(task.getId());
                }
            } catch (DuplicateKeyException ignored) {
            }
        }
        List<AgentTask> agentTasks = taskMapper.selectList(
                new LambdaQueryWrapper<AgentTask>()
                        .eq(AgentTask::getUserId, dto.getUserId())
                        .in(AgentTask::getNoticeId,noticeIds)
        );
        for (AgentTask agentTask : agentTasks) {
            if (agentTask != null){
                worker.submit(agentTask.getId());
            }
        }
        vo.setBatchNo(batchNo);
        vo.setCreated(create);
        vo.setReused(total-create);
        vo.setTotal(total);
        vo.setTaskIds(taskIds);
        return vo;
    }

    @Override
    public List<TaskVO> listTasksByUserId(Long userId) {
        List<AgentTask> agentTasks = taskMapper.selectList(
                new LambdaQueryWrapper<AgentTask>().eq(
                        AgentTask::getUserId, userId
                )
        );
        List<TaskVO> vos = new ArrayList<>();
        List<Long> noticeIds = new ArrayList<>();
        for (AgentTask task: agentTasks) {
            noticeIds.add(task.getNoticeId());
        }

        if (agentTasks.isEmpty()){
            return Collections.emptyList();
        }

        List<Notice> notices = noticeMapper.selectList(
                new LambdaQueryWrapper<Notice>()
                        .in(
                        Notice::getId, noticeIds)
        );
        Map<Long, String> collect = notices.stream().collect(Collectors.toMap(
                Notice::getId,
                n -> n.getTitle() != null ? n.getTitle() : "未知标题"
        ));
        for (AgentTask agentTask : agentTasks) {
            TaskVO convert = TaskConverter.convert(agentTask, collect);
            vos.add(convert);
        }
        return vos;
    }

    @Override
    public List<AgentStepVO> listSteps(Long taskId) {
        List<AgentStepVO> vos = new ArrayList<>();
        List<AgentStep> agentSteps = agentStepMapper.selectList(
                new LambdaQueryWrapper<AgentStep>()
                        .eq(AgentStep::getTaskId, taskId)
                        .orderByAsc(AgentStep::getSeq)
        );

        for (AgentStep step : agentSteps) {

            AgentStepVO vo = new AgentStepVO();
            vo.setCreatedAt(step.getCreatedAt());
            vo.setSeq(step.getSeq());
            vo.setThought(step.getThought());
            vo.setToolObservation(step.getToolObservation());
            vo.setRejectReason(step.getRejectReason());
            vo.setToolArgs(step.getArgsJson());
            vo.setToolName(step.getToolName());
            vo.setPhase(step.getPhase());
            vo.setLatencyMs(step.getLatencyMs());
            vos.add(vo);
        }
        return vos;
    }

    @Override
    public void confirm(Long taskId, String answer) {
        if (answer == null || answer.isBlank()){
            throw new BizException(400,"没有答案");
        }

        int i = taskMapper.wakeUp(taskId, answer, LocalDateTime.now());
        if (i == 0){
            throw new BizException(409,"没有找到未唤醒的任务");
        }
        worker.submitResume(taskId);
    }

    @Override
    public void retry(Long taskId) {
        int i = taskMapper.resetForRetry(taskId);
        if (i == 0){
            throw new BizException(409,"重置失败");
        }

        agentStepMapper.delete(
                new LambdaQueryWrapper<AgentStep>()
                        .eq(
                                AgentStep::getTaskId,taskId
                        )
        );

        worker.submit(taskId);
    }
}
