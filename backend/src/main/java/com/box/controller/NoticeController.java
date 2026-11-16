package com.box.controller;

import com.box.common.Result;
import com.box.dto.NoticeCreateDTO;
import com.box.entity.Notice;
import com.box.service.NoticeService;
import com.box.vo.NoticeSummaryVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/notices")
public class NoticeController {

    private final NoticeService noticeService;

    @GetMapping
    public Result<List<NoticeSummaryVO>> getNoticesByKeyWord(@RequestParam(value = "keyword", required = false) String keyword){
        return Result.success(noticeService.getNoticesByKeyWord(keyword));
    }

    @GetMapping("/{id}")
    public Result<Notice> getNoticeById(@PathVariable Long id){
        return Result.success(noticeService.getById(id));
    }

    @PostMapping
    public Result<Long> create(@RequestBody NoticeCreateDTO dto){
        return Result.success(noticeService.create(dto));
    }
}
