package com.zxyf.management.service;

import com.zxyf.management.dto.StudentRequest;
import com.zxyf.management.entity.Student;
import com.zxyf.management.vo.PageResult;
import com.zxyf.management.vo.StudentVO;

import java.util.List;

public interface StudentService {

    /**
     * 条件分页：name 模糊、degree 精确、clazzId 精确。
     */
    PageResult<StudentVO> page(String name, Integer degree, Long clazzId, Integer page, Integer pageSize);

    /**
     * 根据 ID 查询学员详情（不含 clazzName），不存在抛业务异常“学员不存在”。
     */
    Student getDetail(Long id);

    void add(StudentRequest request);

    void update(StudentRequest request);

    /**
     * 批量删除：不存在的 id 忽略。
     */
    void deleteByIds(List<Long> ids);

    /**
     * 违纪处理：违纪次数 +1、违纪扣分 +score。
     */
    void handleViolation(Long id, Integer score);

    long count();
}
