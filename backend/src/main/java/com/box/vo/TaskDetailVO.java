package com.box.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 任务详情视图 = 任务概要 + 完整轨迹。
 *
 * <p>用继承而不是组合，是因为前端拿到详情后要复用列表卡片组件的所有字段，
 * 继承能让 JSON 结构保持平铺，少一层 {@code task.xxx} 嵌套。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class TaskDetailVO extends TaskVO {

    /**
     * 完整执行轨迹，按 seq 升序。
     * <p>挂起中的任务也要返回——用户需要看到"模型为什么问这个问题"，
     * 只给一句追问，用户没法回答。
     */
    private List<AgentStepVO> steps;

    /**
     * 通知原文链接。
     * <p>卡片里的引用必须能一键跳回原文核对，否则"引用"只是装饰。
     */
    private String sourceUrl;
}
