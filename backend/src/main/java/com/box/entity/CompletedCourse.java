package com.box.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 学生已修课程，对应表 {@code completed_course}。
 *
 * <p>用途：核验"已修过可免修""需先修某门课""是否修过数据结构"这类条件。
 * <p>由 Agent 通过 {@code query_completed_courses} 工具<b>按需</b>查询，
 * 不要一次性全部塞进 prompt —— 否则就退化成固定流水线了。
 */
@Data
@TableName("completed_course")
public class CompletedCourse {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 关联 user_profile.id */
    private Long userId;

    /** 课程名称 */
    private String courseName;

    /** 课程性质：REQUIRED 必修 / ELECTIVE 选修 / GENERAL 通识 */
    private String courseType;

    /** 学分 */
    private BigDecimal credits;

    /** 百分制成绩；等级制课程（优秀/良好）为 null */
    private BigDecimal score;

    /**
     * 是否通过。
     * <p>等级制课程没有分数，判定"是否挂科"必须看这个字段，不能靠 score 是否为 null。
     */
    private Boolean isPass;

    /** 修读学期，如 2025-2026-1 */
    private String term;

    /** 创建时间，由数据库默认值填充 */
    private LocalDateTime createdAt;
}
