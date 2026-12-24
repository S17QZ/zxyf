package com.zxyf.management.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zxyf.management.mapper.ClazzMapper;
import com.zxyf.management.mapper.DepartmentMapper;
import com.zxyf.management.mapper.EmpMapper;
import com.zxyf.management.mapper.EmpWorkExperienceMapper;
import com.zxyf.management.mapper.StudentMapper;
import com.zxyf.management.security.JwtUtil;
import com.zxyf.management.security.LoginInterceptor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 健康检查接口测试：在原有字段后追加 clazzCount、studentCount，且仍需要登录。
 */
@SpringBootTest
@AutoConfigureMockMvc
class HealthControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private DepartmentMapper departmentMapper;

    @Autowired
    private EmpMapper empMapper;

    @Autowired
    private EmpWorkExperienceMapper empWorkExperienceMapper;

    @Autowired
    private ClazzMapper clazzMapper;

    @Autowired
    private StudentMapper studentMapper;

    private String token;

    @BeforeEach
    void initToken() {
        token = jwtUtil.generateToken(1L, "tester");
    }

    @Test
    void healthReturnsExistingFieldsPlusClazzAndStudentCounts() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/health").header(LoginInterceptor.TOKEN_HEADER, token))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(body.path("code").asInt()).isEqualTo(1);
        assertThat(body.path("msg").asText()).isEqualTo("success");
        JsonNode data = body.path("data");
        for (String field : new String[]{"status", "database", "departmentCount", "empCount",
                "empWorkExperienceCount", "clazzCount", "studentCount"}) {
            assertThat(data.has(field)).as("健康检查应包含字段 %s", field).isTrue();
        }
        assertThat(data.path("status").asText()).isEqualTo("UP");
        assertThat(data.path("database").asText()).isEqualTo("zxyf");
        assertThat(data.path("departmentCount").asLong()).isEqualTo(departmentMapper.selectCount(null));
        assertThat(data.path("empCount").asLong()).isEqualTo(empMapper.selectCount(null));
        assertThat(data.path("empWorkExperienceCount").asLong())
                .isEqualTo(empWorkExperienceMapper.selectCount(null));
        assertThat(data.path("clazzCount").asLong()).isEqualTo(clazzMapper.selectCount(null));
        assertThat(data.path("studentCount").asLong()).isEqualTo(studentMapper.selectCount(null));
        // 团队种子数据：3 个班级、8 名学员（若数据库被额外数据修改，以上数据库计数仍为准）
        assertThat(data.path("clazzCount").asLong()).isGreaterThanOrEqualTo(3);
        assertThat(data.path("studentCount").asLong()).isGreaterThanOrEqualTo(8);
    }

    @Test
    void healthRequiresToken() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/health"))
                .andExpect(status().isUnauthorized())
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(body.path("code").asInt()).isEqualTo(0);
        assertThat(body.path("msg").asText()).isEqualTo("未登录");
    }
}
