package com.box.agent;

import com.box.agent.tool.ToolRegistry;
import com.box.common.agent.ChatRequest;
import com.box.common.agent.Decision;
import com.box.common.constant.StepPhase;
import com.box.common.constant.TaskStatus;
import com.box.common.exception.ErrorCode;
import com.box.config.AgentProperties;
import com.box.entity.AgentStep;
import com.box.entity.AgentTask;
import com.box.entity.Notice;
import com.box.entity.UserProfile;
import com.box.mapper.AgentStepMapper;
import com.box.mapper.NoticeMapper;
import com.box.mapper.AgentTaskMapper;
import com.box.mapper.UserProfileMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class AgentEngine {

    private final AgentTaskMapper taskMapper;
    private final NoticeMapper noticeMapper;
    private final AgentStepMapper stepMapper;
    private final UserProfileMapper userMapper;
    private final TransactionTemplate template;
    private final LlmClient llmClient;
    private final PromptBuilder prompt;
    private final AgentProperties agentProperties;
    private final ObjectMapper objectMapper;
    private final ToolRegistry toolRegistry;
    private final QuoteVerifier quoteVerifier;

    public void runLoop(Long taskId) throws IOException {
        AgentTask task = taskMapper.selectById(taskId);
        //判空
        if (task == null){
            throw new RuntimeException("任务不存在");
        }

        //拿notice user等判空
        Notice notice = noticeMapper.selectById(task.getNoticeId());
        UserProfile user = userMapper.selectById(task.getUserId());
        if (notice == null || user == null){
            throw new RuntimeException("数据异常");
        }

        //查询历史任务
        List<AgentStep> steps = stepMapper.selectByTaskIdAsc(taskId);
        Integer currentStep = task.getStepCnt();
        if (currentStep == null){
            currentStep = 0;
        }
        currentStep+=1;
        int quoteRejectCnt = task.getQuoteRejectCnt() == null ? 0 : task.getQuoteRejectCnt();
        Map<String,Integer> toolCallCounts = new HashMap<>();

        //循环，当当前步数≥最大步数时跳出
        for (;currentStep <= agentProperties.getMaxSteps();currentStep++){
            int seq = currentStep;
            long start = System.currentTimeMillis();
            List<ChatRequest.ChatMessage> messages = prompt.build(notice, user, steps,task.getUserAnswer());

            //传messages给chat 如果为空fail
            Decision chat = llmClient.chat(messages);
            if (chat == null || chat.getPhase() == null){
                taskMapper.failFromRunning(taskId, ErrorCode.BAD_FORMAT,LocalDateTime.now());
                return;
            }
            AgentStep step = new AgentStep();
            step.setPhase(chat.getPhase());
            if (chat.getConditions()!=null) {
                step.setThought(chat.getThought() + chat.getConditions());
            }
            else {
                step.setThought(chat.getThought());
            }
            step.setTaskId(taskId);
            step.setSeq(currentStep);
            // ===== 1. TOOL_CALL：调用只读工具（带重复调用护栏：第 3 次警告纠偏，第 4 次 TOOL_REPEAT 熔断） =====
            if (chat.getAction().equals(StepPhase.TOOL_CALL)) {
                String argsJson = objectMapper.writeValueAsString(chat.getToolArgs());
                step.setArgsJson(argsJson);
                step.setToolName(chat.getToolName());

                int count = toolCallCounts.merge(chat.getToolName() + ":" + argsJson, 1, Integer::sum);
                if (count >= 4) {
                    LocalDateTime now = LocalDateTime.now();
                    step.setPhase(StepPhase.REJECT);
                    step.setRejectReason("重复调用同一工具达到 " + count + " 次，触发熔断");
                    step.setLatencyMs((int) (System.currentTimeMillis() - start));
                    template.executeWithoutResult(mj -> {
                        stepMapper.insert(step);
                        taskMapper.updateProgress(taskId, seq, now);
                        taskMapper.failFromRunning(taskId, ErrorCode.TOOL_REPEAT, now);
                    });
                    return;
                } else if (count == 3) {
                    step.setToolObservation("【系统警告】你已重复调用 " + chat.getToolName() + " 多次并拿到了完整结果，严禁再调用该工具！请立刻推进核验其他未确认条件，或直接执行 FINISH 输出 finalCard！");
                } else {
                    String execute = toolRegistry.execute(chat.getToolName(), task.getUserId(), chat.getToolArgs());
                    step.setToolObservation(execute);
                }
            }

            // ===== 2. ASK_USER：追问用户（超限熔断 AMBIGUOUS，否则挂起 WAITING_CONFIRM 并 return） =====
            if (chat.getAction().equals(StepPhase.ASK_USER)){
                task.setStatus(TaskStatus.WAITING_CONFIRM);
                task.setConfirmQuestion(chat.getQuestion());
                int i = task.getAskCount() == null ? 0 : task.getAskCount();
                if (i>= agentProperties.getMaxAskUser()){
                    step.setLatencyMs((int) (System.currentTimeMillis() - start));
                    step.setToolObservation("询问USER次数过多");
                    LocalDateTime now = LocalDateTime.now();
                    template.executeWithoutResult(
                            mj->{
                                stepMapper.insert(step);
                                        taskMapper.updateProgress(taskId,seq,now);
                                        taskMapper.failFromRunning(taskId, ErrorCode.AMBIGUOUS, now);
                            }
                    );
                    steps.add(step);
                    return;
                }
                LocalDateTime now = LocalDateTime.now();
                step.setLatencyMs((int) (System.currentTimeMillis() - start));
                step.setPhase(StepPhase.ASK_USER);
                steps.add(step);
                template.executeWithoutResult(
                        mj->{
                            stepMapper.insert(step);
                            taskMapper.updateProgress(taskId,seq,now);
                            taskMapper.suspendForConfirm(taskId,chat.getQuestion(),
                                    now.plusMinutes(agentProperties.getConfirmTimeoutMinutes()),
                                    now);
                        }
                );

                return;
            }

            // ===== 3. FINISH：序列化 finalCard -> 算耗时 -> 短事务(insert + updateProgress + finish) -> return =====
            if (chat.getAction().equals(StepPhase.FINISH)){
                LocalDateTime now = LocalDateTime.now();
                step.setLatencyMs(Math.toIntExact(System.currentTimeMillis() - start));
                steps.add(step);
                QuoteVerifier.VerifyResult verify = quoteVerifier.verify(chat.getFinalCard(), notice.getRawText());
                if (!verify.isPassed()){
                    quoteRejectCnt++;
                    if (quoteRejectCnt >= agentProperties.getMaxQuoteReject()){
                        step.setRejectReason(verify.getRejectReason());
                        step.setPhase(StepPhase.REJECT);
                        Integer finalCurrentStep = currentStep;
                        template.executeWithoutResult(
                                mj->{
                                    stepMapper.insert(step);
                                    taskMapper.incrementQuoteReject(taskId);
                                    taskMapper.updateProgress(taskId, finalCurrentStep,now);
                                    taskMapper.failFromRunning(taskId,ErrorCode.QUOTE_INVALID,now);
                                }
                        );
                        return;
                    }
                    step.setPhase(StepPhase.REJECT);
                    step.setRejectReason(verify.getRejectReason());
                    Integer finalCurrentStep1 = currentStep;
                    template.executeWithoutResult(
                            mj->{
                                stepMapper.insert(step);
                                taskMapper.incrementQuoteReject(taskId);
                                taskMapper.updateProgress(taskId, finalCurrentStep1,now);
                            }
                    );
                    continue;
                }
                String card = objectMapper.writeValueAsString(chat.getFinalCard());
                template.executeWithoutResult(
                        mj->{
                                stepMapper.insert(step);
                                taskMapper.updateProgress(taskId,seq,LocalDateTime.now());
                            taskMapper.finish(taskId,card,now);
                        }
                );
                return;
            }

            // ===== 4. 非法 phase 拦截：既不是 PLAN 也不是 TOOL_CALL -> failFromRunning(BAD_FORMAT) -> return =====
            if (!chat.getAction().equals(StepPhase.TOOL_CALL) && !chat.getAction().equals(StepPhase.PLAN)){
                taskMapper.failFromRunning(taskId,ErrorCode.BAD_FORMAT,LocalDateTime.now());
                return;
            }

            // ===== 5. PLAN / TOOL_CALL 公共收尾：算耗时 -> 短事务(insert + updateProgress) -> steps.add(step) =====
            step.setLatencyMs(Math.toIntExact(System.currentTimeMillis() - start));
            template.executeWithoutResult(
                    mj->{
                        stepMapper.insert(step);
                        taskMapper.updateProgress(taskId,seq,LocalDateTime.now());
                        steps.add(step);
                    }
            );
        }

        // ===== 6. 循环外：步数超限兜底 -> failFromRunning(STEP_LIMIT) =====
        taskMapper.failFromRunning(taskId,ErrorCode.STEP_LIMIT,LocalDateTime.now());
    }
}
