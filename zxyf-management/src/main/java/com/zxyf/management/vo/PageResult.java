package com.zxyf.management.vo;

import java.util.List;

/**
 * 分页响应数据：员工列表查询返回 {total, rows}。
 */
public record PageResult<T>(long total, List<T> rows) {
}
