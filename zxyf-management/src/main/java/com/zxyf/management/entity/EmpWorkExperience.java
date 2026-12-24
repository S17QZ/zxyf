package com.zxyf.management.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("emp_work_experience")
public class EmpWorkExperience {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long empId;

    private LocalDate startDate;

    private LocalDate endDate;

    private String companyName;

    private String position;

    private LocalDateTime createTime;
}
