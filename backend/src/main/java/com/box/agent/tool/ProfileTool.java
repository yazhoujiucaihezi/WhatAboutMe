package com.box.agent.tool;

import com.box.entity.UserProfile;
import com.box.mapper.CompletedCourseMapper;
import com.box.mapper.UserProfileMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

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
        return "查询当前学生完整档案（学院、专业、当前换算年级、GPA、专业排名、四六级、困难生认定、挂科门数）";
    }

    @Override
    public String execute(Long userId, Map<String, Object> args) {
        try {
            UserProfile profile = userProfileMapper.selectById(userId);
            if (profile == null) {
                return objectMapper.writeValueAsString(Map.of("error", "未找到该学生档案", "userId", userId));
            }
            int failedCount = completedCourseMapper.countFailed(userId);
            String grade = computeGrade(profile.getEnrollYear());

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("userCode", profile.getUserCode());
            result.put("name", profile.getName());
            result.put("enrollYear", profile.getEnrollYear());
            result.put("grade", grade);
            result.put("college", profile.getCollege());
            result.put("major", profile.getMajor());
            result.put("gpa", profile.getGpa());
            result.put("gpaRankPct", profile.getGpaRankPct());
            result.put("isNeedy", profile.getIsNeedy());
            result.put("cet4Score", profile.getCet4Score());
            result.put("cet6Score", profile.getCet6Score());
            result.put("failedCount", failedCount);
            result.put("hasFailed", failedCount > 0);
            return objectMapper.writeValueAsString(result);
        } catch (Exception e) {
            return "{\"error\":\"查询学生档案失败: " + safeMsg(e) + "\"}";
        }
    }

    private String computeGrade(Integer enrollYear) {
        if (enrollYear == null) {
            return "未知";
        }
        LocalDate now = LocalDate.now();
        int academicGrade = now.getMonthValue() >= 9
                ? (now.getYear() - enrollYear + 1)
                : (now.getYear() - enrollYear);
        return switch (academicGrade) {
            case 1 -> "大一";
            case 2 -> "大二";
            case 3 -> "大三";
            case 4 -> "大四";
            default -> academicGrade <= 0 ? "未入学" : "已毕业/高年级(" + academicGrade + ")";
        };
    }

    private String safeMsg(Exception e) {
        return e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage().replace("\"", "'");
    }
}
