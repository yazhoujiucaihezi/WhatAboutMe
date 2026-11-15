package com.box.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 校园通知原文，对应表 {@code notice}。
 *
 * <p><b>{@code rawText} 是引用校验的唯一比对源</b>，入库时必须原样保存：
 * 不要 trim、不要合并换行、不要把全角空格转成半角。清洗过就再也对不上了。
 * （校验时统一归一化，见 QuoteVerifier）
 *
 * <p><b>这里没有 expectedApplicable 字段，是故意的：</b>
 * 同一条通知对不同学生结论不同，真值必须带 user_id，放在 {@code eval_case} 表。
 */
@Data
@TableName("notice")
public class Notice {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 通知标题 */
    private String title;

    /** 发布部门，如 教务处 / 学生工作处 */
    private String dept;

    /** 通知完整正文（MEDIUMTEXT） */
    private String rawText;

    /** 原文链接，用于结论回溯 */
    private String sourceUrl;

    /** 发布时间 */
    private LocalDateTime publishedAt;

    /**
     * 运营维护的权威截止日，可为 null。
     * <p>与模型抽取结果不混用：评分时模型结果看 {@code screen_task.cardJson}，
     * 这个字段只用于前台展示"快到期的通知"。
     */
    private LocalDate deadline;

    /** 创建时间，由数据库默认值填充 */
    private LocalDateTime createdAt;
}
