package com.box.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class UserCreateDTO {

    @NotBlank(message = "学号不能为空")
    @Size(max = 32, message = "学号不能超过 32 位")
    private String userCode;

    @NotBlank(message = "姓名不能为空")
    @Size(max = 64, message = "姓名不能超过 64 字")
    private String name;

    @NotNull(message = "入学年份不能为空")
    private Integer enrollYear;

    @NotBlank(message = "学院不能为空")
    @Size(max = 64, message = "学院不能超过 64 字")
    private String college;

    @NotBlank(message = "专业不能为空")
    @Size(max = 64, message = "专业不能超过 64 字")
    private String major;

    private BigDecimal gpa;

    private Integer gpaRankPct;

    private Boolean isNeedy;

    private Integer cet4Score;

    private Integer cet6Score;
}
