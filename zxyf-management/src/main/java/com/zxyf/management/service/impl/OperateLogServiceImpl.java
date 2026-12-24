package com.zxyf.management.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zxyf.management.common.BizException;
import com.zxyf.management.entity.Emp;
import com.zxyf.management.entity.OperateLog;
import com.zxyf.management.mapper.EmpMapper;
import com.zxyf.management.mapper.OperateLogMapper;
import com.zxyf.management.service.OperateLogService;
import com.zxyf.management.vo.OperateLogVO;
import com.zxyf.management.vo.PageResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OperateLogServiceImpl implements OperateLogService {

    private static final int DEFAULT_PAGE = 1;
    private static final int DEFAULT_PAGE_SIZE = 10;

    private final OperateLogMapper operateLogMapper;
    private final EmpMapper empMapper;

    @Override
    public PageResult<OperateLogVO> page(Integer page, Integer pageSize) {
        int pageNum = page == null ? DEFAULT_PAGE : page;
        int size = pageSize == null ? DEFAULT_PAGE_SIZE : pageSize;
        if (pageNum < 1 || size < 1) {
            throw new BizException("分页参数必须大于0");
        }
        Page<OperateLog> result = operateLogMapper.selectPage(new Page<>(pageNum, size),
                new LambdaQueryWrapper<OperateLog>()
                        .orderByDesc(OperateLog::getOperateTime)
                        .orderByDesc(OperateLog::getId));
        Map<Long, String> empNames = loadEmpNames(result.getRecords());
        List<OperateLogVO> rows = new ArrayList<>();
        for (OperateLog log : result.getRecords()) {
            rows.add(toVO(log, empNames));
        }
        return new PageResult<>(result.getTotal(), rows);
    }

    private Map<Long, String> loadEmpNames(List<OperateLog> logs) {
        Set<Long> empIds = logs.stream()
                .map(OperateLog::getOperateEmpId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (empIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, String> names = new HashMap<>();
        for (Emp emp : empMapper.selectBatchIds(empIds)) {
            names.put(emp.getId(), emp.getName());
        }
        return names;
    }

    private OperateLogVO toVO(OperateLog log, Map<Long, String> empNames) {
        OperateLogVO vo = new OperateLogVO();
        vo.setId(log.getId());
        vo.setOperateEmpId(log.getOperateEmpId());
        vo.setOperateTime(log.getOperateTime());
        vo.setClassName(log.getClassName());
        vo.setMethodName(log.getMethodName());
        vo.setMethodParams(log.getMethodParams());
        vo.setReturnValue(log.getReturnValue());
        vo.setCostTime(log.getCostTime());
        vo.setOperateEmpName(log.getOperateEmpId() == null ? null : empNames.get(log.getOperateEmpId()));
        return vo;
    }
}
