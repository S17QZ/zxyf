package com.zxyf.management.controller;

import com.zxyf.management.annotation.Log;
import com.zxyf.management.common.Result;
import com.zxyf.management.dto.ClazzRequest;
import com.zxyf.management.entity.Clazz;
import com.zxyf.management.service.ClazzService;
import com.zxyf.management.vo.ClazzVO;
import com.zxyf.management.vo.PageResult;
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
 * 班级管理接口，统一使用 code=1 成功、code=0 失败。
 * 新增/修改/删除标注 @Log 记录操作日志；查询不标注。
 */
@RestController
@RequestMapping("/clazzs")
@RequiredArgsConstructor
public class ClazzController {

    private final ClazzService clazzService;

    /**
     * 3.1 班级条件分页：name 模糊、begin/end 过滤开班日期（beginDate）、page、pageSize。
     * 列表行包含 masterName 与按当天日期实时计算的 status。
     */
    @GetMapping
    public Result<PageResult<ClazzVO>> page(
            @RequestParam(required = false) String name,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate begin,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize) {
        return Result.success(clazzService.page(name, begin, end, page, pageSize));
    }

    /**
     * 3.2 查询全部班级（不分页，仅基础字段，按 update_time DESC, id DESC）。
     */
    @GetMapping("/list")
    public Result<List<Clazz>> listAll() {
        return Result.success(clazzService.listAll());
    }

    /**
     * 3.3 根据 ID 查询班级（仅基础字段）；不存在返回 code=0, msg="班级不存在"。
     */
    @GetMapping("/{id}")
    public Result<Clazz> getById(@PathVariable("id") Long id) {
        return Result.success(clazzService.getById(id));
    }

    /**
     * 3.4 新增班级，成功 data=null。
     */
    @Log
    @PostMapping
    public Result<Void> add(@RequestBody ClazzRequest request) {
        clazzService.add(request);
        return Result.success();
    }

    /**
     * 3.5 修改班级，请求体同新增 + id，成功 data=null。
     */
    @Log
    @PutMapping
    public Result<Void> update(@RequestBody ClazzRequest request) {
        clazzService.update(request);
        return Result.success();
    }

    /**
     * 3.6 删除班级，成功 data=null；班级下存在学员时返回“该班级下存在学员，无法删除”。
     */
    @Log
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable("id") Long id) {
        clazzService.deleteById(id);
        return Result.success();
    }
}
