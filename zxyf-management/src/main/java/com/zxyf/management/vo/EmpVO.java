package com.zxyf.management.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.zxyf.management.dto.WorkExperienceDTO;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 员工响应对象。
 * job 为职位编码（1 班主任、2 讲师、3 学工主管、4 教研主管、5 咨询师）；
 * position 是本地 emp 表中保存的职位名称，作为补充字段返回。
 */
@Data
public class EmpVO {

    private Long id;

    private String username;

    private String name;

    private Integer gender;

    private String image;

    private Integer job;

    private BigDecimal salary;

    private LocalDate entryDate;

    private Long deptId;

    private String deptName;

    private String phone;

    private String position;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    /** 仅“根据 ID 查询”接口返回；列表接口不输出该字段 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<WorkExperienceDTO> exprList;
}
