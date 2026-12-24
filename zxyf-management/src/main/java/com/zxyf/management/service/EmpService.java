package com.zxyf.management.service;

import com.zxyf.management.dto.EmpRequest;
import com.zxyf.management.vo.EmpVO;
import com.zxyf.management.vo.PageResult;

import java.time.LocalDate;
import java.util.List;

public interface EmpService {

    PageResult<EmpVO> page(String name, Integer gender, LocalDate begin, LocalDate end,
                           Integer page, Integer pageSize);

    List<EmpVO> listAll();

    EmpVO getDetail(Long id);

    void add(EmpRequest request);

    void update(EmpRequest request);

    void deleteByIds(List<Long> ids);

    long count();
}
