package com.zxyf.management.service;

import com.zxyf.management.entity.Department;

import java.util.List;

public interface DepartmentService {

    List<Department> list();

    Department getById(Long id);

    void add(Department department);

    void update(Department department);

    void deleteById(Long id);

    long count();
}
