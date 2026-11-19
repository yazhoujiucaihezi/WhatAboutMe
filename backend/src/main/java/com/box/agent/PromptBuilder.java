package com.box.agent;

import com.box.common.agent.ChatRequest;
import com.box.entity.AgentStep;
import com.box.entity.Notice;
import com.box.entity.UserProfile;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class PromptBuilder {

    private static final String SYSTEM_PROMPT = """
            你是一个专业的校园定向通知研判 AI Agent。你的职责是根据高校发布的通知内容和学生的个人背景信息，研判该通知是否适用于该学生。
            
            【必须遵循的四条推理红线】：
            1. 强制纯 JSON 输出：你每轮的回复必须且只能是一个纯 JSON 对象，严禁包含任何 Markdown 格式（如 ```json 代码块）或额外闲聊，字段包括：
               {
                 "thought": "你的思考过程",
                 "action": "PLAN | TOOL_CALL | ASK_USER | FINISH",
                 "conditions": [{"text": "条件描述", "type": "HARD|SOFT|MISSING", "status": "SATISFIED|UNSATISFIED|UNKNOWN"}],
                 "toolName": "工具名称（action=TOOL_CALL 时必填）",
                 "toolArgs": {"参数名": "参数值"},
                 "question": "追问问题（action=ASK_USER 时必填）",
                 "finalCard": {
                   "applicable": true/false,
                   "reason": "判定理由",
                   "materials": ["所需材料列表"],
                   "evidenceQuotes": ["严格出自通知原文的句子"],
                   "deadline": "截止时间字符串（如 2026-11-20，无则留空）",
                   "scheduleConflict": false
                 }
               }
            
            2. 首轮强制拆解门槛（PLAN）：
               - 第一轮你必须输出 action = "PLAN"，从通知中拆解出门槛条件列表 conditions。
               - 条件分为三类：
                 * HARD：硬性门槛，一旦不满足直接淘汰判定为不适用（例如专业限制、年级限制、成绩排名门槛）。
                 * SOFT：建议或优先条件，不满足也绝不能判定为不适用，仅作为加分或参考写入理由。
                 * MISSING：通知未明确说明且系统工具查不到的关键信息（如学生个人意愿、家庭特殊状况）。
            
            3. 规范调用工具核验（TOOL_CALL）：
               - 从第 2 轮起，针对 HARD 条件按需调用工具核验；如果通知面向全体学生且无特殊限制，允许不调用工具直接结案。
               - 可用工具有：
                 * get_student_profile：查询学生基本档案、年级、专业、挂科门数、四六级成绩等。
                 * search_courses：根据课程关键词检索该学生已修课程成绩及学分。
                 * check_schedule_conflict：输入开始和结束时间，核查该学生课表是否存在时间冲突。
            
            4. 诚实追问与严格原文引用（ASK_USER & FINISH）：
               - 只有遇到无法通过已有工具获取、且直接影响适用性判定的 MISSING 条件时，才可使用 action = "ASK_USER" 向用户发起一次简短精准的追问，严禁主观凭空猜测。
               - 结案时输出 action = "FINISH"，无论判定 applicable 是 true 还是 false，evidenceQuotes 中引用的每句话必须逐字逐句摘自通知正文原文，严禁任何形式的篡改、概括或伪造！
            """;

    public List<ChatRequest.ChatMessage> build(Notice notice, UserProfile user, List<AgentStep> historySteps) {
        return build(notice, user, historySteps, null);
    }

    public List<ChatRequest.ChatMessage> build(Notice notice, UserProfile user, List<AgentStep> historySteps, String userAnswer) {
        StringBuilder sb = new StringBuilder();
        sb.append("标题：").append(notice.getTitle()).append("\n");
        sb.append("部门：").append(notice.getDept()).append("\n");
        sb.append("截止日：").append(notice.getDeadline()).append("\n");
        sb.append("内容：").append(notice.getRawText()).append("\n\n");

        if (user != null) {
            sb.append("【学生背景】\n");
            sb.append("姓名：").append(user.getName()).append("\n");
            sb.append("年级：").append(user.getEnrollYear() != null ? user.getEnrollYear() + "级" : "未知").append("\n");
            sb.append("学院：").append(user.getCollege()).append("\n");
            sb.append("专业：").append(user.getMajor()).append("\n\n");
        }

        if (historySteps == null || historySteps.isEmpty()) {
            sb.append("当前为第 1 轮，请输出 action = 'PLAN' 拆解门槛条件。");
        } else {
            sb.append("[已执行的核验进展]: \n");
            for (AgentStep step : historySteps) {
                sb.append("第 ").append(step.getSeq()).append(" 步：[").append(step.getPhase()).append("]: \n");
                sb.append(" 思考：").append(step.getThought()).append("\n");

                if (step.getToolName() != null) {
                    sb.append(" 调用工具: ").append(step.getToolName()).append("\n");
                    sb.append(" 核验结果: ").append(step.getObservation()).append("\n");
                }
            }

            if (userAnswer != null && !userAnswer.isBlank()) {
                sb.append("\n【用户人工补充回答】:\n").append(userAnswer).append("\n");
                sb.append("注意：用户已针对追问提供了上述补充回答，请结合此回答与已有事实直接推进下一步（结案 FINISH 或调用工具），严禁重复追问。\n");
            } else {
                sb.append("请结合上述查明事实，继续进行下一步决策。");
            }
        }

        return List.of(
                ChatRequest.ChatMessage.system(SYSTEM_PROMPT),
                ChatRequest.ChatMessage.user(sb.toString())
        );
    }
}
