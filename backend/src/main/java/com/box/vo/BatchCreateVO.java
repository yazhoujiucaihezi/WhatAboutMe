package com.box.vo;

import lombok.Data;

import java.util.List;

/**
 * 批量投递结果。
 *
 * <p>刻意区分 {@code created} 和 {@code reused}：
 * 用户重复点"一键筛选"时，平台不应该新建任务（会撞唯一索引），
 * 而是复用已有任务。把这两个数字返回给前端，用户才知道"没有重复跑"，
 * 这也是幂等设计能被验证的地方。
 */
@Data
public class BatchCreateVO {

    /** 批次号，后续查进度用这个，不是任务 ID 列表 */
    private String batchNo;

    /** 本次请求涉及的通知总数（已去重） */
    private Integer total;

    /** 新建的任务数 */
    private Integer created;

    /** 因已存在而复用的任务数 */
    private Integer reused;

    /** 任务 ID 列表，便于前端立刻拉详情 */
    private List<Long> taskIds;
}
