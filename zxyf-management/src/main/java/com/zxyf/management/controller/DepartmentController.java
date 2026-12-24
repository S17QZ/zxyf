package com.zxyf.management.controller;

import com.zxyf.management.annotation.Log;
import com.zxyf.management.common.Result;
import com.zxyf.management.entity.Department;
import com.zxyf.management.service.DepartmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 部门管理接口，统一使用 code=1 表示成功、code=0 表示失败。
 */
@RestController
@RequestMapping("/depts")
@RequiredArgsConstructor
public class DepartmentController {

    private final DepartmentService departmentService;

    /**
     * 查询全部部门（不分页，按最后修改时间倒序）。
     */
    @GetMapping
    public Result<List<Department>> list() {
        return Result.success(departmentService.list());
    }

    /**
     * 根据 ID 查询部门（编辑时回显）。
     */
    @GetMapping("/{id}")
    public Result<Department> getById(@PathVariable("id") Long id) {
        return Result.success(departmentService.getById(id));
    }

    /**
     * 新增部门，请求体：{"name": "教研部"}。
     */
    @Log
    @PostMapping
    public Result<Void> add(@Valid @RequestBody Department department) {
        departmentService.add(department);
        return Result.success();
    }

    /**
     * 修改部门，请求体：{"id": 1, "name": "教研部"}。
     */
    @Log
    @PutMapping
    public Result<Void> update(@Valid @RequestBody Department department) {
        departmentService.update(department);
        return Result.success();
    }

    /**
     * 删除部门，按接口样例使用查询参数：DELETE /depts?id=1。
     */
    @Log
    @DeleteMapping
    public Result<Void> delete(@RequestParam("id") Long id) {
        departmentService.deleteById(id);
        return Result.success();
    }

    /**
     * 兼容说明中的“路径参数”写法：DELETE /depts/1。
     */
    @Log
    @DeleteMapping("/{id}")
    public Result<Void> deleteByPath(@PathVariable("id") Long id) {
        departmentService.deleteById(id);
        return Result.success();
    }
}
