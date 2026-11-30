package com.box.common.exception;

import com.box.common.Result;

import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.stream.Collectors;

/**
 * 全局异常处理。
 *
 * <p><b>为什么必须有这个类：</b>没有它，{@code @Valid} 校验失败时 Spring 会返回
 * 一个 HTML 错误页，前端 JSON.parse 直接崩，用户看到的是「响应不是 JSON」。
 *
 * <p><b>约定：HTTP 状态码一律 200，业务结果放在 Result.code 里</b>，
 * 与 {@link Result} 的注释保持一致。前端只需判断 {@code code}。
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** 业务异常：直接用异常里带的 code 与提示 */
    @ExceptionHandler(BizException.class)
    public Result<Void> handleBiz(BizException e) {
        log.warn("业务异常: code={}, msg={}", e.getCode(), e.getMessage());
        return Result.fail(e.getCode(), e.getMessage());
    }

    /**
     * 参数校验失败。
     * <p>把字段错误拼成一句人话，例如「noticeIds 不能为空」，
     * 而不是把 Spring 的整段堆栈丢给前端。
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<Void> handleValidation(MethodArgumentNotValidException e) {
        String msg = e.getBindingResult().getFieldErrors().stream()
                .map(f -> (f.getField() == null ? "" : f.getField() + " ") + f.getDefaultMessage())
                .collect(Collectors.joining("；"));
        if (msg.isBlank()) {
            msg = "参数校验失败";
        }
        log.warn("参数校验失败: {}", msg);
        return Result.fail(Result.CODE_BAD_REQUEST, msg);
    }

    /**
     * 唯一索引冲突。
     * <p>本项目里最常见的是 {@code uk_user_notice}：同一学生同一通知重复投递。
     * 正常情况下 Service 层会自己兜住，走到这里说明是并发竞态，提示重试即可。
     */
    @ExceptionHandler(DuplicateKeyException.class)
    public Result<Void> handleDuplicateKey(DuplicateKeyException e) {
        log.warn("唯一索引冲突: {}", e.getMessage());
        return Result.fail(Result.CODE_CONFLICT, "该记录已存在，请勿重复提交");
    }

    /** 兜底：任何没被上面接住的异常，都不应该把堆栈吐给前端 */
    @ExceptionHandler(Exception.class)
    public Result<Void> handleOther(Exception e) {
        log.error("未处理异常", e);
        return Result.fail(Result.CODE_SERVER_ERROR, "服务异常，请稍后重试");
    }
}
