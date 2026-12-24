package com.zxyf.management.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 班级实体，对应 clazz 表。
 * status 不落库，由 Service 按当天日期实时计算，仅出现在分页行 ClazzVO 中；
 * 本实体仅包含基础字段，用于 GET /clazzs/{id} 与 GET /clazzs/list 的响应。
 */
@Data
@TableName("clazz")
public class Clazz {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;

    private String room;

    private LocalDate beginDate;

    private LocalDate endDate;

    /** 班主任（emp.id） */
    private Long masterId;

    /** 学科编码：1 Java 2 大数据 3 前端 4 Python 5 人工智能 6 C++ 7 PHP 8 Go 9 软件测试 */
    private Integer subject;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createTime;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime updateTime;
}
