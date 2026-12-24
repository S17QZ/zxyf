package com.zxyf.management.controller;

import com.zxyf.management.annotation.Log;
import com.zxyf.management.common.Result;
import com.zxyf.management.dto.StudentRequest;
import com.zxyf.management.entity.Student;
import com.zxyf.management.service.StudentService;
import com.zxyf.management.vo.PageResult;
import com.zxyf.management.vo.StudentVO;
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
 * 学员管理接口，统一使用 code=1 成功、code=0 失败。
 * 新增/修改/批量删除/违纪处理标注 @Log 记录操作日志；查询不标注。
 */
@RestController
@RequestMapping("/students")
@RequiredArgsConstructor
public class StudentController {

    private final StudentService studentService;

    /**
     * 4.1 学员条件分页：name 模糊、degree 精确、clazzId 精确、page、pageSize。
     * 列表行包含 clazzName（未分班或查不到为 null）。
     */
    @GetMapping
    public Result<PageResult<StudentVO>> page(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) Integer degree,
            @RequestParam(required = false) Long clazzId,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize) {
        return Result.success(studentService.page(name, degree, clazzId, page, pageSize));
    }

    /**
     * 4.2 根据 ID 查询学员详情（不含 clazzName）；不存在返回 code=0, msg="学员不存在"。
     */
    @GetMapping("/{id}")
    public Result<Student> getDetail(@PathVariable("id") Long id) {
        return Result.success(studentService.getDetail(id));
    }

    /**
     * 4.3 新增学员，成功 data=null；violationCount/violationScore 默认 0，isCollege 未传默认 0。
     */
    @Log
    @PostMapping
    public Result<Void> add(@RequestBody StudentRequest request) {
        studentService.add(request);
        return Result.success();
    }

    /**
     * 4.4 修改学员，请求体同新增 + id，成功 data=null；violationCount/violationScore 忽略。
     */
    @Log
    @PutMapping
    public Result<Void> update(@RequestBody StudentRequest request) {
        studentService.update(request);
        return Result.success();
    }

    /**
     * 4.5 批量删除学员：DELETE /students/1,2,3；不存在的 id 忽略，成功 data=null。
     */
    @Log
    @DeleteMapping("/{ids}")
    public Result<Void> delete(@PathVariable("ids") List<Long> ids) {
        studentService.deleteByIds(ids);
        return Result.success();
    }

    /**
     * 4.6 违纪处理：violation_count + 1、violation_score + score；成功 data=null。
     */
    @Log
    @PutMapping("/violation/{id}/{score}")
    public Result<Void> violation(@PathVariable("id") Long id, @PathVariable("score") Integer score) {
        studentService.handleViolation(id, score);
        return Result.success();
    }
}
