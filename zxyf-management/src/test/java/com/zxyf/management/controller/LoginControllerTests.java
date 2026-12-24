package com.zxyf.management.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zxyf.management.entity.Emp;
import com.zxyf.management.mapper.EmpMapper;
import com.zxyf.management.security.JwtUtil;
import com.zxyf.management.security.LoginInterceptor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 登录接口集成测试：POST /login，每个用例事务回滚。
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class LoginControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private EmpMapper empMapper;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtUtil jwtUtil;

    @Test
    void loginSucceedsWithValidCredentialsAndReturnsUsableToken() throws Exception {
        Emp emp = firstEmployee();
        setPassword(emp.getId(), "123456");

        JsonNode response = postLogin("{\"username\":\"" + emp.getUsername() + "\",\"password\":\"123456\"}");
        assertThat(response.path("code").asInt()).isEqualTo(1);
        assertThat(response.path("msg").asText()).isEqualTo("success");
        JsonNode data = response.path("data");
        assertThat(data.path("id").asLong()).isEqualTo(emp.getId());
        assertThat(data.path("username").asText()).isEqualTo(emp.getUsername());
        assertThat(data.path("name").asText()).isEqualTo(emp.getName());
        assertThat(data.has("password")).isFalse();

        String token = data.path("token").asText();
        assertThat(token.split("\\.")).hasSize(3);
        var payload = jwtUtil.parse(token);
        assertThat(payload.id()).isEqualTo(emp.getId());
        assertThat(payload.username()).isEqualTo(emp.getUsername());

        // 登录返回的令牌可以访问受保护接口
        MvcResult protectedResult = mockMvc.perform(get("/emps")
                        .header(LoginInterceptor.TOKEN_HEADER, token))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode protectedBody = objectMapper.readTree(
                protectedResult.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(protectedBody.path("code").asInt()).isEqualTo(1);
    }

    @Test
    void loginFailsWithWrongPasswordOrUnknownUsername() throws Exception {
        Emp emp = firstEmployee();
        setPassword(emp.getId(), "123456");

        JsonNode wrongPassword = postLogin("{\"username\":\"" + emp.getUsername()
                + "\",\"password\":\"wrong-password\"}");
        assertThat(wrongPassword.path("code").asInt()).isEqualTo(0);
        assertThat(wrongPassword.path("msg").asText()).isEqualTo("用户名或密码错误");
        assertThat(wrongPassword.path("data").isNull()).isTrue();

        JsonNode unknownUser = postLogin("{\"username\":\"nobodyuser\",\"password\":\"123456\"}");
        assertThat(unknownUser.path("code").asInt()).isEqualTo(0);
        assertThat(unknownUser.path("msg").asText()).isEqualTo("用户名或密码错误");
    }

    @Test
    void loginValidatesRequiredFields() throws Exception {
        JsonNode emptyPassword = postLogin("{\"username\":\"zhangwuji\",\"password\":\"\"}");
        assertThat(emptyPassword.path("code").asInt()).isEqualTo(0);
        assertThat(emptyPassword.path("msg").asText()).isEqualTo("密码不能为空");

        JsonNode missingUsername = postLogin("{\"password\":\"123456\"}");
        assertThat(missingUsername.path("code").asInt()).isEqualTo(0);
        assertThat(missingUsername.path("msg").asText()).isEqualTo("用户名不能为空");
    }

    @Test
    void loginSupportsPlaintextPasswordForLegacyRows() throws Exception {
        Emp emp = firstEmployee();
        empMapper.update(null, new LambdaUpdateWrapper<Emp>()
                .eq(Emp::getId, emp.getId())
                .set(Emp::getPassword, "123456"));

        JsonNode response = postLogin("{\"username\":\"" + emp.getUsername() + "\",\"password\":\"123456\"}");
        assertThat(response.path("code").asInt()).isEqualTo(1);
        assertThat(response.path("data").path("token").asText()).isNotBlank();
    }

    @Test
    void newEmployeeWithDefaultPasswordCanLogin() throws Exception {
        // 通过新增员工接口创建员工且不传密码，应使用初始密码 123456 并可登录
        String username = "logintest";
        MvcResult created = mockMvc.perform(post("/emps")
                        .header(LoginInterceptor.TOKEN_HEADER, jwtUtil.generateToken(1L, "tester"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"name\":\"登录测试\","
                                + "\"gender\":1,\"phone\":\"13900001234\"}"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode createdBody = objectMapper.readTree(
                created.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(createdBody.path("code").asInt()).isEqualTo(1);

        JsonNode response = postLogin("{\"username\":\"" + username + "\",\"password\":\"123456\"}");
        assertThat(response.path("code").asInt()).isEqualTo(1);
        assertThat(response.path("data").path("name").asText()).isEqualTo("登录测试");
    }

    private Emp firstEmployee() {
        return empMapper.selectList(new LambdaQueryWrapper<Emp>().orderByAsc(Emp::getId)).get(0);
    }

    private void setPassword(Long id, String rawPassword) {
        empMapper.update(null, new LambdaUpdateWrapper<Emp>()
                .eq(Emp::getId, id)
                .set(Emp::getPassword, passwordEncoder.encode(rawPassword)));
    }

    private JsonNode postLogin(String body) throws Exception {
        MvcResult result = mockMvc.perform(post("/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }
}
