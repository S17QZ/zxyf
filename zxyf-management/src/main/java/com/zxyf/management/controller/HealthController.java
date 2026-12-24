package com.zxyf.management.controller;

import com.zxyf.management.common.Result;
import com.zxyf.management.service.ClazzService;
import com.zxyf.management.service.DepartmentService;
import com.zxyf.management.service.EmpService;
import com.zxyf.management.service.EmpWorkExperienceService;
import com.zxyf.management.service.StudentService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/health")
@RequiredArgsConstructor
public class HealthController {

    private final DepartmentService departmentService;
    private final EmpService empService;
    private final EmpWorkExperienceService empWorkExperienceService;
    private final ClazzService clazzService;
    private final StudentService studentService;

    @GetMapping
    public Result<HealthInfo> health() {
        HealthInfo info = new HealthInfo(
                "UP",
                "zxyf",
                departmentService.count(),
                empService.count(),
                empWorkExperienceService.count(),
                clazzService.count(),
                studentService.count()
        );
        return Result.success(info);
    }

    public record HealthInfo(
            String status,
            String database,
            long departmentCount,
            long empCount,
            long empWorkExperienceCount,
            long clazzCount,
            long studentCount
    ) {
    }
}
