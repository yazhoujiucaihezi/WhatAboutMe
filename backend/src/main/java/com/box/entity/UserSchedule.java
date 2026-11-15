package com.box.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 学生个人日程，对应表 {@code user_schedule}。
 *
 * <p><b>这张表存在的唯一意义</b>：让"要不要查日程"成为 Agent 的一个真实决策。
 * 通知里提到"线下宣讲 11 月 20 日 14:00"时，模型才会想到调
 * {@code check_schedule_conflict}；不提就不查。没有这张表，"工具自主选择"就是演戏。
 *
 * <p><b>两种语义必须分开处理：</b>
 * <ul>
 *   <li>{@code specificDate != null}：一次性事件，按具体日期比；</li>
 *   <li>{@code specificDate == null}：按 {@code weekday} 每周重复。</li>
 * </ul>
 * 把"11 月 20 日的宣讲"当成"每周三的课"去比，是这类项目最常见的错误。
 */
@Data
@TableName("user_schedule")
public class UserSchedule {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 关联 user_profile.id */
    private Long userId;

    /** 一次性事件的具体日期；为 null 表示按 weekday 每周重复 */
    private LocalDate specificDate;

    /** 星期几 1-7；specificDate 非空时本字段可为 null */
    private Integer weekday;

    /** 开始时间，如 14:00 */
    private LocalTime startTime;

    /** 结束时间，约定必须大于 startTime */
    private LocalTime endTime;

    /** 事件类型：COURSE 课程 / EXAM 考试 / ACTIVITY 活动 / OTHER 其他 */
    private String eventType;

    /** 事项说明，如"操作系统实验课" */
    private String note;

    /** 创建时间，由数据库默认值填充 */
    private LocalDateTime createdAt;
}
