package com.box.vo;

import lombok.Data;

import java.time.LocalDate;

/**
 * 单条评测样本的结果。
 *
 * <p><b>只报总体准确率等于没做评测。</b>
 * 面试官真正会问的是"错在哪"，所以每条样本都要能摊开看：
 * 期望是什么、模型答了什么、引用有没有过、跑了几步、失败原因是什么。
 */
@Data
public class EvalSampleVO {

    /** 评测样本 ID（eval_case.id） */
    private Long caseId;

    /** 关联的研判任务 ID，便于前端点击直接跳转到推理轨迹回放 */
    private Long taskId;

    /** 通知 ID */
    private Long noticeId;

    /** 通知标题，方便肉眼扫错误样本 */
    private String noticeTitle;

    /** 人工标注：是否适用 */
    private Boolean expectedApplicable;

    /** 模型结论：是否适用；任务失败时为 null */
    private Boolean actualApplicable;

    /** 人工标注：标准截止日期 */
    private LocalDate expectedDeadline;

    /** 模型抽取的截止日期原文，可能与标准格式不一致 */
    private String actualDeadline;

    /**
     * 适用性判定是否正确。
     * <p>单独拆出来而不是靠 expected.equals(actual) 现算，
     * 因为 actual 为 null（任务失败）要和"判成 false"区分开。
     */
    private Boolean applicableCorrect;

    /**
     * 截止日期是否命中。
     * <p>注意：只在<b>标注了日期</b>的样本上统计，
     * 否则"不适用的通知"会把日期准确率稀释成一个没有意义的数字。
     */
    private Boolean deadlineCorrect;

    /** 引用校验是否通过（每条 quote 都能在原文中逐字找到） */
    private Boolean quotePassed;

    /** 本样本实际执行步数 */
    private Integer steps;

    /** 任务终态：DONE / FAILED */
    private String status;

    /** 失败原因，成功为 null */
    private String errorMsg;
}
