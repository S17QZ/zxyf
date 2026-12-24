package com.zxyf.management.vo;

import java.util.List;

/**
 * 员工职位统计：jobList 与 dataList 一一对应。
 * jobList 固定为 [教研主管, 学工主管, 其他, 班主任, 咨询师, 讲师]。
 */
public record JobDataVO(List<String> jobList, List<Long> dataList) {
}
