package com.zxyf.management.dto;

import lombok.Data;

import java.time.LocalDate;

/**
 * 新增/修改班级请求体，字段与接口契约一致。
 * 修改时通过 id 指定班级；校验统一在 Service 业务层完成（便于按契约文案与顺序报错）。
 */
@Data
public class ClazzRequest {

    private Long id;

    /** 班级名称，必填，trim 后长度 2-30 */
    private String name;

    /** 教室，可为空，trim 后长度不超过 20 */
    private String room;

    /** 开班日期，必填 */
    private LocalDate beginDate;

    /** 结课日期，必填，不能早于开班日期 */
    private LocalDate endDate;

    /** 班主任（emp.id），可为空 */
    private Long masterId;

    /** 学科编码 1-9，可为空 */
    private Integer subject;
}
