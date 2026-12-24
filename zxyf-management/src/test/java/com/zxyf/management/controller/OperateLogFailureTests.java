package com.zxyf.management.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zxyf.management.entity.Department;
import com.zxyf.management.entity.OperateLog;
import com.zxyf.management.mapper.DepartmentMapper;
import com.zxyf.management.mapper.OperateLogMapper;
import com.zxyf.management.security.JwtUtil;
import com.zxyf.management.security.LoginInterceptor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 操作日志入库失败时的降级行为测试：使用 @MockBean 替换 OperateLogMapper 并让其 insert 抛异常，
 * 验证日志失败只打印 warn、不影响主业务响应，也不会吞掉/掩盖原始业务异常。
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class OperateLogFailureTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private DepartmentMapper departmentMapper;

    @MockBean
    private OperateLogMapper operateLogMapper;

    private String token;

    @BeforeEach
    void initToken() {
        token = jwtUtil.generateToken(1L, "tester");
        doThrow(new RuntimeException("模拟日志入库失败")).when(operateLogMapper).insert(any(OperateLog.class));
    }

    @Test
    void logInsertFailureDoesNotAffectSuccessfulBusinessResponse() throws Exception {
        long before = departmentMapper.selectCount(null);

        JsonNode response = postJson(post("/depts"), Map.of("name", "日志失败测试部"));

        // 主业务仍成功：code=1、msg=success、data=null，且部门已真实落库
        assertThat(response.path("code").asInt()).isEqualTo(1);
        assertThat(response.path("msg").asText()).isEqualTo("success");
        assertThat(response.path("data").isNull()).isTrue();
        assertThat(departmentMapper.selectCount(null)).isEqualTo(before + 1);
        Department created = departmentMapper.selectOne(new LambdaQueryWrapper<Department>()
                .eq(Department::getName, "日志失败测试部"));
        assertThat(created).isNotNull();
        // 切面确实尝试写日志（失败被 catch 并 warn）
        verify(operateLogMapper, atLeastOnce()).insert(any(OperateLog.class));
    }

    @Test
    void logInsertFailureDoesNotMaskBusinessException() throws Exception {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("id", 999999L);
        payload.put("name", "不存在的班级");
        payload.put("beginDate", LocalDate.now().toString());
        payload.put("endDate", LocalDate.now().plusDays(1).toString());

        JsonNode response = postJson(put("/clazzs"), payload);

        // 原始业务异常仍由 GlobalExceptionHandler 转为 code=0 + 业务文案，而不是“服务器内部错误”
        assertThat(response.path("code").asInt()).isEqualTo(0);
        assertThat(response.path("msg").asText()).isEqualTo("班级不存在");
        assertThat(response.path("data").isNull()).isTrue();
        verify(operateLogMapper, atLeastOnce()).insert(any(OperateLog.class));
    }

    private JsonNode postJson(MockHttpServletRequestBuilder builder, Map<String, Object> payload) throws Exception {
        MvcResult result = mockMvc.perform(builder
                        .header(LoginInterceptor.TOKEN_HEADER, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }
}
