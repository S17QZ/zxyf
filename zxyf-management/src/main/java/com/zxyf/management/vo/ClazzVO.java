package com.zxyf.management.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 班级分页列表行：基础字段 + masterName（按 master_id 查 emp.name，查不到或为空为 null）
 * + status（按当天日期实时计算，不落库）。
 */
@Data
public class ClazzVO {

    private Long id;

    private String name;

    private String room;

    private LocalDate beginDate;

    private LocalDate endDate;

    private Long masterId;

    private Integer subject;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createTime;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime updateTime;

    private String masterName;

    /** 未开班 / 已开班 / 已结课 */
    private String status;
}
