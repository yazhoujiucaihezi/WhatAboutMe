package com.box.agent.tool;

import com.box.entity.UserSchedule;
import com.box.mapper.UserScheduleMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class ScheduleTool implements AgentTool {

    private final UserScheduleMapper userScheduleMapper;
    private final ObjectMapper objectMapper;

    @Override
    public String name() {
        return "check_schedule_conflict";
    }

    @Override
    public String description() {
        return "检查指定日期和时间段是否与学生一次性日程或每周固定课表冲突（入参: {\"date\":\"yyyy-MM-dd\",\"start\":\"HH:mm\",\"end\":\"HH:mm\"}）";
    }

    @Override
    public String execute(Long userId, Map<String, Object> args) {
        try {
            String dateStr = getArg(args, "date");
            String startStr = getArg(args, "start", "startTime");
            String endStr = getArg(args, "end", "endTime");

            if (dateStr == null || startStr == null || endStr == null) {
                return objectMapper.writeValueAsString(Map.of(
                        "error", "缺少必要参数，需要 date(yyyy-MM-dd)、start(HH:mm)、end(HH:mm)"
                ));
            }

            LocalDate date = LocalDate.parse(dateStr.trim());
            LocalTime queryStart = LocalTime.parse(startStr.trim());
            LocalTime queryEnd = LocalTime.parse(endStr.trim());
            int weekday = date.getDayOfWeek().getValue();

            List<UserSchedule> candidates = new ArrayList<>();
            candidates.addAll(userScheduleMapper.selectByDate(userId, date));
            candidates.addAll(userScheduleMapper.selectByWeekday(userId, weekday));

            List<Map<String, Object>> conflicts = new ArrayList<>();
            for (UserSchedule s : candidates) {
                if (s.getStartTime() == null || s.getEndTime() == null) {
                    continue;
                }
                if (queryStart.isBefore(s.getEndTime()) && s.getStartTime().isBefore(queryEnd)) {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("eventType", s.getEventType());
                    item.put("note", s.getNote());
                    item.put("specificDate", s.getSpecificDate() == null ? null : s.getSpecificDate().toString());
                    item.put("weekday", s.getWeekday());
                    item.put("startTime", s.getStartTime().toString());
                    item.put("endTime", s.getEndTime().toString());
                    conflicts.add(item);
                }
            }

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("date", date.toString());
            result.put("weekday", weekday);
            result.put("queryStart", queryStart.toString());
            result.put("queryEnd", queryEnd.toString());
            result.put("conflict", !conflicts.isEmpty());
            result.put("conflicts", conflicts);
            return objectMapper.writeValueAsString(result);
        } catch (Exception e) {
            return "{\"error\":\"检测日程冲突失败（请确认日期格式 yyyy-MM-dd、时间格式 HH:mm）: " + safeMsg(e) + "\"}";
        }
    }

    private String getArg(Map<String, Object> args, String... keys) {
        if (args == null) {
            return null;
        }
        for (String key : keys) {
            Object val = args.get(key);
            if (val != null && !String.valueOf(val).isBlank()) {
                return String.valueOf(val);
            }
        }
        return null;
    }

    private String safeMsg(Exception e) {
        return e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage().replace("\"", "'");
    }
}
