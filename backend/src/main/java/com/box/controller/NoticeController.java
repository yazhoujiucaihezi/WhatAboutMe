package com.box.controller;

import com.box.common.Result;
import com.box.dto.NoticeCreateDTO;
import com.box.entity.Notice;
import com.box.service.NoticeCrawlerService;
import com.box.service.NoticeService;
import com.box.vo.NoticeSummaryVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/notices")
public class NoticeController {

    private final NoticeService noticeService;
    private final NoticeCrawlerService noticeCrawlerService;
    private final com.box.service.DataInitializerService dataInitializerService;

    @PostMapping("/reset-all-30")
    public Result<Integer> resetAllAndGenerate30() {
        return Result.success(dataInitializerService.resetAllAndGenerate30());
    }

    @GetMapping
    public Result<List<NoticeSummaryVO>> getNoticesByKeyWord(@RequestParam(value = "keyword", required = false) String keyword){
        return Result.success(noticeService.getNoticesByKeyWord(keyword));
    }

    @GetMapping("/{id}")
    public Result<Notice> getNoticeById(@PathVariable Long id){
        return Result.success(noticeService.getById(id));
    }

    @PostMapping
    public Result<Long> create(@Valid @RequestBody NoticeCreateDTO dto){
        return Result.success(noticeService.create(dto));
    }

    @PostMapping("/crawler/sync")
    public Result<Integer> syncNotices(
            @RequestParam(defaultValue = "https://www.hzxy.edu.cn/xwzx/xxdt.htm") String url,
            @RequestParam(defaultValue = "10") int limit) {
        int count = noticeCrawlerService.crawlNotices(url, limit);
        return Result.success(count);
    }
}
