package com.box.converter;

import com.box.common.constant.TaskStatus;
import com.box.dto.FinalCardDTO;
import com.box.entity.ScreenTask;
import com.box.vo.TaskVO;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.Map;

public class TaskConverter {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    public static TaskVO convert(ScreenTask task, Map<Long, String> noticeTitleMap) {
        String title = (noticeTitleMap != null && task.getNoticeId() != null)
                ? noticeTitleMap.get(task.getNoticeId())
                : null;
        return convert(task, title);
    }

    public static TaskVO convert(ScreenTask task, String noticeTitle) {
        if (task == null) {
            return null;
        }

        TaskVO vo = new TaskVO();
        vo.setId(task.getId());
        vo.setNoticeId(task.getNoticeId());
        vo.setNoticeTitle(noticeTitle != null ? noticeTitle : "未知通知");
        vo.setStatus(task.getStatus());
        vo.setStatusText(TaskStatus.labelOf(task.getStatus()));
        vo.setStepCnt(task.getStepCnt());
        vo.setConfirmQuestion(task.getConfirmQuestion());
        vo.setErrorMsg(task.getErrorMsg());
        vo.setCreatedAt(task.getCreatedAt());
        vo.setFinishedAt(task.getFinishedAt());

        // 端到端耗时（毫秒）：finishedAt - startedAt，未完成或缺少时间戳为 null
        if (task.getStartedAt() != null && task.getFinishedAt() != null) {
            vo.setCostMs(Duration.between(task.getStartedAt(), task.getFinishedAt()).toMillis());
        } else {
            vo.setCostMs(null);
        }

        // 结论卡片：cardJson 反序列化，解析失败返回 null
        if (task.getCardJson() != null && !task.getCardJson().isBlank()) {
            try {
                vo.setCard(OBJECT_MAPPER.readValue(task.getCardJson(), FinalCardDTO.class));
            } catch (Exception e) {
                vo.setCard(null);
            }
        } else {
            vo.setCard(null);
        }

        return vo;
    }
}
