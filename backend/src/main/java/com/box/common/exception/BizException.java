package com.box.common.exception;

/**
 * 业务异常。
 *
 * <p>用于「参数合法、但业务上不允许」的情况，比如学生不存在、任务已被确认过。
 * 由 {@link GlobalExceptionHandler} 统一转成 {@code Result.fail(code, msg)}，
 * 前端拿到的就是一句人话，而不是 500 页面。
 *
 * <p><b>code 复用 HTTP 语义</b>，便于理解：
 * 400 参数问题 / 404 资源不存在 / 409 状态冲突。
 */
public class BizException extends RuntimeException {

    private final int code;

    public BizException(int code, String message) {
        super(message);
        this.code = code;
    }

    /** 默认按 400 处理：多数情况是调用方传错了 */
    public BizException(String message) {
        this(400, message);
    }

    public int getCode() {
        return code;
    }
}
