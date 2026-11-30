package com.box.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 通知列表项。刻意不含 rawText —— 大字段只在详情接口返回。 */
@Data
public class NoticeSummaryVO {

    private Long id;
    private String title;
    private String dept;
    private LocalDate deadline;
    private LocalDateTime publishedAt;

    /** 实体转 VO，给 Controller 用。 */
    public static NoticeSummaryVO from(com.box.entity.Notice n) {
        NoticeSummaryVO vo = new NoticeSummaryVO();
        vo.setId(n.getId());
        vo.setTitle(n.getTitle());
        vo.setDept(n.getDept());
        vo.setDeadline(n.getDeadline());
        vo.setPublishedAt(n.getPublishedAt());
        return vo;
    }
}
