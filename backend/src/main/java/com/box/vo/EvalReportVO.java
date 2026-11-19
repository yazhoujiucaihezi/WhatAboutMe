package com.box.vo;

import lombok.Data;

import java.util.List;

/**
 * 离线评测报告。
 *
 * <p><b>为什么用混淆矩阵而不是一个"准确率 87%"：</b>
 * 80 个样本上，单一准确率既没有统计意义，也解释不了任何问题。
 * 而"误报 3 条、漏报 5 条，漏报集中在含'优先'软条件的通知"——
 * 这种结论才叫真的做过评测，也才是能写进简历的那句话。
 *
 * <p>四个格子的业务含义（对学生来说代价完全不同）：
 * <ul>
 *   <li>TP：该申请，判为适用 —— 正确放行</li>
 *   <li>TN：不该申请，判为不适用 —— 正确拦截</li>
 *   <li><b>FP 误报</b>：不该申请却判为适用 —— 用户白忙一场</li>
 *   <li><b>FN 漏报</b>：该申请却判为不适用 —— 用户<b>错过机会</b>，代价最大</li>
 * </ul>
 * 所以这两个率要分开报，不能合成一个 F1 了事。
 */
@Data
public class EvalReportVO {

    /** 参与评测的样本总数 */
    private Integer total;

    /** 成功跑到终态的样本数（DONE + FAILED 都算"跑完"，这里只统计 DONE） */
    private Integer completed;

    /** 真阳性：标注适用，判为适用 */
    private Integer tp;

    /** 假阳性（误报）：标注不适用，判为适用 */
    private Integer fp;

    /** 假阴性（漏报）：标注适用，判为不适用。业务代价最大 */
    private Integer fn;

    /** 真阴性：标注不适用，判为不适用 */
    private Integer tn;

    /** 整体准确率 = (tp + tn) / 参与判定的样本数 */
    private Double accuracy;

    /** 误报率 = fp / (fp + tn)，即"不该打扰用户的却打扰了" */
    private Double falsePositiveRate;

    /** 漏报率 = fn / (fn + tp)，即"该通知用户的却漏了" */
    private Double falseNegativeRate;

    /** 截止日期抽取准确率，分母只算标注了日期的样本 */
    private Double deadlineAccuracy;

    /** 引用校验通过率 = 引用全部命中原文的样本数 / 评测总数 */
    private Double quotePassRate;

    /** 平均执行步数，用于判断模型是否在"该结案时结案" */
    private Double avgSteps;

    /** 平均单任务 token 消耗，算成本用 */
    private Double avgTokens;

    /** 人机协同挂起追问触发率 */
    private Double askRate;

    /** 平均单任务耗时（毫秒） */
    private Long avgCostMs;

    /** 逐条样本明细，用于人工做错误分析 */
    private List<EvalSampleVO> samples;
}
