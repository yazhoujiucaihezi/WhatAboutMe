package com.box.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.box.agent.AgentEngine;
import com.box.common.constant.TaskStatus;
import com.box.common.exception.ErrorCode;
import com.box.config.AgentProperties;
import com.box.dto.FinalCardDTO;
import com.box.entity.AgentStep;
import com.box.entity.AgentTask;
import com.box.entity.EvalCase;
import com.box.entity.Notice;
import com.box.mapper.*;
import com.box.service.EvalService;
import com.box.vo.EvalReportVO;
import com.box.vo.EvalSampleVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class EvalServiceImpl implements EvalService {

    private static final int EVAL_CONCURRENCY = 3;

    private final EvalCaseMapper evalCaseMapper;
    private final AgentTaskMapper taskMapper;
    private final NoticeMapper noticeMapper;
    private final UserProfileMapper userProfileMapper;
    private final AgentEngine agentEngine;
    private final ObjectMapper objectMapper;
    private final AgentStepMapper stepMapper;
    private final AgentProperties agentProperties;

    private record CaseOutcome(
            EvalSampleVO sample,
            int completed,
            int quotePass,
            int tp,
            int fp,
            int fn,
            int tn,
            int steps,
            int deadlineTotal,
            int deadlineHit,
            int tokens,
            int askTriggered,
            long costMs
    ) {
    }

    @Override
    public EvalReportVO runEval() {
        List<EvalCase> evalCases = evalCaseMapper.selectList(null);
        EvalReportVO vo = new EvalReportVO();
        if (evalCases == null || evalCases.isEmpty()) {
            vo.setTotal(0);
            vo.setCompleted(0);
            vo.setTp(0);
            vo.setFp(0);
            vo.setFn(0);
            vo.setTn(0);
            vo.setAccuracy(0.0);
            vo.setFalsePositiveRate(0.0);
            vo.setFalseNegativeRate(0.0);
            vo.setDeadlineAccuracy(0.0);
            vo.setQuotePassRate(0.0);
            vo.setAvgSteps(0.0);
            vo.setAvgTokens(0.0);
            vo.setAskRate(0.0);
            vo.setAvgCostMs(0L);
            vo.setSamples(Collections.emptyList());
            return vo;
        }

        // 批量预加载通知标题，避免并发循环内 N+1 查询
        Set<Long> noticeIds = evalCases.stream()
                .filter(Objects::nonNull)
                .map(EvalCase::getNoticeId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> noticeTitleMap = noticeIds.isEmpty()
                ? Collections.emptyMap()
                : noticeMapper.selectBatchIds(noticeIds).stream()
                .collect(Collectors.toMap(Notice::getId, Notice::getTitle, (a, b) -> a));

        List<EvalCase> validCases = evalCases.stream().filter(Objects::nonNull).toList();
        ExecutorService pool = Executors.newFixedThreadPool(Math.min(EVAL_CONCURRENCY, Math.max(1, validCases.size())));
        List<CaseOutcome> outcomes;
        try {
            List<CompletableFuture<CaseOutcome>> futures = validCases.stream()
                    .map(c -> CompletableFuture.supplyAsync(() -> evalSingleCase(c, noticeTitleMap), pool))
                    .toList();
            outcomes = futures.stream().map(CompletableFuture::join).toList();
        } finally {
            pool.shutdown();
        }

        int total = outcomes.size();
        int completed = 0;
        int quotePassCount = 0;
        int tp = 0;
        int fp = 0;
        int fn = 0;
        int tn = 0;
        int steps = 0;
        int deadLineTotal = 0;
        int deadLineHit = 0;
        int totalTokens = 0;
        int askCounts = 0;
        long costMs = 0L;
        List<EvalSampleVO> samples = new ArrayList<>(total);

        for (CaseOutcome o : outcomes) {
            completed += o.completed();
            quotePassCount += o.quotePass();
            tp += o.tp();
            fp += o.fp();
            fn += o.fn();
            tn += o.tn();
            steps += o.steps();
            deadLineTotal += o.deadlineTotal();
            deadLineHit += o.deadlineHit();
            totalTokens += o.tokens();
            askCounts += o.askTriggered();
            costMs += o.costMs();
            samples.add(o.sample());
        }

        vo.setTotal(total);
        vo.setCompleted(completed);
        vo.setQuotePassRate(rate(quotePassCount, total));
        vo.setFn(fn);
        vo.setFp(fp);
        vo.setTn(tn);
        vo.setTp(tp);
        vo.setAccuracy(rate(tp + tn, tp + fp + fn + tn));
        vo.setFalsePositiveRate(rate(fp, fp + tn));
        vo.setFalseNegativeRate(rate(fn, fn + tp));
        vo.setAvgSteps(rate(steps, total));
        vo.setDeadlineAccuracy(rate(deadLineHit, deadLineTotal));
        vo.setAvgTokens(rate(totalTokens, total));
        vo.setAskRate(rate(askCounts, total));
        vo.setAvgCostMs(total == 0 ? 0L : costMs / total);
        vo.setSamples(samples);
        return vo;
    }

    private CaseOutcome evalSingleCase(EvalCase evalCase, Map<Long, String> noticeTitleMap) {
        LocalDateTime now = LocalDateTime.now();
        long start = System.currentTimeMillis();
        int deadlineTotal = evalCase.getExpectedDeadline() != null ? 1 : 0;

        AgentTask oldTask = taskMapper.selectOne(
                new LambdaQueryWrapper<AgentTask>()
                        .eq(AgentTask::getNoticeId, evalCase.getNoticeId())
                        .eq(AgentTask::getUserId, evalCase.getUserId())
        );
        if (oldTask != null) {
            stepMapper.delete(
                    new LambdaQueryWrapper<AgentStep>()
                            .eq(AgentStep::getTaskId, oldTask.getId())
            );
            taskMapper.deleteById(oldTask.getId());
        }

        AgentTask iTask = new AgentTask();
        iTask.setStatus(TaskStatus.RUNNING);
        iTask.setStepCnt(0);
        iTask.setAskCount(0);
        iTask.setQuoteRejectCnt(0);
        iTask.setModel(agentProperties.getLlmModel());
        iTask.setUserId(evalCase.getUserId());
        iTask.setNoticeId(evalCase.getNoticeId());
        iTask.setPromptVersion(agentProperties.getPromptVersion());
        iTask.setStartedAt(now);
        iTask.setHeartbeatAt(now);
        taskMapper.insert(iTask);

        EvalSampleVO sample = new EvalSampleVO();
        sample.setCaseId(evalCase.getId());
        sample.setTaskId(iTask.getId());
        sample.setNoticeId(evalCase.getNoticeId());
        sample.setNoticeTitle(noticeTitleMap.getOrDefault(evalCase.getNoticeId(), ""));
        sample.setExpectedApplicable(evalCase.getExpectedApplicable());
        sample.setExpectedDeadline(evalCase.getExpectedDeadline());

        try {
            agentEngine.runLoop(iTask.getId());
        } catch (Throwable e) {
            String msg = e.getMessage() != null ? e.getMessage() : ErrorCode.INTERNAL_ERROR;
            if (msg.length() > 500) {
                msg = msg.substring(0, 500);
            }
            taskMapper.failFromRunning(iTask.getId(), msg, LocalDateTime.now());
        }

        int completed = 0;
        int quotePass = 0;
        int tp = 0;
        int fp = 0;
        int fn = 0;
        int tn = 0;
        int stepCount = 0;
        int deadlineHit = 0;
        int tokens = 0;
        int askTriggered = 0;

        AgentTask task = taskMapper.selectById(iTask.getId());
        if (task != null) {
            tokens = (task.getCompletionTokens() == null ? 0 : task.getCompletionTokens())
                    + (task.getPromptTokens() == null ? 0 : task.getPromptTokens());
            if ((task.getAskCount() != null && task.getAskCount() > 0)
                    || TaskStatus.WAITING_CONFIRM.equals(task.getStatus())) {
                askTriggered = 1;
            }
            stepCount = Math.toIntExact(stepMapper.selectCount(
                    new LambdaQueryWrapper<AgentStep>()
                            .eq(AgentStep::getTaskId, task.getId())
            ));

            sample.setSteps(stepCount);
            sample.setStatus(task.getStatus());
            sample.setErrorMsg(task.getErrorMsg());

            if (TaskStatus.DONE.equals(task.getStatus()) && task.getCardJson() != null) {
                try {
                    FinalCardDTO card = objectMapper.readValue(task.getCardJson(), FinalCardDTO.class);
                    sample.setActualApplicable(card.getApplicable());
                    sample.setActualDeadline(card.getDeadline());
                    sample.setQuotePassed(true);

                    boolean actual = Boolean.TRUE.equals(card.getApplicable());
                    boolean expect = Boolean.TRUE.equals(evalCase.getExpectedApplicable());
                    sample.setApplicableCorrect(actual == expect);
                    if (actual == expect && expect) {
                        tp = 1;
                    } else if (actual != expect && expect) {
                        fn = 1;
                    } else if (actual == expect) {
                        tn = 1;
                    } else {
                        fp = 1;
                    }

                    if (evalCase.getExpectedDeadline() != null) {
                        boolean dlOk = card.getDeadline() != null
                                && evalCase.getExpectedDeadline().toString().equals(card.getDeadline().trim());
                        sample.setDeadlineCorrect(dlOk);
                        if (dlOk) {
                            deadlineHit = 1;
                        }
                    }

                    completed = 1;
                    quotePass = 1;
                } catch (Exception parseErr) {
                    sample.setQuotePassed(false);
                    sample.setErrorMsg("cardJson 解析失败: " + parseErr.getMessage());
                }
            } else {
                sample.setQuotePassed(false);
            }
        }

        long costMs = System.currentTimeMillis() - start;
        return new CaseOutcome(sample, completed, quotePass, tp, fp, fn, tn, stepCount, deadlineTotal, deadlineHit, tokens, askTriggered, costMs);
    }

    private double rate(int num, int den) {
        return den <= 0 ? 0.0 : (double) num / den;
    }
}
