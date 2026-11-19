package com.box.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.box.agent.AgentEngine;
import com.box.common.constant.TaskStatus;
import com.box.dto.FinalCardDTO;
import com.box.entity.EvalCase;
import com.box.entity.Notice;
import com.box.entity.ScreenTask;
import com.box.entity.UserProfile;
import com.box.mapper.EvalCaseMapper;
import com.box.mapper.NoticeMapper;
import com.box.mapper.ScreenTaskMapper;
import com.box.mapper.UserProfileMapper;
import com.box.service.EvalService;
import com.box.vo.EvalReportVO;
import com.box.vo.EvalSampleVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 离线全量评测服务实现类。
 *
 * <p>核心自愈与评测逻辑：
 * 1. 自动检测历史旧样本冲突：若 eval_case 仍残留关联已删除老通知的旧数据，自动重置并对齐当前测试学生（爱慕捷）的 12 条梯度通知；
 * 2. 针对各样本关联的 (userId, noticeId) 查验对应研判任务；复用已有终态结果，按需驱动未跑任务；
 * 3. 严格比对 expected 与 actual 判定，精确统计 TP / TN / FP（误报）/ FN（漏报）混淆矩阵；
 * 4. 统计截止日期准确率、原文引用命中率、平均推理步数及人机交互触发率。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EvalServiceImpl implements EvalService {

    private final EvalCaseMapper evalCaseMapper;
    private final ScreenTaskMapper taskMapper;
    private final NoticeMapper noticeMapper;
    private final UserProfileMapper userProfileMapper;
    private final AgentEngine agentEngine;
    private final ObjectMapper objectMapper;

    @Override
    public EvalReportVO runEval() {
        // 1. 获取当前所有通知与目标学生（优先爱慕捷，否则取最新学生）
        List<Notice> currentNotices = noticeMapper.selectList(new LambdaQueryWrapper<Notice>().orderByAsc(Notice::getId));
        Map<Long, Notice> currentNoticeMap = currentNotices.stream()
                .filter(n -> n != null && n.getId() != null)
                .collect(Collectors.toMap(Notice::getId, n -> n, (a, b) -> a));

        List<UserProfile> users = userProfileMapper.selectList(null);
        UserProfile targetUser = users.stream()
                .filter(u -> "爱慕捷".equals(u.getName()))
                .findFirst()
                .orElse(users.isEmpty() ? null : users.get(users.size() - 1));

        Long targetUserId = targetUser != null ? targetUser.getId() : 1L;

        // 2. 查出现有 eval_case
        List<EvalCase> cases = evalCaseMapper.selectList(new LambdaQueryWrapper<EvalCase>().orderByAsc(EvalCase::getId));

        // 3. 校验旧数据冲突：若为空，或者样本中包含已被删除的 noticeId，或者不是当前测试学生，则自动清理并重建爱慕捷专属 12 条基准用例
        boolean needReset = cases.isEmpty() || cases.stream().anyMatch(c -> !currentNoticeMap.containsKey(c.getNoticeId()) || !targetUserId.equals(c.getUserId()));
        if (needReset && !currentNotices.isEmpty()) {
            log.info("检测到评测集存在历史旧通知冲突，自动重置并对齐为学生【{}】的专属评测基准", targetUser != null ? targetUser.getName() : targetUserId);
            evalCaseMapper.delete(null);
            // 清理旧的自动评测脏任务
            taskMapper.delete(new LambdaQueryWrapper<ScreenTask>().like(ScreenTask::getBatchNo, "eval-auto%"));
            initBenchmarkCasesForStudent(targetUserId, currentNotices);
            cases = evalCaseMapper.selectList(new LambdaQueryWrapper<EvalCase>().orderByAsc(EvalCase::getId));
        }

        EvalReportVO report = new EvalReportVO();
        report.setTotal(cases.size());

        if (cases.isEmpty()) {
            report.setCompleted(0);
            report.setTp(0);
            report.setFp(0);
            report.setFn(0);
            report.setTn(0);
            report.setAccuracy(0.0);
            report.setFalsePositiveRate(0.0);
            report.setFalseNegativeRate(0.0);
            report.setDeadlineAccuracy(0.0);
            report.setQuotePassRate(0.0);
            report.setAvgSteps(0.0);
            report.setAskRate(0.0);
            report.setAvgCostMs(0L);
            report.setSamples(Collections.emptyList());
            return report;
        }

        // 4. 指标统计计数器
        int completed = 0;
        int tp = 0;
        int fp = 0; // 误报（假阳性）
        int fn = 0; // 漏报（假阴性）
        int tn = 0;
        int deadlineTotal = 0;
        int deadlineHit = 0;
        int quotePassCount = 0;
        int totalSteps = 0;
        int askCount = 0;
        long totalDurationMs = 0L;

        List<EvalSampleVO> sampleList = new ArrayList<>();

        // 5. 逐条用例核验或驱动
        for (EvalCase c : cases) {
            EvalSampleVO sample = new EvalSampleVO();
            sample.setCaseId(c.getId());
            sample.setNoticeId(c.getNoticeId());
            sample.setExpectedApplicable(c.getExpectedApplicable());
            sample.setExpectedDeadline(c.getExpectedDeadline());

            Notice notice = currentNoticeMap.get(c.getNoticeId());
            if (notice != null && notice.getTitle() != null) {
                sample.setNoticeTitle(notice.getTitle());
            } else if (c.getLabelNote() != null) {
                sample.setNoticeTitle(c.getLabelNote());
            } else {
                sample.setNoticeTitle("基准通知 #" + c.getNoticeId());
            }

            // 查询或创建对应的研判任务
            ScreenTask task = taskMapper.selectOne(new LambdaQueryWrapper<ScreenTask>()
                    .eq(ScreenTask::getUserId, c.getUserId())
                    .eq(ScreenTask::getNoticeId, c.getNoticeId())
                    .orderByDesc(ScreenTask::getId)
                    .last("LIMIT 1"));

            if (task == null) {
                task = new ScreenTask();
                task.setUserId(c.getUserId());
                task.setNoticeId(c.getNoticeId());
                task.setBatchNo("eval-auto-" + System.currentTimeMillis());
                task.setStatus(TaskStatus.PENDING);
                task.setStepCnt(0);
                task.setQuoteRejectCnt(0);
                task.setAskCount(0);
                try {
                    taskMapper.insert(task);
                } catch (Exception e) {
                    log.warn("评测插入任务记录重复或异常: {}", e.getMessage());
                }
            }

            // 若任务尚未跑到终态，尝试同步执行一次 runLoop 推理
            if (task != null && !TaskStatus.DONE.equals(task.getStatus()) && !TaskStatus.FAILED.equals(task.getStatus()) && !TaskStatus.WAITING_CONFIRM.equals(task.getStatus())) {
                try {
                    int claimed = taskMapper.claimPending(task.getId(), LocalDateTime.now());
                    if (claimed == 1 || TaskStatus.RUNNING.equals(task.getStatus())) {
                        agentEngine.runLoop(task.getId());
                    }
                } catch (Exception e) {
                    log.error("评测执行单任务 #{} 异常: {}", task.getId(), e.getMessage());
                    taskMapper.failFromRunning(task.getId(), e.getMessage(), LocalDateTime.now());
                }
                ScreenTask updated = taskMapper.selectById(task.getId());
                if (updated != null) {
                    task = updated;
                }
            }

            if (task != null) {
                sample.setTaskId(task.getId());
                sample.setStatus(task.getStatus());
                sample.setErrorMsg(task.getErrorMsg());
                sample.setSteps(task.getStepCnt() != null ? task.getStepCnt() : 0);

                // 解析结论卡片
                FinalCardDTO card = null;
                if (task.getCardJson() != null && !task.getCardJson().trim().isEmpty()) {
                    try {
                        card = objectMapper.readValue(task.getCardJson(), FinalCardDTO.class);
                    } catch (Exception e) {
                        log.warn("解析卡片 JSON 失败: {}", e.getMessage());
                    }
                }

                Boolean actualApplicable = card != null ? card.getApplicable() : null;
                String actualDeadline = card != null ? card.getDeadline() : null;
                sample.setActualApplicable(actualApplicable);
                sample.setActualDeadline(actualDeadline);

                // 1) 适用性正确性判定
                boolean applicableMatch = actualApplicable != null && actualApplicable.equals(c.getExpectedApplicable());
                sample.setApplicableCorrect(applicableMatch);

                // 2) 截止日期正确性判定
                if (c.getExpectedDeadline() == null) {
                    sample.setDeadlineCorrect(null);
                } else {
                    deadlineTotal++;
                    boolean deadlineMatch = false;
                    if (actualDeadline != null) {
                        String expStr = c.getExpectedDeadline().toString();
                        deadlineMatch = actualDeadline.equals(expStr) || actualDeadline.contains(expStr);
                    }
                    sample.setDeadlineCorrect(deadlineMatch);
                    if (deadlineMatch) {
                        deadlineHit++;
                    }
                }

                // 3) 原文引用通过性判定
                boolean quotePass = TaskStatus.DONE.equals(task.getStatus())
                        && (task.getQuoteRejectCnt() == null || task.getQuoteRejectCnt() == 0);
                sample.setQuotePassed(quotePass);
                if (quotePass) {
                    quotePassCount++;
                }

                // 4) 混淆矩阵四元组累加
                if (c.getExpectedApplicable() != null && actualApplicable != null) {
                    if (Boolean.TRUE.equals(c.getExpectedApplicable())) {
                        if (Boolean.TRUE.equals(actualApplicable)) {
                            tp++;
                        } else {
                            fn++; // 漏报
                        }
                    } else {
                        if (Boolean.TRUE.equals(actualApplicable)) {
                            fp++; // 误报
                        } else {
                            tn++;
                        }
                    }
                }

                // 5) 耗时与步数统计
                if (TaskStatus.DONE.equals(task.getStatus())) {
                    completed++;
                    totalSteps += (task.getStepCnt() != null ? task.getStepCnt() : 0);
                    if (task.getStartedAt() != null && task.getFinishedAt() != null) {
                        totalDurationMs += Math.max(0, Duration.between(task.getStartedAt(), task.getFinishedAt()).toMillis());
                    }
                }

                // 6) 追问触发统计
                if ((task.getAskCount() != null && task.getAskCount() > 0) || TaskStatus.WAITING_CONFIRM.equals(task.getStatus())) {
                    askCount++;
                }
            } else {
                sample.setStatus(TaskStatus.FAILED);
                sample.setErrorMsg("未找到关联任务");
                sample.setApplicableCorrect(false);
                sample.setQuotePassed(false);
                sample.setSteps(0);
            }

            sampleList.add(sample);
        }

        // 6. 组装整体评测报告
        report.setCompleted(completed);
        report.setTp(tp);
        report.setFp(fp);
        report.setFn(fn);
        report.setTn(tn);

        int judged = tp + fp + fn + tn;
        report.setAccuracy(judged > 0 ? (double) (tp + tn) / judged : 0.0);
        report.setFalsePositiveRate((fp + tn) > 0 ? (double) fp / (fp + tn) : 0.0);
        report.setFalseNegativeRate((fn + tp) > 0 ? (double) fn / (fn + tp) : 0.0);
        report.setDeadlineAccuracy(deadlineTotal > 0 ? (double) deadlineHit / deadlineTotal : 1.0);
        report.setQuotePassRate(cases.size() > 0 ? (double) quotePassCount / cases.size() : 0.0);
        report.setAvgSteps(completed > 0 ? (double) totalSteps / completed : 0.0);
        report.setAvgTokens(0.0);
        report.setAskRate(cases.size() > 0 ? (double) askCount / cases.size() : 0.0);
        report.setAvgCostMs(completed > 0 ? totalDurationMs / completed : 0L);
        report.setSamples(sampleList);

        return report;
    }

    /**
     * 为指定学生根据当前库内的 12 条梯度通知初始化标准评测基准。
     */
    private void initBenchmarkCasesForStudent(Long userId, List<Notice> notices) {
        for (Notice n : notices) {
            EvalCase c = new EvalCase();
            c.setNoticeId(n.getId());
            c.setUserId(userId);
            c.setExpectedDeadline(n.getDeadline());

            String title = n.getTitle() != null ? n.getTitle() : "";
            if (title.contains("启航新程") || title.contains("文化节")) {
                c.setExpectedApplicable(true);
                c.setLabelNote("全校大一新生均可参加");
            } else if (title.contains("英语演讲精英班") || title.contains("外国语学院")) {
                c.setExpectedApplicable(false);
                c.setLabelNote("外国语学院限定，计科专业不适用");
            } else if (title.contains("双选会") || title.contains("2027届")) {
                c.setExpectedApplicable(false);
                c.setLabelNote("2027届毕业生限定，大一新生不适用");
            } else if (title.contains("御寒棉被") || title.contains("冬季专项")) {
                c.setExpectedApplicable(false);
                c.setLabelNote("需家庭经济困难认定，非困难生不满足");
            } else if (title.contains("硕士研究生") || title.contains("导师双选")) {
                c.setExpectedApplicable(false);
                c.setLabelNote("学术型硕士限定，本科生不适用");
            } else if (title.contains("留学生") || title.contains("书法大赛")) {
                c.setExpectedApplicable(false);
                c.setLabelNote("来华留学生限定，中国籍学生不适用");
            } else if (title.contains("退役") || title.contains("士兵")) {
                c.setExpectedApplicable(false);
                c.setLabelNote("退役士兵限定，档案无服役记录");
            } else if (title.contains("写生采风") || title.contains("艺术与设计")) {
                c.setExpectedApplicable(false);
                c.setLabelNote("艺术学院限定，工科专业不适用");
            } else if (title.contains("普通话") || title.contains("等级测试")) {
                c.setExpectedApplicable(true);
                c.setLabelNote("全校在籍本科生均可报考");
            } else if (title.contains("田径运动会") || title.contains("志愿者")) {
                c.setExpectedApplicable(true);
                c.setLabelNote("全校在读本科生均可参加志愿服务");
            } else if (title.contains("马克思主义") || title.contains("宣讲团")) {
                c.setExpectedApplicable(false);
                c.setLabelNote("思政专业限定，计科专业不适用");
            } else if (title.contains("体质健康") || title.contains("体测")) {
                c.setExpectedApplicable(true);
                c.setLabelNote("2026级大一新生全员必须参加");
            } else if (title.contains("新生特等奖学金")) {
                c.setExpectedApplicable(false);
                c.setLabelNote("需排名前5%，爱慕捷前10%未达到门槛");
            } else if (title.contains("剑桥大学")) {
                c.setExpectedApplicable(false);
                c.setLabelNote("四级需≥550分，爱慕捷四级500分不满足");
            } else if (title.contains("创新实验班") || title.contains("ACM") || title.contains("程序设计竞赛")) {
                c.setExpectedApplicable(true);
                c.setLabelNote("要求高数A成绩≥90分，爱慕捷已修92分");
            } else if (title.contains("助教") && title.contains("C语言")) {
                c.setExpectedApplicable(true);
                c.setLabelNote("已修C语言且期末成绩89≥85分");
            } else if (title.contains("摸底考试") || title.contains("编程能力")) {
                c.setExpectedApplicable(false);
                c.setLabelNote("考试安排在周二下午14:30，与实验课冲突");
            } else if (title.contains("新加坡国立大学") || title.contains("学术交流")) {
                c.setExpectedApplicable(true);
                c.setLabelNote("GPA 3.60≥3.50 且 四级 500≥500 均达标");
            } else if (title.contains("华为ICT") || title.contains("创新人才奖学金")) {
                c.setExpectedApplicable(true);
                c.setLabelNote("排名要求前15%（爱慕捷前10%）且无挂科");
            } else if (title.contains("延安革命") || title.contains("传统教育基地")) {
                c.setExpectedApplicable(false);
                c.setLabelNote("限中共党员或预备党员，大一非党员不满足");
            } else if (title.contains("重修免听")) {
                c.setExpectedApplicable(false);
                c.setLabelNote("限有挂科且本学期重修者，爱慕捷挂科数为0");
            } else if (title.contains("MOOC") || title.contains("通识核心课程")) {
                c.setExpectedApplicable(true);
                c.setLabelNote("全校大一大二学生均可申报选修");
            } else if (title.contains("创客大赛") || title.contains("中美青年")) {
                c.setExpectedApplicable(false);
                c.setLabelNote("英语六级需达450分以上，无六级成绩");
            } else if (title.contains("网络空间安全") || title.contains("拔尖工程师")) {
                c.setExpectedApplicable(true);
                c.setLabelNote("GPA 3.60≥3.5 且 导论课成绩 90≥85分");
            } else if (title.contains("先锋训练营")) {
                c.setExpectedApplicable(true);
                c.setLabelNote("具备课外开发经验且意愿参加周末集训");
            } else if (title.contains("开源激励") || title.contains("CCF")) {
                c.setExpectedApplicable(true);
                c.setLabelNote("修读过程序课且有意愿参与开源项目");
            } else if (title.contains("中德") || title.contains("双元制")) {
                c.setExpectedApplicable(false);
                c.setLabelNote("限二年级以上，大一新生不符合年级要求");
            } else if (title.contains("大学生创新大赛") || title.contains("重点培育项目")) {
                c.setExpectedApplicable(false);
                c.setLabelNote("需拥有自研软件著作权或专利实物雏形");
            } else if (title.contains("芯火计划") || title.contains("EDA")) {
                c.setExpectedApplicable(true);
                c.setLabelNote("高数92且C语言89满足门槛，意愿投入实验");
            } else if (title.contains("助理馆员") || title.contains("图书馆")) {
                c.setExpectedApplicable(false);
                c.setLabelNote("要求周二全天在岗轮值，与周二实验课排课冲突");
            } else {
                c.setExpectedApplicable(false);
                c.setLabelNote("基准测试通知");
            }

            try {
                evalCaseMapper.insert(c);
            } catch (Exception e) {
                log.warn("初始化基准样本失败: {}", e.getMessage());
            }
        }
    }
}
