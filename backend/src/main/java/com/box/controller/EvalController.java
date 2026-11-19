package com.box.controller;

import com.box.common.Result;
import com.box.service.EvalService;
import com.box.vo.EvalReportVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/eval")
public class EvalController {

    private final EvalService evalservice;

    @PostMapping("/run")
    public Result<EvalReportVO> runEval() {
        return Result.success(evalservice.runEval());
    }

}
