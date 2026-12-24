package com.zxyf.management.service;

import com.zxyf.management.vo.OperateLogVO;
import com.zxyf.management.vo.PageResult;

public interface OperateLogService {

    /**
     * 操作日志分页：按 operate_time DESC, id DESC，operateEmpName 关联 emp.name。
     */
    PageResult<OperateLogVO> page(Integer page, Integer pageSize);
}
