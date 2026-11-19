package com.box.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.box.agent.AgentWorker;
import com.box.common.constant.StepPhase;
import com.box.common.constant.TaskStatus;
import com.box.common.exception.BizException;
import com.box.converter.TaskConverter;
import com.box.dto.BatchTaskCreateDTO;
import com.box.entity.AgentStep;
import com.box.entity.Notice;
import com.box.entity.ScreenTask;
import com.box.mapper.AgentStepMapper;
import com.box.mapper.NoticeMapper;
import com.box.mapper.ScreenTaskMapper;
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

    private final ScreenTaskMapper taskMapper;
    private final NoticeMapper noticeMapper;
    private final AgentWorker worker;
    private final AgentStepMapper agentStepMapper;

    @Override
    public BatchCreateVO batchCreateTasks(BatchTaskCreateDTO dto) {
        BatchCreateVO vo = new BatchCreateVO();
        String batchNo = dto.getUserId() + "-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 4);
        LinkedHashSet<Long> noticeIds = new LinkedHashSet<>(dto.getNoticeIds());
        List<Notice> notices = noticeMapper.selectList(new LambdaQueryWrapper<Notice>()
                .in(Notice::getId, noticeIds)
                .orderByAsc(Notice::getId));
        int created = 0;
        List<Long> done = new ArrayList<>();
        for (Notice notice : notices) {
            ScreenTask task = new ScreenTask();
            task.setUserId(dto.getUserId());
            task.setNoticeId(notice.getId());
            task.setBatchNo(batchNo);
            task.setStatus(TaskStatus.PENDING);
            try {
                taskMapper.insert(task);
                created++;
            } catch (DuplicateKeyException e) {
                // 已存在，走后面的统一回查补投
            }
        }
        List<ScreenTask> tasks = taskMapper.selectList(new LambdaQueryWrapper<ScreenTask>()
                .eq(ScreenTask::getUserId, dto.getUserId())
                .in(ScreenTask::getNoticeId, noticeIds)
                .orderByAsc(ScreenTask::getId));

        // 统一在查库后单次投递：只投 PENDING，避免并发重复抢占
        for (ScreenTask t : tasks) {
            if (TaskStatus.PENDING.equals(t.getStatus())) {
                worker.submit(t.getId());
            }
        }

        vo.setTotal(noticeIds.size());
        vo.setCreated(created);
        vo.setReused(tasks.size() - created);
        vo.setTaskIds(tasks.stream().map(ScreenTask::getId).toList());
        vo.setBatchNo(batchNo);
        return vo;
    }

    @Override
    public List<TaskVO> listTasksByUserId(Long userId) {
        LinkedHashSet<Long> noticeIds = new LinkedHashSet<>();
        List<ScreenTask> tasks = taskMapper.selectList(
                new LambdaQueryWrapper<ScreenTask>()
                        .eq(ScreenTask::getUserId, userId)
                        .orderByAsc(ScreenTask::getId)
        );
        if (tasks.isEmpty()){
            return Collections.emptyList();
        }
        for (ScreenTask task : tasks) {
            noticeIds.add(task.getNoticeId());
        }
        List<Notice> notices = noticeMapper.selectList(new LambdaQueryWrapper<Notice>()
                .in(Notice::getId, noticeIds)
                .orderByAsc(Notice::getId));
        Map<Long, String> noticeTitleMap = notices.stream().collect(Collectors.toMap(Notice::getId, notice -> notice.getTitle() != null ? notice.getTitle() : "未知标题"));
        List<TaskVO> convertedTasks = new ArrayList<>();
        for (ScreenTask task : tasks) {
            convertedTasks.add(TaskConverter.convert(task, noticeTitleMap));
        }
        return convertedTasks;
    }

    @Override
    public List<AgentStepVO> listSteps(Long taskId) {
        List<AgentStep> agentSteps = agentStepMapper.selectByTaskIdAsc(taskId);
        List<AgentStepVO> vos = new ArrayList<>();
        for (AgentStep agentStep : agentSteps) {
            AgentStepVO vo = new AgentStepVO();
            vo.setSeq(agentStep.getSeq());
            vo.setPhase(agentStep.getPhase());
            vo.setThought(agentStep.getThought());
            vo.setToolName(agentStep.getToolName());
            vo.setPhaseText(StepPhase.LABELS.get(agentStep.getPhase()) != null ? StepPhase.LABELS.get(agentStep.getPhase()) : "运行中");
            vo.setToolArgs(agentStep.getArgsJson() != null ? agentStep.getArgsJson() : "");
            vo.setObservation(agentStep.getObservation());
            vo.setLatencyMs(agentStep.getLatencyMs());
            vo.setCreatedAt(agentStep.getCreatedAt());
            vos.add(vo);
        }
        return vos;
    }

    @Override
    public void confirm(Long taskId, String answer) {
        int i = taskMapper.wakeUp(taskId, answer, LocalDateTime.now());
        if (i == 0){
            throw new BizException(409, "任务确认失败");
        }
        worker.submitResume(taskId);
    }

    @Override
    public void retry(Long taskId) {
        // 顺序不能反：先删轨迹，再重置状态，最后投递；否则新线程会读到旧的 agent_step
        agentStepMapper.delete(new LambdaQueryWrapper<AgentStep>().eq(AgentStep::getTaskId, taskId));
        taskMapper.resetForRetry(taskId);
        worker.submit(taskId);
    }
}
