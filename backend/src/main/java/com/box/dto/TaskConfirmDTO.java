package com.box.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 挂起任务的用户补充回答。
 *
 * <p>并发安全：只有 {@code status = 'WAITING_CONFIRM'} 的任务才会被唤醒，
 * 通过条件更新 {@code WHERE id = ? AND status = 'WAITING_CONFIRM'} 实现。
 * 用户连点两次提交时，第二次影响行数为 0，接口应返回 <b>409</b>，
 * 而不是再往线程池投一个任务——否则同一个任务会被两个线程同时推进。
 */
@Data
public class TaskConfirmDTO {

    /**
     * 用户对追问的补充说明。
     * <p>这段文本会以 user 角色追加进对话历史，唤醒后模型继续推理，
     * 因此要求用户写清楚，不要只回"是/否"。
     */
    @NotBlank(message = "answer 不能为空")
    @Size(max = 1000, message = "补充说明不能超过 1000 字")
    private String answer;
}
