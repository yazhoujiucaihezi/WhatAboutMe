package com.box.service;

public interface NoticeCrawlerService {
    /**
     * 抓取高校官网通知并增量入库
     *
     * @param url 列表页 URL
     * @param maxLimit 本次最大抓取篇数
     * @return 实际新增入库的通知条数
     */
    int crawlNotices(String url, int maxLimit);
}
