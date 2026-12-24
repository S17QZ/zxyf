package com.zxyf.management.controller;

import com.zxyf.management.common.Result;
import com.zxyf.management.service.OperateLogService;
import com.zxyf.management.vo.OperateLogVO;
import com.zxyf.management.vo.PageResult;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 操作日志查询接口，仅查询，不记录操作日志。
 */
@RestController
@RequestMapping("/log")
@RequiredArgsConstructor
public class OperateLogController {

    private final OperateLogService operateLogService;

    /**
     * 5.5 操作日志分页：{"total": n, "rows": [...]}，按 operate_time DESC, id DESC。
     * 说明：成功响应 msg 统一为 "success"。
     */
    @GetMapping("/page")
    public Result<PageResult<OperateLogVO>> page(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize) {
        return Result.success(operateLogService.page(page, pageSize));
    }
}
