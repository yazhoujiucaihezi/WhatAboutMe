package com.box.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 批量筛选请求：一次投递一批通知，由线程池并发消费。
 *
 * <p><b>这个接口是"并发筛选"能成立的前提。</b>
 * 只有单条接口的话，40 条通知要发 40 次请求，进度没法聚合，
 * 简历上"线程池并发 + 进度推送"就成了没有入口的词。
 *
 * <p>上限 50 条（{@code whataboutme.task.batch-max-size}）是刻意的：
 * 单条任务约 5～8 次 LLM 调用，50 条就是 400 次，
 * 不加限制会直接把配额和线程池打满。
 */
@Data
public class BatchTaskCreateDTO {

    /** 学生档案 ID，必填 */
    @NotNull(message = "userId 不能为空")
    private Long userId;

    /**
     * 通知 ID 列表，必填且不能为空。
     * <p>允许重复传入同一个 noticeId，服务层会去重，不会因为重复而报错。
     */
    @NotEmpty(message = "noticeIds 不能为空")
    @Size(max = 50, message = "单次最多投递 50 条通知")
    private List<Long> noticeIds;
}
