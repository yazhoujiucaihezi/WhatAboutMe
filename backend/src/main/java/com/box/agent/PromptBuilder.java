package com.box.agent;

import com.box.common.agent.ChatRequest;
import com.box.config.AgentProperties;
import com.box.entity.AgentStep;
import com.box.entity.Notice;
import com.box.entity.UserProfile;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
public class PromptBuilder {

    private final AgentProperties agentProperties;

    public List<ChatRequest.ChatMessage> build(Notice notice, UserProfile user, List<AgentStep> historySteps) {
        return build(notice, user, historySteps, null);
    }

    public List<ChatRequest.ChatMessage> build(Notice notice, UserProfile user, List<AgentStep> historySteps, String userAnswer) {
        List<ChatRequest.ChatMessage> messages = new ArrayList<>();
        messages.add(ChatRequest.ChatMessage.system(agentProperties.getSystemPrompt()));

        StringBuilder sb = new StringBuilder();

        // 1. 当前日期
        sb.append("## 当前日期\n").append(LocalDate.now()).append("\n\n");

        // 2. 通知原文（带长度截断保护）
        sb.append("## 通知原文\n");
        if (notice != null) {
            sb.append("标题：").append(notice.getTitle()).append("\n");
            sb.append("发布部门：").append(notice.getDept()).append("\n");
            sb.append("发布时间：").append(notice.getPublishedAt()).append("\n");
            String rawText = notice.getRawText() == null ? "" : notice.getRawText();
            int maxChars = agentProperties.getMaxNoticeChars();
            if (rawText.length() > maxChars) {
                rawText = rawText.substring(0, maxChars) + "\n...[正文过长已截断]";
            }
            sb.append("正文：\n").append(rawText).append("\n\n");
        }

        // 3. 当前学生基础档案
        sb.append("## 当前学生基础档案\n");
        if (user != null) {
            sb.append("姓名：").append(user.getName())
                    .append(" | 学院：").append(user.getCollege())
                    .append(" | 专业：").append(user.getMajor())
                    .append(" | 入学年份：").append(user.getEnrollYear()).append("\n");
            sb.append("GPA：").append(user.getGpa())
                    .append(" | 专业排名前：").append(user.getGpaRankPct() == null ? "未提供" : user.getGpaRankPct() + "%")
                    .append(" | 困难生认定：").append(user.getIsNeedy())
                    .append(" | 四级：").append(user.getCet4Score() == null ? "未考" : user.getCet4Score())
                    .append(" | 六级：").append(user.getCet6Score() == null ? "未考" : user.getCet6Score())
                    .append("\n\n");
        } else {
            sb.append("未提供学生档案\n\n");
        }

        // 4. 历史推理轨迹
        sb.append("## 历史推理轨迹\n");
        if (historySteps == null || historySteps.isEmpty()) {
            sb.append("暂无历史推理步骤，首轮请先执行 PLAN 拆解门槛条件。\n\n");
        } else {
            for (AgentStep step : historySteps) {
                sb.append("- 第").append(step.getSeq()).append("步 [").append(step.getPhase()).append("]\n");
                if (step.getThought() != null && !step.getThought().isBlank()) {
                    sb.append("  思考：").append(step.getThought()).append("\n");
                }
                if (step.getToolName() != null && !step.getToolName().isBlank()) {
                    sb.append("  工具：").append(step.getToolName())
                            .append(" | 入参：").append(step.getArgsJson() == null ? "{}" : step.getArgsJson()).append("\n");
                }
                if (step.getToolObservation() != null && !step.getToolObservation().isBlank()) {
                    sb.append("  工具返回：").append(step.getToolObservation()).append("\n");
                }
                if (step.getRejectReason() != null && !step.getRejectReason().isBlank()) {
                    sb.append("  校验驳回原因（请修正后重新 FINISH）：").append(step.getRejectReason()).append("\n");
                }
            }
            sb.append("\n");
        }

        // 5. 学生最新补充回答
        if (userAnswer != null && !userAnswer.isBlank()) {
            sb.append("## 学生最新补充回答\n")
                    .append(userAnswer.trim())
                    .append("\n\n");
        }

        sb.append("请根据以上信息，严格按 System Prompt 的 JSON 格式输出你的下一步决策。");
        messages.add(ChatRequest.ChatMessage.user(sb.toString()));
        return messages;
    }
}
