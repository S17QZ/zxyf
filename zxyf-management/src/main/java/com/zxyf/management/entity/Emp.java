package com.zxyf.management.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("emp")
public class Emp {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String username;

    private String name;

    private String gender;

    private String phone;

    /** 登录密码：BCrypt 哈希（不参与接口响应） */
    private String password;

    private String position;

    private BigDecimal salary;

    private String avatar;

    private LocalDate entryDate;

    private Long departmentId;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
