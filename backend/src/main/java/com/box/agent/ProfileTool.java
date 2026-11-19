package com.box.agent;

import com.box.entity.UserProfile;
import com.box.mapper.CompletedCourseMapper;
import com.box.mapper.UserProfileMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

/**
 * 学生档案核验工具：查询基本画像、绩点排名、挂科门数及在读年级换算。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ProfileTool implements AgentTool {

    private final UserProfileMapper userProfileMapper;
    private final CompletedCourseMapper completedCourseMapper;
    private final ObjectMapper objectMapper;

    @Override
    public String name() {
        return "get_student_profile";
    }

    @Override
    public String description() {
        return "查询学生基础档案，含年级、学院、专业、GPA、排名百分比、困难生标记、四六级成绩及历史挂科门数";
    }

    @Override
    public String execute(Long userId, Map<String, Object> args) {
        Map<String, Object> result = new HashMap<>();
        try {
            UserProfile profile = userProfileMapper.selectById(userId);
            if (profile == null) {
                result.put("found", false);
                result.put("msg", "未找到该学生的档案记录");
                return objectMapper.writeValueAsString(result);
            }

            // 1. 统计不及格/挂科门数（单一事实来源：查已修课程表 is_pass = 0）
            int failedCount = completedCourseMapper.countFailed(userId);

            // 2. 年级动态换算
            int currentYear = LocalDate.now().getYear();
            int currentMonth = LocalDate.now().getMonthValue();
            String calculatedGrade = "本科在读";
            if (profile.getEnrollYear() != null) {
                int diff = currentYear - profile.getEnrollYear() + (currentMonth >= 9 ? 1 : 0);
                calculatedGrade = switch (diff) {
                    case 1 -> "大一";
                    case 2 -> "大二";
                    case 3 -> "大三";
                    case 4 -> "大四";
                    default -> diff > 4 ? "延毕/已毕业" : "预备生";
                };
            }

            result.put("found", true);
            result.put("userId", profile.getId());
            result.put("name", profile.getName());
            result.put("college", profile.getCollege());
            result.put("major", profile.getMajor());
            result.put("enrollYear", profile.getEnrollYear());
            result.put("grade", calculatedGrade);
            result.put("gpa", profile.getGpa());
            result.put("gpaRankPct", profile.getGpaRankPct());
            result.put("isNeedy", profile.getIsNeedy() != null && profile.getIsNeedy());
            result.put("cet4Score", profile.getCet4Score());
            result.put("cet6Score", profile.getCet6Score());
            result.put("failedCourseCount", failedCount);
            result.put("hasFailedCourses", failedCount > 0);

            return objectMapper.writeValueAsString(result);
        } catch (Exception e) {
            log.error("ProfileTool 执行异常, userId={}", userId, e);
            result.put("found", false);
            result.put("error", "档案查询异常: " + e.getMessage());
            try {
                return objectMapper.writeValueAsString(result);
            } catch (Exception ex) {
                return "{\"found\": false, \"error\": \"档案查询失败\"}";
            }
        }
    }
}
