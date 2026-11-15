package com.box;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * WhatAboutMe 启动类。
 *
 * <p>业务一句话：给一份学生档案和一批校园通知，判断每条通知是否真的"关我事"，
 * 输出带原文引用的结论卡片与截止日待办。
 *
 * <p>{@code @EnableAsync} 用于把 Agent 循环丢进自定义线程池执行，
 * 避免占用 HTTP 线程（一次循环要跑几十秒）。
 */
@EnableAsync
@MapperScan("com.box.mapper")
@SpringBootApplication
public class WhatAboutMeApplication {

    public static void main(String[] args) {
        SpringApplication.run(WhatAboutMeApplication.class, args);
    }
}
