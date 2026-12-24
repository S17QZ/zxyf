package com.zxyf.management.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.zxyf.management.common.BizException;
import com.zxyf.management.entity.Department;
import com.zxyf.management.mapper.DepartmentMapper;
import com.zxyf.management.service.DepartmentService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class DepartmentServiceImpl implements DepartmentService {

    private final DepartmentMapper departmentMapper;

    @Override
    public List<Department> list() {
        return departmentMapper.selectList(new LambdaQueryWrapper<Department>()
                .orderByDesc(Department::getUpdateTime)
                .orderByDesc(Department::getId));
    }

    @Override
    public Department getById(Long id) {
        Department department = departmentMapper.selectById(requireId(id));
        if (department == null) {
            throw new BizException("部门不存在");
        }
        return department;
    }

    @Override
    @Transactional
    public void add(Department department) {
        String name = normalizeName(department == null ? null : department.getName());
        if (countByName(name) > 0) {
            throw new BizException("部门名称已存在");
        }
        Department entity = new Department();
        entity.setName(name);
        try {
            departmentMapper.insert(entity);
        } catch (DuplicateKeyException e) {
            // 并发新增同名部门时，由数据库唯一索引兜底
            throw new BizException("部门名称已存在");
        }
    }

    @Override
    @Transactional
    public void update(Department department) {
        if (department == null) {
            throw new BizException("请求参数不能为空");
        }
        Long id = requireId(department.getId());
        String name = normalizeName(department.getName());
        if (departmentMapper.selectById(id) == null) {
            throw new BizException("部门不存在");
        }
        if (countByNameExcludeId(name, id) > 0) {
            throw new BizException("部门名称已存在");
        }
        try {
            // 只更新部门名称，update_time 由数据库的 ON UPDATE CURRENT_TIMESTAMP 自动刷新
            int rows = departmentMapper.update(null, new LambdaUpdateWrapper<Department>()
                    .eq(Department::getId, id)
                    .set(Department::getName, name));
            if (rows == 0) {
                throw new BizException("部门不存在");
            }
        } catch (DuplicateKeyException e) {
            throw new BizException("部门名称已存在");
        }
    }

    @Override
    @Transactional
    public void deleteById(Long id) {
        if (departmentMapper.deleteById(requireId(id)) == 0) {
            throw new BizException("部门不存在");
        }
    }

    @Override
    public long count() {
        return departmentMapper.selectCount(null);
    }

    private long countByName(String name) {
        return departmentMapper.selectCount(new LambdaQueryWrapper<Department>()
                .eq(Department::getName, name));
    }

    private long countByNameExcludeId(String name, Long id) {
        return departmentMapper.selectCount(new LambdaQueryWrapper<Department>()
                .eq(Department::getName, name)
                .ne(Department::getId, id));
    }

    private Long requireId(Long id) {
        if (id == null) {
            throw new BizException("部门ID不能为空");
        }
        return id;
    }

    private String normalizeName(String name) {
        if (name == null) {
            throw new BizException("部门名称不能为空");
        }
        String trimmed = name.trim();
        if (trimmed.isEmpty()) {
            throw new BizException("部门名称不能为空");
        }
        if (trimmed.length() < 2 || trimmed.length() > 10) {
            throw new BizException("部门名称长度必须为2-10位");
        }
        return trimmed;
    }
}
