package com.box.common;

import lombok.Data;

/**
 * 统一响应包装。
 *
 * <p><b>约定（很重要，定了就别改，否则前端要跟着改）：</b>
 * <ul>
 *   <li>HTTP 状态码统一返回 <b>200</b>，业务结果放在 {@code code} 里；</li>
 *   <li>{@code code == 0} 表示成功，非 0 表示失败；</li>
 *   <li>{@code data} 在失败时为 {@code null}，前端不需要判空嵌套。</li>
 * </ul>
 *
 * <p>为什么不用 HTTP 状态码表达业务错误：
 * 一次批量投递里可能部分成功、部分失败，HTTP 只有一个状态码，表达不了。
 * 真正需要 4xx 的场景（比如 confirm 重复提交），在 Controller 里单独用
 * {@code ResponseEntity} 返回即可，不必让整个项目跟着拧巴。
 *
 * <p>使用示例：
 * <pre>
 *   return Result.success(batchCreateVO);          // 成功
 *   return Result.fail(409, "该任务已被确认过");     // 失败
 * </pre>
 *
 * @param <T> 业务数据类型
 */
@Data
public class Result<T> {

    /** 成功码。除 0 以外都算失败 */
    public static final int CODE_SUCCESS = 0;

    /** 常用业务码，按需扩展；数值沿用 HTTP 语义便于理解 */
    public static final int CODE_BAD_REQUEST = 400;
    public static final int CODE_NOT_FOUND = 404;
    public static final int CODE_CONFLICT = 409;
    public static final int CODE_SERVER_ERROR = 500;

    /** 业务码，0 表示成功 */
    private int code;

    /** 提示信息，成功时为 "ok"，失败时写给用户看的话 */
    private String msg;

    /** 业务数据，失败时为 null */
    private T data;

    /**
     * 私有构造：只允许通过 {@link #success(Object)} 与 {@link #fail(int, String)} 创建，
     * 避免出现 new Result() 这种既不是成功也不是失败的半成品。
     */
    private Result(int code, String msg, T data) {
        this.code = code;
        this.msg = msg;
        this.data = data;
    }

    /** 成功，携带数据 */
    public static <T> Result<T> success(T data) {
        return new Result<>(CODE_SUCCESS, "ok", data);
    }

    /** 失败，携带业务码与提示信息 */
    public static <T> Result<T> fail(int code, String msg) {
        return new Result<>(code, msg, null);
    }

    /** 便于业务侧判断，前端不用关心 */
    public boolean isSuccess() {
        return code == CODE_SUCCESS;
    }
}
