package com.zxyf.management.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 学员实体，对应 student 表。
 * 字段与 GET /students/{id} 详情响应一致（不含 clazzName）；列表行使用 StudentVO。
 */
@Data
@TableName("student")
public class Student {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;

    /** 学号，唯一 */
    private String no;

    /** 性别：1 男 / 2 女 */
    private Integer gender;

    private String phone;

    /** 学历：1 初中 2 高中 3 大专 4 本科 5 硕士 6 博士 */
    private Integer degree;

    private String idCard;

    /** 是否毕业院校：0 否 / 1 是 */
    private Integer isCollege;

    private String address;

    private LocalDate graduationDate;

    private Integer violationCount;

    private Integer violationScore;

    /** 所属班级（clazz.id），可为 null（未分班） */
    private Long clazzId;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createTime;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime updateTime;
}
