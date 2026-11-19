package com.box.agent;

import com.box.common.agent.Decision;
import com.box.common.exception.ErrorCode;
import com.box.config.AgentProperties;
import com.box.entity.AgentStep;
import com.box.entity.Notice;
import com.box.entity.ScreenTask;
import com.box.mapper.AgentStepMapper;
import com.box.mapper.NoticeMapper;
import com.box.mapper.ScreenTaskMapper;
import com.box.mapper.UserProfileMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

@Component
@RequiredArgsConstructor
public class AgentEngine {

    private final ScreenTaskMapper taskMapper;
    private final NoticeMapper noticeMapper;
    private final AgentStepMapper stepMapper;
    private final UserProfileMapper userMapper;
    private final TransactionTemplate template;
    private final LlmClient llmClient;
    private final PromptBuilder prompt;
    private final StringRedisTemplate redisTemplate;
    private final AgentProperties agentProperties;
    private final ObjectMapper objectMapper;
    private final ToolRegistry toolRegistry;
    private final QuoteVerifier quoteVerifier;

    public void runLoop(Long taskId) throws IOException, InterruptedException {
        ScreenTask task = taskMapper.selectById(taskId);
        Notice notice = noticeMapper.selectById(task.getNoticeId());

        // 续跑从已完成的步数接着走；seq 从 1 起，和 step_cnt 语义一致
        int stepCnt = task.getStepCnt() == null ? 0 : task.getStepCnt();
        int reject = task.getQuoteRejectCnt() == null ? 0 : task.getQuoteRejectCnt();
        boolean settled = false;

        redisTemplate.expire(taskId + ":stepCnt", 30L, TimeUnit.MINUTES);

        for (; stepCnt < agentProperties.getMaxSteps(); stepCnt++) {
            int seq = stepCnt + 1;
            long startTime = System.currentTimeMillis();
            redisTemplate.opsForValue().increment(taskId + ":stepCnt", 1L);

            Decision decision = llmClient.chat(prompt.build(notice,
                    userMapper.selectById(task.getUserId()), stepMapper.selectByTaskIdAsc(taskId), task.getUserAnswer()));

            AgentStep step = new AgentStep();
            step.setCreatedAt(LocalDateTime.now());
            step.setTaskId(taskId);
            step.setSeq(seq);
            step.setPhase(decision.getPhase());
            step.setThought(decision.getThought());
            step.setToolName(decision.getToolName());
            step.setArgsJson(objectMapper.writeValueAsString(decision.getToolArgs()));

            // 只有工具轮才有 observation；PLAN / FINISH / ASK_USER 留空，别写假数据污染回放
            if ("TOOL_CALL".equals(decision.getPhase())) {
                step.setObservation(toolRegistry.execute(decision.getToolName(), task.getUserId(), decision.getToolArgs()));
            }
            step.setLatencyMs((int) (System.currentTimeMillis() - startTime));

            // 短事务：插轨迹 + 更新 step_cnt 与心跳，两者必须同生共死
            template.executeWithoutResult(status -> {
                stepMapper.insert(step);
                taskMapper.updateProgress(taskId, seq, LocalDateTime.now());
            });

            if ("FINISH".equals(decision.getPhase())) {
                String cardJson = objectMapper.writeValueAsString(decision.getFinalCard());
                QuoteVerifier.VerifyResult verify = quoteVerifier.verify(decision.getFinalCard(), notice.getRawText());

                if (verify.isPassed()) {
                    // 不能用 updateById：内存里的 task 还带着旧的 step_cnt，会把进度写回 0
                    taskMapper.finish(taskId, cardJson, LocalDateTime.now());
                    settled = true;
                    break;
                }

                reject++;
                if (reject > agentProperties.getMaxQuoteReject()) {
                    taskMapper.failFromRunning(taskId, ErrorCode.QUOTE_INVALID, LocalDateTime.now());
                    settled = true;
                    break;
                }

                // 打回：这一步标成 REJECT，计数写回库，下一轮让模型重写引用
                step.setPhase("REJECT");
                step.setObservation(verify.getRejectReason());
                stepMapper.updateById(step);

                ScreenTask countOnly = new ScreenTask();
                countOnly.setId(taskId);
                countOnly.setQuoteRejectCnt(reject);
                taskMapper.updateById(countOnly);
                continue;
            }

            if ("ASK_USER".equals(decision.getPhase())) {
                int asked = task.getAskCount() == null ? 0 : task.getAskCount();
                if (asked >= agentProperties.getMaxAskUser()) {
                    // 已问过一次还判不了，再问只会把上一次的答案覆盖掉
                    taskMapper.failFromRunning(taskId, ErrorCode.AMBIGUOUS, LocalDateTime.now());
                } else {
                    LocalDateTime now = LocalDateTime.now();
                    taskMapper.suspendForConfirm(taskId, decision.getQuestion(),
                            now.plusMinutes(agentProperties.getConfirmTimeoutMinutes()), now);
                }
                settled = true;
                break;
            }
        }

        // 步数跑满仍没结论：必须落 FAILED，否则任务永远停在 RUNNING
        if (!settled) {
            taskMapper.failFromRunning(taskId, ErrorCode.STEP_LIMIT, LocalDateTime.now());
        }
    }
}
