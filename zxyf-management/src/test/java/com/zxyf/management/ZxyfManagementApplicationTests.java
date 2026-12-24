package com.zxyf.management;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zxyf.management.entity.Department;
import com.zxyf.management.mapper.DepartmentMapper;
import com.zxyf.management.mapper.EmpMapper;
import com.zxyf.management.mapper.EmpWorkExperienceMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class ZxyfManagementApplicationTests {

    @Autowired
    private DataSource dataSource;

    @Autowired
    private DepartmentMapper departmentMapper;

    @Autowired
    private EmpMapper empMapper;

    @Autowired
    private EmpWorkExperienceMapper empWorkExperienceMapper;

    @Test
    void contextLoadsAndDatabaseConnected() throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            assertNotNull(connection);
            assertTrue(connection.isValid(2));
            assertEquals("zxyf", connection.getCatalog());
        }
        assertTrue(departmentMapper.selectCount(null) >= 0);
        assertTrue(empMapper.selectCount(null) >= 0);
        assertTrue(empWorkExperienceMapper.selectCount(null) >= 0);
    }

    @Test
    void mybatisPlusPaginationIsActive() {
        long total = departmentMapper.selectCount(null);
        Page<Department> page = departmentMapper.selectPage(new Page<>(1, 5),
                new LambdaQueryWrapper<Department>()
                        .orderByDesc(Department::getUpdateTime)
                        .orderByDesc(Department::getId));
        assertEquals(1, page.getCurrent());
        assertEquals(5, page.getSize());
        assertEquals(total, page.getTotal());
        assertEquals(Math.min(5, (int) total), page.getRecords().size());
    }
}
