package com.zxyf.management.service.impl;

import com.zxyf.management.mapper.EmpWorkExperienceMapper;
import com.zxyf.management.service.EmpWorkExperienceService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class EmpWorkExperienceServiceImpl implements EmpWorkExperienceService {

    private final EmpWorkExperienceMapper empWorkExperienceMapper;

    @Override
    public long count() {
        return empWorkExperienceMapper.selectCount(null);
    }
}
