package com.box.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 离线评测样本（人工标注真值），对应表 {@code eval_case}。
 *
 * <p>与业务表 {@code notice} 解耦的原因：
 * <ol>
 *   <li>适用性真值必须带 {@code userId}——同一条通知对不同学生结论不同；</li>
 *   <li>业务表不该出现测试字段，否则上线前还得 ALTER 掉；</li>
 *   <li>{@code (noticeId, userId)} 唯一键保证 80 个样本（40 通知 × 2 档案）不漏不重。</li>
 * </ol>
 */
@Data
@TableName("eval_case")
public class EvalCase {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 关联 notice.id */
    private Long noticeId;

    /** 关联 user_profile.id */
    private Long userId;

    /** 【人工标注】是否适用：true 适用 false 不适用 */
    private Boolean expectedApplicable;

    /**
     * 【人工标注】标准截止日期。
     * <p>与适用性解耦：即使这条通知不适用，也要标日期，
     * 否则"日期抽取准确率"会被适用性判断错误污染。
     */
    private LocalDate expectedDeadline;

    /**
     * 标注理由，如"命中软条件'优先'，不构成不适用"。
     * <p>做错误分析时必看——只报一个准确率数字是没有说服力的。
     */
    private String labelNote;

    /** 创建时间，由数据库默认值填充 */
    private LocalDateTime createdAt;
}
