package com.zxyf.management.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

/**
 * 工作经历请求/响应对象。
 * 对应员工请求体中的 exprList 元素字段：id、begin、end、company、job、empId。
 */
@Data
public class WorkExperienceDTO {

    private Long id;

    @NotNull(message = "工作经历开始日期不能为空")
    private LocalDate begin;

    private LocalDate end;

    @NotBlank(message = "工作经历公司不能为空")
    @Size(min = 2, max = 50, message = "工作经历公司长度必须为2-50位")
    private String company;

    @NotBlank(message = "工作经历职位不能为空")
    @Size(min = 2, max = 50, message = "工作经历职位长度必须为2-50位")
    private String job;

    private Long empId;
}
