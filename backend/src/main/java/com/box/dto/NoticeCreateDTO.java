package com.box.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 新增通知请求。
 *
 * <p>只接收「通知本身」的字段，不接收 id、created_at。
 */
@Data
public class NoticeCreateDTO {

    @NotBlank(message = "title 不能为空")
    @Size(max = 128, message = "title 不能超过 128 字")
    private String title;

    @Size(max = 64, message = "dept 不能超过 64 字")
    private String dept;

    /**
     * 通知正文。<b>只允许两端 trim，中间一个字符都不许动</b>——
     * 后续引用校验靠它逐字比对，清洗过就永远对不上。
     */
    @NotBlank(message = "rawText 不能为空")
    private String rawText;

    @Size(max = 512, message = "sourceUrl 不能超过 512 字")
    private String sourceUrl;

    /** 格式 yyyy-MM-dd，可为空。 */
    @Pattern(regexp = "^\\d{4}-\\d{2}-\\d{2}$", message = "deadline 格式必须是 yyyy-MM-dd")
    private String deadline;
}
