package com.box.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 单条筛选任务的创建请求。
 *
 * <p>幂等说明：同一个 {@code (userId, noticeId)} 重复提交不会产生第二条任务
 * （依赖 {@code uk_user_notice} 唯一索引）。已存在的任务会被直接复用，
 * 前端拿到的还是原来那个 taskId。
 */
@Data
public class TaskCreateDTO {

    /** 学生档案 ID，必填 */
    @NotNull(message = "userId 不能为空")
    private Long userId;

    /** 通知 ID，必填 */
    @NotNull(message = "noticeId 不能为空")
    private Long noticeId;
}
