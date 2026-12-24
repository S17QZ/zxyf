package com.zxyf.management.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zxyf.management.security.JwtUtil;
import com.zxyf.management.security.LoginInterceptor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 登录校验拦截器测试：除 /login 外的接口需要请求头 token，缺失或无效返回 401。
 */
@SpringBootTest
@AutoConfigureMockMvc
class AuthInterceptorTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtUtil jwtUtil;

    @Test
    void protectedEndpointWithoutTokenReturns401() throws Exception {
        MvcResult result = mockMvc.perform(get("/emps"))
                .andExpect(status().isUnauthorized())
                .andReturn();
        JsonNode body = readBody(result);
        assertThat(body.path("code").asInt()).isEqualTo(0);
        assertThat(body.path("msg").asText()).isEqualTo("未登录");
        assertThat(body.path("data").isNull()).isTrue();
    }

    @Test
    void allBusinessEndpointsRequireToken() throws Exception {
        mockMvc.perform(get("/depts")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/emps/list")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/health")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/clazzs")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/students")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/report/empGenderData")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/log/page")).andExpect(status().isUnauthorized());
    }

    @Test
    void invalidAndExpiredTokensReturn401() throws Exception {
        mockMvc.perform(get("/emps").header(LoginInterceptor.TOKEN_HEADER, "not-a-jwt"))
                .andExpect(status().isUnauthorized());

        String expired = jwtUtil.generateToken(1L, "zhangwuji", -60);
        MvcResult expiredResult = mockMvc.perform(get("/emps")
                        .header(LoginInterceptor.TOKEN_HEADER, expired))
                .andExpect(status().isUnauthorized())
                .andReturn();
        assertThat(readBody(expiredResult).path("msg").asText()).isEqualTo("登录已过期，请重新登录");

        String tampered = jwtUtil.generateToken(1L, "zhangwuji") + "x";
        mockMvc.perform(get("/emps").header(LoginInterceptor.TOKEN_HEADER, tampered))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void validTokenAllowsAccess() throws Exception {
        String token = jwtUtil.generateToken(1L, "zhangwuji");
        MvcResult result = mockMvc.perform(get("/depts")
                        .header(LoginInterceptor.TOKEN_HEADER, token))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(readBody(result).path("code").asInt()).isEqualTo(1);
    }

    @Test
    void loginEndpointIsPublic() throws Exception {
        MvcResult result = mockMvc.perform(post("/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"nobodyuser\",\"password\":\"123456\"}"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode body = readBody(result);
        assertThat(body.path("code").asInt()).isEqualTo(0);
        assertThat(body.path("msg").asText()).isEqualTo("用户名或密码错误");
    }

    private JsonNode readBody(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }
}
