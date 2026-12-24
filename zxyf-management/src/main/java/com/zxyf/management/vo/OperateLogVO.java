package com.zxyf.management.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 操作日志分页行：基础字段 + operateEmpName（按 operate_emp_id 查 emp.name，查不到为 null）。
 */
@Data
public class OperateLogVO {

    private Long id;

    private Long operateEmpId;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime operateTime;

    private String className;

    private String methodName;

    private String methodParams;

    private String returnValue;

    /** 耗时（毫秒） */
    private Long costTime;

    private String operateEmpName;
}
