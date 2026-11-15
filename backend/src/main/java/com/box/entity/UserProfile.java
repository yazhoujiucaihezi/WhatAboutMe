package com.box.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 学生基础档案，对应表 {@code user_profile}。
 *
 * <p><b>两个刻意的"不落库"设计，改动前务必看完：</b>
 * <ol>
 *   <li><b>年级不存</b>：只用 {@code enrollYear} + 当前学年在代码里换算成"大二"。
 *       存死年级的下场是每年 9 月全库数据变脏，且历史任务无法回放。</li>
 *   <li><b>是否挂科不存</b>：由 {@code completed_course} 中 {@code isPass = false} 的记录计算。
 *       两处都存一定会打架，单一事实来源优先。</li>
 * </ol>
 */
@Data
@TableName("user_profile")
public class UserProfile {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 学号，业务唯一标识（uk_user_code） */
    private String userCode;

    /** 姓名，仅用于展示，不参与任何资格判定 */
    private String name;

    /** 入学年份，如 2024 表示 2024 级 */
    private Integer enrollYear;

    /** 学院 */
    private String college;

    /** 专业名称 */
    private String major;

    /** 平均绩点，满分 5.00 */
    private BigDecimal gpa;

    /** 专业排名百分比：前 10% 存 10，前 30% 存 30 */
    private Integer gpaRankPct;

    /** 是否已通过家庭经济困难认定：true 是 false 否 */
    private Boolean isNeedy;

    /** 四级成绩，未考为 null */
    private Integer cet4Score;

    /** 六级成绩，未考为 null */
    private Integer cet6Score;

    /** 创建时间，由数据库默认值填充，插入时留 null */
    private LocalDateTime createdAt;

    /** 更新时间，由数据库 ON UPDATE 维护，插入时留 null */
    private LocalDateTime updatedAt;
}
