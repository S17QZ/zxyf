package com.zxyf.management.vo;

import java.util.List;

/**
 * 班级人数统计：clazzList 为全部班级名称（按 clazz.id 升序），dataList 为对应学员人数（含 0）。
 */
public record StudentCountDataVO(List<String> clazzList, List<Long> dataList) {
}
