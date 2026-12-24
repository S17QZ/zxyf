package com.zxyf.management.controller;

import com.zxyf.management.annotation.Log;
import com.zxyf.management.common.Result;
import com.zxyf.management.dto.EmpRequest;
import com.zxyf.management.service.EmpService;
import com.zxyf.management.vo.EmpVO;
import com.zxyf.management.vo.PageResult;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * 员工管理接口，统一使用 code=1 成功、code=0 失败。
 */
@RestController
@RequestMapping("/emps")
@RequiredArgsConstructor
public class EmpController {

    private final EmpService empService;

    /**
     * 2.1 员工列表查询：条件分页。
     * GET /emps?name=张&gender=1&begin=2007-09-01&end=2022-09-01&page=1&pageSize=10
     */
    @GetMapping
    public Result<PageResult<EmpVO>> page(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) Integer gender,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate begin,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize) {
        return Result.success(empService.page(name, gender, begin, end, page, pageSize));
    }

    /**
     * 2.2 删除员工（批量）：DELETE /emps?ids=1,2,3。
     */
    @Log
    @DeleteMapping
    public Result<Void> delete(@RequestParam("ids") List<Long> ids) {
        empService.deleteByIds(ids);
        return Result.success();
    }

    /**
     * 2.3 添加员工。
     */
    @Log
    @PostMapping
    public Result<Void> add(@Valid @RequestBody EmpRequest request) {
        empService.add(request);
        return Result.success();
    }

    /**
     * 2.4 根据 ID 查询员工（含工作经历）。
     */
    @GetMapping("/{id}")
    public Result<EmpVO> getById(@PathVariable("id") Long id) {
        return Result.success(empService.getDetail(id));
    }

    /**
     * 2.5 修改员工。
     */
    @Log
    @PutMapping
    public Result<Void> update(@Valid @RequestBody EmpRequest request) {
        empService.update(request);
        return Result.success();
    }

    /**
     * 2.6 查询全部员工。
     */
    @GetMapping("/list")
    public Result<List<EmpVO>> listAll() {
        return Result.success(empService.listAll());
    }
}
