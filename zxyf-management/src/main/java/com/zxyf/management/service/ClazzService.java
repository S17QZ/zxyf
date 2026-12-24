package com.zxyf.management.service;

import com.zxyf.management.dto.ClazzRequest;
import com.zxyf.management.entity.Clazz;
import com.zxyf.management.vo.ClazzVO;
import com.zxyf.management.vo.PageResult;

import java.time.LocalDate;
import java.util.List;

public interface ClazzService {

    /**
     * 条件分页：name 模糊、begin/end 过滤开班日期（beginDate）。
     */
    PageResult<ClazzVO> page(String name, LocalDate begin, LocalDate end, Integer page, Integer pageSize);

    /**
     * 查询全部班级（基础字段，按 update_time DESC, id DESC）。
     */
    List<Clazz> listAll();

    /**
     * 根据 ID 查询班级（基础字段），不存在抛业务异常“班级不存在”。
     */
    Clazz getById(Long id);

    void add(ClazzRequest request);

    void update(ClazzRequest request);

    void deleteById(Long id);

    long count();
}
