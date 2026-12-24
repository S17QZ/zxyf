package com.zxyf.management.controller;

import com.zxyf.management.common.Result;
import com.zxyf.management.service.ReportService;
import com.zxyf.management.vo.JobDataVO;
import com.zxyf.management.vo.NameValueVO;
import com.zxyf.management.vo.StudentCountDataVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 数据统计接口，仅查询，不记录操作日志。
 */
@RestController
@RequestMapping("/report")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    /**
     * 5.1 员工性别统计：[{name:"男性员工", value:n}, {name:"女性员工", value:m}]，仅返回有数据的性别，男在前、女在后。
     */
    @GetMapping("/empGenderData")
    public Result<List<NameValueVO>> empGenderData() {
        return Result.success(reportService.empGenderData());
    }

    /**
     * 5.2 员工职位统计：jobList 固定 6 项，dataList 一一对应。
     */
    @GetMapping("/empJobData")
    public Result<JobDataVO> empJobData() {
        return Result.success(reportService.empJobData());
    }

    /**
     * 5.3 学员学历统计：按 1→6 顺序仅返回有数据的学历，未知/空学历归入“其他”最后。
     */
    @GetMapping("/studentDegreeData")
    public Result<List<NameValueVO>> studentDegreeData() {
        return Result.success(reportService.studentDegreeData());
    }

    /**
     * 5.4 班级人数统计：全部班级按 id 升序（含 0 人），dataList 为对应学员数。
     */
    @GetMapping("/studentCountData")
    public Result<StudentCountDataVO> studentCountData() {
        return Result.success(reportService.studentCountData());
    }
}
