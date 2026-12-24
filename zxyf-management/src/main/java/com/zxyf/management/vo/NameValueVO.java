package com.zxyf.management.vo;

/**
 * 图表数据项：{name, value}，用于员工性别、学员学历统计。
 */
public record NameValueVO(String name, long value) {
}
