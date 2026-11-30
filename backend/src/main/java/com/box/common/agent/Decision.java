package com.box.common.agent;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * 大模型单步决策输出协议对象。
 * 
 * 对应模型返回的 JSON 结构：
 * {
 *   "thought": "思考过程...",
 *   "action": "PLAN | TOOL_CALL | ASK_USER | FINISH",
 *   "conditions": [
 *     {"text": "大三或大四学生", "type": "HARD", "status": "SATISFIED"}
 *   ],
 *   "toolName": "get_student_profile",
 *   "toolArgs": {"userId": 1},
 *   "question": "请问你的四级成绩是多少？",
 *   "finalCard": {
 *     "applicable": true,
 *     "reason": "研判理由...",
 *     "materials": ["申请表", "成绩单"],
 *     "evidenceQuotes": ["原文依据1..."],
 *     "deadline": "2026-11-20"
 *   }
 * }
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Decision {

    /** 模型的推理思考链 / 为什么做出当前决策 */
    private String thought;

    /** 决策动作 / 对应 StepPhase：PLAN / TOOL_CALL / ASK_USER / FINISH */
    private String action;

    /** 阶段别名（方便直接对齐 agent_step.phase） */
    public String getPhase() {
        return action;
    }

    public void setPhase(String phase) {
        this.action = phase;
    }

    /** 拆解出的门槛条件清单（首轮 PLAN 时必填，后续步可维护状态） */
    private List<ConditionItem> conditions;

    /** 工具名（action = TOOL_CALL 时必填） */
    private String toolName;

    /** 工具调用入参（action = TOOL_CALL 时选填） */
    private Map<String, Object> toolArgs;

    /** 向用户追问的问题内容（action = ASK_USER 时必填） */
    private String question;

    /** 研判结论卡片内容（action = FINISH 时必填，包含最终理由、引用、材料清单） */
    private Map<String, Object> finalCard;

    /**
     * 单个门槛核验条件项
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ConditionItem {
        /** 条件文本描述 */
        private String text;
        /** 门槛类型：HARD（硬门槛） / SOFT（软门槛/优先项） / MISSING（关键信息缺失） */
        private String type;
        /** 判定状态：SATISFIED（满足） / UNSATISFIED（不满足） / UNKNOWN（未知待核验） */
        private String status;
    }
}
