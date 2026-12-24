package com.zxyf.management.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 学员分页列表行：基础字段 + clazzName（按 clazz_id 查 clazz.name，未分班或查不到为 null）。
 */
@Data
public class StudentVO {

    private Long id;

    private String name;

    private String no;

    private Integer gender;

    private String phone;

    private Integer degree;

    private String idCard;

    private Integer isCollege;

    private String address;

    private LocalDate graduationDate;

    private Integer violationCount;

    private Integer violationScore;

    private Long clazzId;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createTime;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime updateTime;

    private String clazzName;
}
