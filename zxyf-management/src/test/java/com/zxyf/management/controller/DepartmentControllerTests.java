package com.zxyf.management.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zxyf.management.entity.Department;
import com.zxyf.management.mapper.DepartmentMapper;
import com.zxyf.management.security.JwtUtil;
import com.zxyf.management.security.LoginInterceptor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 部门管理 5 个接口的集成测试，每个用例结束后回滚数据库变更。
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class DepartmentControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private DepartmentMapper departmentMapper;

    @Autowired
    private JwtUtil jwtUtil;

    private String token;

    @BeforeEach
    void initToken() {
        token = jwtUtil.generateToken(1L, "tester");
    }

    /** 统一为部门接口请求携带登录令牌 */
    private ResultActions perform(MockHttpServletRequestBuilder builder) throws Exception {
        return mockMvc.perform(builder.header(LoginInterceptor.TOKEN_HEADER, token));
    }

    @Test
    void listReturnsAllDepartmentsInLastModifiedDescOrder() throws Exception {
        perform(get("/depts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1))
                .andExpect(jsonPath("$.msg").value("success"))
                .andExpect(jsonPath("$.message").doesNotExist())
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data[0].id").isNumber())
                .andExpect(jsonPath("$.data[0].name").isString())
                .andExpect(jsonPath("$.data[0].createTime").isString())
                .andExpect(jsonPath("$.data[0].updateTime").isString())
                .andExpect(jsonPath("$.data[0].departmentName").doesNotExist());

        var departments = findAll();
        assertEquals(count(), departments.size());
        for (int i = 1; i < departments.size(); i++) {
            assertFalse(departments.get(i - 1).getUpdateTime().isBefore(departments.get(i).getUpdateTime()),
                    "部门列表应按最后修改时间倒序");
        }
    }

    @Test
    void getByIdReturnsDepartmentAndNotFoundUsesCodeZero() throws Exception {
        Department existing = findAll().get(0);
        perform(get("/depts/{id}", existing.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1))
                .andExpect(jsonPath("$.msg").value("success"))
                .andExpect(jsonPath("$.data.id").value(existing.getId().intValue()))
                .andExpect(jsonPath("$.data.name").value(existing.getName()));

        perform(get("/depts/{id}", 999999))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.msg").value("部门不存在"))
                .andExpect(jsonPath("$.data").isEmpty());
    }

    @Test
    void addDepartmentValidatesNameLengthAndUniqueness() throws Exception {
        perform(post("/depts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", "接口测试部"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1))
                .andExpect(jsonPath("$.msg").value("success"))
                .andExpect(jsonPath("$.data").isEmpty());

        Department created = findAll().stream()
                .filter(department -> "接口测试部".equals(department.getName()))
                .findFirst()
                .orElseThrow();
        assertNotNull(created.getCreateTime());
        assertNotNull(created.getUpdateTime());

        String existingName = findAll().stream()
                .filter(department -> !"接口测试部".equals(department.getName()))
                .findFirst()
                .orElseThrow()
                .getName();
        perform(post("/depts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", existingName))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.msg").value("部门名称已存在"))
                .andExpect(jsonPath("$.data").isEmpty());

        perform(post("/depts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"A\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.msg").value("部门名称长度必须为2-10位"));

        perform(post("/depts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"  \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.msg").value("部门名称不能为空"));

        // 去掉首尾空格后只剩 1 位，业务层仍需拦截
        perform(post("/depts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\" a \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.msg").value("部门名称长度必须为2-10位"));
    }

    @Test
    void addDepartmentTrimsNameBeforeLengthValidation() throws Exception {
        // 原始字符串超过 10 位，但去除首尾空格后长度为 5，应按 trim 后的名称校验并保存
        String rawName = "         研发测试部         ";
        perform(post("/depts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", rawName))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1))
                .andExpect(jsonPath("$.msg").value("success"))
                .andExpect(jsonPath("$.data").isEmpty());

        assertTrue(findAll().stream()
                .anyMatch(department -> "研发测试部".equals(department.getName())));
    }

    @Test
    void addDepartmentWithTextPlainContentTypeReturnsFriendlyMessage() throws Exception {
        perform(post("/depts")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("{\"name\":\"安保部\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.msg").value("请求体格式错误，请将 Content-Type 设置为 application/json"))
                .andExpect(jsonPath("$.data").isEmpty());
    }

    @Test
    void updateDepartmentChangesNameAndRefreshesUpdateTime() throws Exception {
        Department target = findAll().get(0);
        String newName = "测试改名部";

        perform(put("/depts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("id", target.getId(), "name", newName))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1))
                .andExpect(jsonPath("$.msg").value("success"))
                .andExpect(jsonPath("$.data").isEmpty());

        Department updated = findById(target.getId());
        assertEquals(newName, updated.getName());
        assertTrue(updated.getUpdateTime().isAfter(target.getUpdateTime()));

        // 修改后应排到列表第一位
        perform(get("/depts"))
                .andExpect(jsonPath("$.code").value(1))
                .andExpect(jsonPath("$.data[0].id").value(target.getId().intValue()))
                .andExpect(jsonPath("$.data[0].name").value(newName));

        Department other = findAll().stream()
                .filter(department -> !department.getId().equals(target.getId()))
                .findFirst()
                .orElseThrow();
        perform(put("/depts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("id", target.getId(), "name", other.getName()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.msg").value("部门名称已存在"));

        perform(put("/depts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":999999,\"name\":\"测试部门\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.msg").value("部门不存在"));

        perform(put("/depts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"测试部门\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.msg").value("部门ID不能为空"));
    }

    @Test
    void deleteDepartmentSupportsQueryParamAndPathParam() throws Exception {
        Long queryDeleteId = createDepartment("待删除部门甲");
        Long pathDeleteId = createDepartment("待删除部门乙");

        // 接口样例写法：DELETE /depts?id=1
        perform(delete("/depts").param("id", String.valueOf(queryDeleteId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1))
                .andExpect(jsonPath("$.msg").value("success"))
                .andExpect(jsonPath("$.data").isEmpty());
        assertNull(findById(queryDeleteId));

        // 兼容“路径参数”写法：DELETE /depts/1
        perform(delete("/depts/{id}", pathDeleteId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1))
                .andExpect(jsonPath("$.msg").value("success"));
        assertNull(findById(pathDeleteId));

        perform(delete("/depts").param("id", "999999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.msg").value("部门不存在"));

        perform(delete("/depts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.msg").value("缺少必填参数: id"));
    }

    private Long createDepartment(String name) throws Exception {
        perform(post("/depts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", name))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1));
        return findAll().stream()
                .filter(department -> name.equals(department.getName()))
                .findFirst()
                .orElseThrow()
                .getId();
    }

    private List<Department> findAll() {
        return departmentMapper.selectList(new LambdaQueryWrapper<Department>()
                .orderByDesc(Department::getUpdateTime)
                .orderByDesc(Department::getId));
    }

    private Department findById(Long id) {
        return departmentMapper.selectById(id);
    }

    private long count() {
        return departmentMapper.selectCount(null);
    }
}
