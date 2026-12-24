package com.zxyf.management.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.ToString;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 添加/修改员工请求体。
 * 修改时通过 id 指定员工；添加时 id 会被忽略。
 */
@Data
public class EmpRequest {

    private Long id;

    @NotBlank(message = "用户名不能为空")
    @Size(min = 2, max = 20, message = "用户名长度必须为2-20位")
    @Pattern(regexp = "^[A-Za-z]+$", message = "用户名只能包含字母")
    private String username;

    @NotBlank(message = "姓名不能为空")
    @Size(min = 2, max = 10, message = "姓名长度必须为2-10位")
    private String name;

    @NotNull(message = "性别不能为空")
    @Min(value = 1, message = "性别参数错误")
    @Max(value = 2, message = "性别参数错误")
    private Integer gender;

    /** 必填（添加时）；修改时不传则保持原手机号 */
    private String phone;

    /** 可选：登录密码（6-20 位）；添加时未提供使用初始密码，修改时未提供保持原密码 */
    @ToString.Exclude
    private String password;

    @Min(value = 1, message = "职位参数错误")
    @Max(value = 5, message = "职位参数错误")
    private Integer job;

    @DecimalMin(value = "0", message = "薪资不能为负数")
    @Digits(integer = 8, fraction = 2, message = "薪资格式错误")
    private BigDecimal salary;

    private LocalDate entryDate;

    private Long deptId;

    @Size(max = 255, message = "头像地址长度不能超过255位")
    private String image;

    @Valid
    private List<WorkExperienceDTO> exprList;
}
