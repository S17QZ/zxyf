package com.zxyf.management.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 操作日志实体，对应 operate_log 表。
 */
@Data
@TableName("operate_log")
public class OperateLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 操作员工 ID（emp.id） */
    private Long operateEmpId;

    private LocalDateTime operateTime;

    /** 操作 Controller 全类名 */
    private String className;

    private String methodName;

    private String methodParams;

    private String returnValue;

    /** 耗时（毫秒） */
    private Long costTime;
}
