package com.box.agent.tool;

import com.box.entity.CompletedCourse;
import com.box.mapper.CompletedCourseMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class CourseTool implements AgentTool {

    private static final int DEFAULT_LIMIT = 20;

    private final CompletedCourseMapper completedCourseMapper;
    private final ObjectMapper objectMapper;

    @Override
    public String name() {
        return "search_courses";
    }

    @Override
    public String description() {
        return "按关键词模糊查询该学生已修课程及成绩（入参: {\"keyword\": \"课程关键词\"}，留空查全部）";
    }

    @Override
    public String execute(Long userId, Map<String, Object> args) {
        try {
            Object rawKeyword = args == null ? null : args.get("keyword");
            String keyword = rawKeyword == null ? "" : String.valueOf(rawKeyword).trim();

            List<CompletedCourse> courses = completedCourseMapper.searchByKeyword(userId, keyword, DEFAULT_LIMIT);
            List<Map<String, Object>> items = new ArrayList<>();
            for (CompletedCourse c : courses) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("courseName", c.getCourseName());
                item.put("courseType", c.getCourseType());
                item.put("credits", c.getCredits());
                item.put("score", c.getScore());
                item.put("isPass", c.getIsPass());
                item.put("term", c.getTerm());
                items.add(item);
            }

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("keyword", keyword);
            result.put("matchedCount", items.size());
            result.put("courses", items);
            return objectMapper.writeValueAsString(result);
        } catch (Exception e) {
            return "{\"error\":\"查询已修课程失败: " + safeMsg(e) + "\"}";
        }
    }

    private String safeMsg(Exception e) {
        return e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage().replace("\"", "'");
    }
}
