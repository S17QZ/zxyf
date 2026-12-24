package com.zxyf.management.dto;

import lombok.Data;

import java.time.LocalDate;

/**
 * 新增/修改学员请求体，字段与接口契约一致。
 * 修改时通过 id 指定学员；violationCount/violationScore 即使传入也会被忽略（由违纪接口维护）。
 * 校验统一在 Service 业务层完成（便于按契约文案与顺序报错）。
 */
@Data
public class StudentRequest {

    private Long id;

    /** 姓名，必填，trim 后长度 2-20 */
    private String name;

    /** 学号，必填，trim 后长度 2-20，全表唯一 */
    private String no;

    /** 性别：1 男 / 2 女 */
    private Integer gender;

    /** 手机号：11 位数字 */
    private String phone;

    /** 学历：1 初中 2 高中 3 大专 4 本科 5 硕士 6 博士；可为空 */
    private Integer degree;

    /** 身份证号：15 位或 18 位（18 位末位为数字或 X/x）；可为空 */
    private String idCard;

    /** 是否毕业院校：0 否 / 1 是；新增/修改未传默认 0 */
    private Integer isCollege;

    /** 住址：trim 后长度不超过 100；可为空 */
    private String address;

    /** 毕业日期；可为空 */
    private LocalDate graduationDate;

    /** 所属班级（clazz.id）；可为空，表示未分班 */
    private Long clazzId;

    /** 仅用于兼容前端回传：新增/修改时一律忽略，由违纪接口维护 */
    private Integer violationCount;

    /** 仅用于兼容前端回传：新增/修改时一律忽略，由违纪接口维护 */
    private Integer violationScore;
}
