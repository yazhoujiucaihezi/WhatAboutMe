package com.box.common.constant;

import java.util.List;
import java.util.Map;

/**
 * 推理阶段/动作常量（对应 agent_step.phase 与 Decision.action）。
 */
public final class StepPhase {

    public static final String PLAN = "PLAN";
    public static final String TOOL_CALL = "TOOL_CALL";
    public static final String ASK_USER = "ASK_USER";
    public static final String FINISH = "FINISH";
    public static final String REJECT = "REJECT";

    public static final List<String> ALL = List.of(PLAN, TOOL_CALL, ASK_USER, FINISH, REJECT);

    public static final Map<String, String> LABELS = Map.of(
            PLAN, "拆解门槛条件",
            TOOL_CALL, "执行工具核验",
            ASK_USER, "等待用户补充",
            FINISH, "输出判定结论",
            REJECT, "引证校验驳回"
    );

    public static String labelOf(String phase) {
        if (phase == null) {
            return "";
        }
        return LABELS.getOrDefault(phase, phase);
    }

    private StepPhase() {
    }
}
