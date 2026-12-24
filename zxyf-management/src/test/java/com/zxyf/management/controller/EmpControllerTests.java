package com.zxyf.management.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zxyf.management.entity.Department;
import com.zxyf.management.entity.Emp;
import com.zxyf.management.entity.EmpWorkExperience;
import com.zxyf.management.config.OssProperties;
import com.zxyf.management.mapper.DepartmentMapper;
import com.zxyf.management.mapper.EmpMapper;
import com.zxyf.management.mapper.EmpWorkExperienceMapper;
import com.zxyf.management.security.JwtUtil;
import com.zxyf.management.security.LoginInterceptor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 员工管理 6 个接口的集成测试，每个用例事务回滚。
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class EmpControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private EmpMapper empMapper;

    @Autowired
    private EmpWorkExperienceMapper empWorkExperienceMapper;

    @Autowired
    private DepartmentMapper departmentMapper;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private OssProperties ossProperties;

    private String token;

    @BeforeEach
    void initToken() {
        token = jwtUtil.generateToken(1L, "tester");
    }

    @Test
    void listPageSupportsPaginationAndConditionFilters() throws Exception {
        Emp seed = firstEmployee();
        long total = empMapper.selectCount(null);

        JsonNode page = call(get("/emps").param("page", "1").param("pageSize", "5"));
        assertThat(page.path("code").asInt()).isEqualTo(1);
        assertThat(page.path("msg").asText()).isEqualTo("success");
        assertThat(page.path("data").path("total").asLong()).isEqualTo(total);
        JsonNode rows = page.path("data").path("rows");
        assertThat(rows.isArray()).isTrue();
        assertThat(rows.size()).isEqualTo((int) Math.min(5, total));
        assertThat(rows.get(0).has("exprList")).isFalse();
        assertThat(rows.get(0).path("username").isTextual()).isTrue();
        assertThat(rows.get(0).path("deptName").isTextual()).isTrue();
        for (int i = 1; i < rows.size(); i++) {
            LocalDateTime previous = LocalDateTime.parse(rows.get(i - 1).path("updateTime").asText());
            LocalDateTime current = LocalDateTime.parse(rows.get(i).path("updateTime").asText());
            assertThat(previous).isAfterOrEqualTo(current);
        }

        // 姓名模糊查询
        JsonNode byName = call(get("/emps")
                .param("name", seed.getName())
                .param("page", "1")
                .param("pageSize", "100"));
        assertThat(byName.path("code").asInt()).isEqualTo(1);
        assertThat(byName.path("data").path("total").asLong()).isGreaterThanOrEqualTo(1);
        boolean containsSeed = false;
        for (JsonNode row : byName.path("data").path("rows")) {
            assertThat(row.path("name").asText()).contains(seed.getName());
            if (row.path("id").asLong() == seed.getId()) {
                containsSeed = true;
            }
        }
        assertThat(containsSeed).isTrue();

        // 性别精确查询
        int seedGenderCode = "女".equals(seed.getGender()) ? 2 : 1;
        JsonNode byGender = call(get("/emps")
                .param("gender", String.valueOf(seedGenderCode))
                .param("page", "1")
                .param("pageSize", "100"));
        long expectedGenderTotal = empMapper.selectCount(new LambdaQueryWrapper<Emp>()
                .eq(Emp::getGender, seed.getGender()));
        assertThat(byGender.path("data").path("total").asLong()).isEqualTo(expectedGenderTotal);
        for (JsonNode row : byGender.path("data").path("rows")) {
            assertThat(row.path("gender").asInt()).isEqualTo(seedGenderCode);
        }

        // 入职日期范围查询
        Emp dated = empMapper.selectList(new LambdaQueryWrapper<Emp>()
                .isNotNull(Emp::getEntryDate)
                .orderByAsc(Emp::getId)).get(0);
        String date = dated.getEntryDate().toString();
        JsonNode byDate = call(get("/emps")
                .param("begin", date)
                .param("end", date)
                .param("page", "1")
                .param("pageSize", "100"));
        long expectedDateTotal = empMapper.selectCount(new LambdaQueryWrapper<Emp>()
                .ge(Emp::getEntryDate, dated.getEntryDate())
                .le(Emp::getEntryDate, dated.getEntryDate()));
        assertThat(byDate.path("data").path("total").asLong()).isEqualTo(expectedDateTotal);
        assertThat(byDate.path("data").path("total").asLong()).isGreaterThanOrEqualTo(1);
        for (JsonNode row : byDate.path("data").path("rows")) {
            assertThat(row.path("entryDate").asText()).isEqualTo(date);
        }

        // 参数校验
        JsonNode badGender = call(get("/emps").param("gender", "3"));
        assertThat(badGender.path("code").asInt()).isEqualTo(0);
        assertThat(badGender.path("msg").asText()).isEqualTo("性别参数错误");
        JsonNode badPage = call(get("/emps").param("page", "0").param("pageSize", "10"));
        assertThat(badPage.path("code").asInt()).isEqualTo(0);
        assertThat(badPage.path("msg").asText()).isEqualTo("分页参数必须大于0");
        JsonNode badRange = call(get("/emps").param("begin", "2024-01-01").param("end", "2023-01-01"));
        assertThat(badRange.path("code").asInt()).isEqualTo(0);
        assertThat(badRange.path("msg").asText()).isEqualTo("入职开始日期不能晚于结束日期");
    }

    @Test
    void getByIdReturnsEmployeeWithExperiences() throws Exception {
        Emp seed = firstEmployee();
        List<EmpWorkExperience> experiences = experiencesOf(seed.getId());

        JsonNode response = call(get("/emps/{id}", seed.getId()));
        assertThat(response.path("code").asInt()).isEqualTo(1);
        assertThat(response.path("msg").asText()).isEqualTo("success");
        JsonNode data = response.path("data");
        assertThat(data.path("id").asLong()).isEqualTo(seed.getId());
        assertThat(data.path("username").asText()).isEqualTo(seed.getUsername());
        assertThat(data.path("name").asText()).isEqualTo(seed.getName());
        assertThat(data.path("gender").asInt()).isEqualTo("女".equals(seed.getGender()) ? 2 : 1);
        assertThat(data.path("phone").asText()).isEqualTo(seed.getPhone());
        assertThat(data.path("position").asText()).isEqualTo(seed.getPosition());
        assertThat(data.path("deptId").asLong()).isEqualTo(seed.getDepartmentId());
        Department department = departmentMapper.selectById(seed.getDepartmentId());
        assertThat(data.path("deptName").asText()).isEqualTo(department == null ? null : department.getName());
        Integer expectedJob = jobCode(seed.getPosition());
        if (expectedJob == null) {
            assertThat(data.path("job").isNull()).isTrue();
        } else {
            assertThat(data.path("job").asInt()).isEqualTo(expectedJob);
        }
        if (seed.getAvatar() == null) {
            assertThat(data.path("image").isNull()).isTrue();
        } else {
            assertThat(data.path("image").asText()).isEqualTo(seed.getAvatar());
        }
        assertThat(data.path("exprList").isArray()).isTrue();
        assertThat(data.path("exprList").size()).isEqualTo(experiences.size());
        if (!experiences.isEmpty()) {
            EmpWorkExperience first = experiences.get(0);
            JsonNode expr = data.path("exprList").get(0);
            assertThat(expr.path("id").asLong()).isEqualTo(first.getId());
            assertThat(expr.path("begin").asText()).isEqualTo(first.getStartDate().toString());
            assertThat(expr.path("end").asText()).isEqualTo(first.getEndDate() == null ? null : first.getEndDate().toString());
            assertThat(expr.path("company").asText()).isEqualTo(first.getCompanyName());
            assertThat(expr.path("job").asText()).isEqualTo(first.getPosition());
            assertThat(expr.path("empId").asLong()).isEqualTo(seed.getId());
        }

        JsonNode notFound = call(get("/emps/{id}", 999999L));
        assertThat(notFound.path("code").asInt()).isEqualTo(0);
        assertThat(notFound.path("msg").asText()).isEqualTo("员工不存在");
    }

    @Test
    void addEmployeePersistsExperiencesAndValidatesFields() throws Exception {
        Map<String, Object> payload = empPayload("testusera", "测试员工", 1, "13900000001", 2, 2);
        JsonNode addResponse = postJson(post("/emps"), payload);
        assertThat(addResponse.path("code").asInt()).isEqualTo(1);
        assertThat(addResponse.path("msg").asText()).isEqualTo("success");
        assertThat(addResponse.path("data").isNull()).isTrue();

        Emp created = findEmp("testusera");
        assertThat(created).isNotNull();
        assertThat(created.getName()).isEqualTo("测试员工");
        assertThat(created.getGender()).isEqualTo("男");
        assertThat(created.getPhone()).isEqualTo("13900000001");
        assertThat(created.getPosition()).isEqualTo("讲师");
        assertThat(created.getSalary()).isEqualByComparingTo("8000");
        assertThat(created.getEntryDate()).isEqualTo(LocalDate.of(2023, 3, 1));
        assertThat(created.getDepartmentId()).isEqualTo(2L);
        assertThat(created.getAvatar()).isEqualTo("https://example.com/a.jpg");
        assertThat(created.getCreateTime()).isNotNull();
        assertThat(created.getUpdateTime()).isNotNull();
        // 未携带密码时使用默认初始密码 123456，并以 BCrypt 哈希存储
        assertThat(created.getPassword()).startsWith("$2");
        assertThat(passwordEncoder.matches("123456", created.getPassword())).isTrue();

        List<EmpWorkExperience> experiences = experiencesOf(created.getId());
        assertThat(experiences).hasSize(1);
        assertThat(experiences.get(0).getStartDate()).isEqualTo(LocalDate.of(2019, 1, 1));
        assertThat(experiences.get(0).getEndDate()).isEqualTo(LocalDate.of(2021, 6, 30));
        assertThat(experiences.get(0).getCompanyName()).isEqualTo("测试公司");
        assertThat(experiences.get(0).getPosition()).isEqualTo("开发工程师");

        JsonNode detail = call(get("/emps/{id}", created.getId()));
        JsonNode data = detail.path("data");
        assertThat(data.path("gender").asInt()).isEqualTo(1);
        assertThat(data.path("job").asInt()).isEqualTo(2);
        assertThat(data.path("image").asText()).isEqualTo("https://example.com/a.jpg");
        assertThat(data.path("deptName").asText()).isEqualTo("教研部");
        assertThat(data.path("exprList").size()).isEqualTo(1);
        assertThat(data.path("exprList").get(0).path("begin").asText()).isEqualTo("2019-01-01");
        assertThat(data.path("exprList").get(0).path("end").asText()).isEqualTo("2021-06-30");
        assertThat(data.path("exprList").get(0).path("company").asText()).isEqualTo("测试公司");
        assertThat(data.path("exprList").get(0).path("job").asText()).isEqualTo("开发工程师");
        assertThat(data.path("exprList").get(0).path("empId").asLong()).isEqualTo(created.getId());

        JsonNode filtered = call(get("/emps")
                .param("name", "测试员工")
                .param("page", "1")
                .param("pageSize", "10"));
        assertThat(filtered.path("data").path("total").asLong()).isGreaterThanOrEqualTo(1);
        assertThat(filtered.path("data").path("rows").get(0).path("id").asLong()).isEqualTo(created.getId());
        assertThat(filtered.path("data").path("rows").get(0).path("deptName").asText()).isEqualTo("教研部");
        assertThat(filtered.path("data").path("rows").get(0).path("job").asInt()).isEqualTo(2);

        // 重名 / 重手机号
        Map<String, Object> duplicateUsername = empPayload("testusera", "另一员工", 1, "13900000002", 1, 1);
        assertThat(postJson(post("/emps"), duplicateUsername).path("msg").asText()).isEqualTo("用户名已存在");
        Map<String, Object> duplicatePhone = empPayload("testuserb", "另一员工", 1, "13900000001", 1, 1);
        JsonNode duplicatePhoneResponse = postJson(post("/emps"), duplicatePhone);
        assertThat(duplicatePhoneResponse.path("code").asInt()).isEqualTo(0);
        assertThat(duplicatePhoneResponse.path("msg").asText()).isEqualTo("手机号已存在");

        // 手机号必填与格式
        Map<String, Object> missingPhone = empPayload("testuserc", "另一员工", 1, "13900000003", 1, 1);
        missingPhone.remove("phone");
        assertThat(postJson(post("/emps"), missingPhone).path("msg").asText()).isEqualTo("手机号不能为空");
        Map<String, Object> badPhone = empPayload("testuserc", "另一员工", 1, "123", 1, 1);
        assertThat(postJson(post("/emps"), badPhone).path("msg").asText()).isEqualTo("手机号格式错误");

        // 姓名、职位、部门、工作经历校验
        Map<String, Object> shortName = empPayload("testuserc", "测", 1, "13900000003", 1, 1);
        assertThat(postJson(post("/emps"), shortName).path("msg").asText()).isEqualTo("姓名长度必须为2-10位");
        Map<String, Object> badJob = empPayload("testuserc", "另一员工", 1, "13900000003", 6, 1);
        assertThat(postJson(post("/emps"), badJob).path("msg").asText()).isEqualTo("职位参数错误");
        Map<String, Object> badDept = empPayload("testuserc", "另一员工", 1, "13900000003", 1, 999999);
        assertThat(postJson(post("/emps"), badDept).path("msg").asText()).isEqualTo("所属部门不存在");
        Map<String, Object> badExpr = empPayload("testuserc", "另一员工", 1, "13900000003", 1, 1);
        badExpr.put("exprList", List.of(expr("2022-01-01", "2020-01-01", "测试公司", "开发工程师")));
        assertThat(postJson(post("/emps"), badExpr).path("msg").asText()).isEqualTo("工作经历结束日期不能早于开始日期");

        // 添加员工时可指定登录密码
        Map<String, Object> customPassword = empPayload("testuserp", "密码员工", 1, "13900000011", 1, 1);
        customPassword.put("password", "abc12345");
        assertThat(postJson(post("/emps"), customPassword).path("code").asInt()).isEqualTo(1);
        Emp withPassword = findEmp("testuserp");
        assertThat(passwordEncoder.matches("abc12345", withPassword.getPassword())).isTrue();

        // 密码长度校验
        Map<String, Object> shortPassword = empPayload("testuserq", "密码员工", 1, "13900000012", 1, 1);
        shortPassword.put("password", "123");
        assertThat(postJson(post("/emps"), shortPassword).path("msg").asText()).isEqualTo("密码长度必须为6-20位");
    }

    @Test
    void updateEmployeeRefreshesFieldsAndReplacesExperiences() throws Exception {
        Map<String, Object> createPayload = empPayload("testuserd", "测试员工丁", 1, "13900000004", 1, 2);
        postJson(post("/emps"), createPayload);
        Emp created = findEmp("testuserd");
        assertThat(created).isNotNull();
        Thread.sleep(1100);

        Map<String, Object> updatePayload = empPayload("testuserd", "改名员工", 2, "13900000005", 5, 3);
        updatePayload.put("id", created.getId());
        updatePayload.put("salary", new BigDecimal("9500.50"));
        updatePayload.put("entryDate", "2023-04-01");
        updatePayload.put("image", "https://example.com/b.jpg");
        updatePayload.put("exprList", List.of(
                expr("2020-01-01", "2020-12-31", "甲公司", "咨询顾问"),
                expr("2021-01-01", "2022-01-01", "乙公司", "项目经理")));

        JsonNode updateResponse = postJson(put("/emps"), updatePayload);
        assertThat(updateResponse.path("code").asInt()).isEqualTo(1);
        assertThat(updateResponse.path("msg").asText()).isEqualTo("success");
        assertThat(updateResponse.path("data").isNull()).isTrue();

        Emp updated = empMapper.selectById(created.getId());
        assertThat(updated.getName()).isEqualTo("改名员工");
        assertThat(updated.getGender()).isEqualTo("女");
        assertThat(updated.getPhone()).isEqualTo("13900000005");
        assertThat(updated.getPosition()).isEqualTo("咨询师");
        assertThat(updated.getSalary()).isEqualByComparingTo("9500.50");
        assertThat(updated.getEntryDate()).isEqualTo(LocalDate.of(2023, 4, 1));
        assertThat(updated.getDepartmentId()).isEqualTo(3L);
        assertThat(updated.getAvatar()).isEqualTo("https://example.com/b.jpg");
        assertThat(updated.getUpdateTime()).isAfter(created.getUpdateTime());
        // 修改员工未携带 password 时应保持原密码
        assertThat(updated.getPassword()).isEqualTo(created.getPassword());

        List<EmpWorkExperience> experiences = experiencesOf(created.getId());
        assertThat(experiences).hasSize(2);
        assertThat(experiences).extracting(EmpWorkExperience::getCompanyName).containsExactlyInAnyOrder("甲公司", "乙公司");
        assertThat(experiences).extracting(EmpWorkExperience::getPosition).containsExactlyInAnyOrder("咨询顾问", "项目经理");

        JsonNode detail = call(get("/emps/{id}", created.getId()));
        assertThat(detail.path("data").path("name").asText()).isEqualTo("改名员工");
        assertThat(detail.path("data").path("gender").asInt()).isEqualTo(2);
        assertThat(detail.path("data").path("job").asInt()).isEqualTo(5);
        assertThat(detail.path("data").path("deptName").asText()).isEqualTo("市场部");
        assertThat(detail.path("data").path("exprList").size()).isEqualTo(2);

        // 修改请求未携带 phone 时保持原手机号（文档修改样例不含 phone）
        Map<String, Object> keepPhonePayload = empPayload("testuserd", "保留手机号", 1, "13900000099", 1, 1);
        keepPhonePayload.remove("phone");
        keepPhonePayload.put("id", created.getId());
        assertThat(postJson(put("/emps"), keepPhonePayload).path("code").asInt()).isEqualTo(1);
        assertThat(empMapper.selectById(created.getId()).getPhone()).isEqualTo("13900000005");

        // 异常场景
        Map<String, Object> duplicateUsername = empPayload(firstEmployee().getUsername(), "重名测试", 1, "13900000009", 1, 1);
        duplicateUsername.put("id", created.getId());
        JsonNode duplicateUsernameResponse = postJson(put("/emps"), duplicateUsername);
        assertThat(duplicateUsernameResponse.path("code").asInt()).isEqualTo(0);
        assertThat(duplicateUsernameResponse.path("msg").asText()).isEqualTo("用户名已存在");

        Map<String, Object> duplicatePhone = empPayload("testuserg", "重手机测试", 1, "13900000001", 1, 1);
        // 13900000001 属于同一事务中 testusera 之外的测试？当前测试未创建该手机号，改用已有种子数据手机号
        Emp other = otherEmployee(created.getId());
        duplicatePhone.put("phone", other.getPhone());
        duplicatePhone.put("id", created.getId());
        JsonNode duplicatePhoneResponse = postJson(put("/emps"), duplicatePhone);
        assertThat(duplicatePhoneResponse.path("code").asInt()).isEqualTo(0);
        assertThat(duplicatePhoneResponse.path("msg").asText()).isEqualTo("手机号已存在");

        Map<String, Object> missingId = empPayload("testuserg", "缺少ID", 1, "13900000007", 1, 1);
        assertThat(postJson(put("/emps"), missingId).path("msg").asText()).isEqualTo("员工ID不能为空");
        Map<String, Object> unknownId = empPayload("testuserg", "未知ID", 1, "13900000007", 1, 1);
        unknownId.put("id", 999999L);
        assertThat(postJson(put("/emps"), unknownId).path("msg").asText()).isEqualTo("员工不存在");

        // 修改员工时可更新登录密码（未传 phone 时仍保持原手机号）
        Map<String, Object> changePassword = empPayload("testuserd", "保留手机号", 1, "13900000099", 1, 1);
        changePassword.remove("phone");
        changePassword.put("id", created.getId());
        changePassword.put("password", "newpass123");
        assertThat(postJson(put("/emps"), changePassword).path("code").asInt()).isEqualTo(1);
        assertThat(passwordEncoder.matches("newpass123", empMapper.selectById(created.getId()).getPassword())).isTrue();
    }

    @Test
    void deleteEmployeesRemovesRelatedExperiences() throws Exception {
        postJson(post("/emps"), empPayload("testusere", "删除员工甲", 1, "13900000006", 1, 1));
        postJson(post("/emps"), empPayload("testuserf", "删除员工乙", 2, "13900000007", 2, 2));
        Emp first = findEmp("testusere");
        Emp second = findEmp("testuserf");
        assertThat(first).isNotNull();
        assertThat(second).isNotNull();
        assertThat(experiencesOf(first.getId())).isNotEmpty();
        assertThat(experiencesOf(second.getId())).isNotEmpty();

        JsonNode response = call(delete("/emps").param("ids", first.getId() + "," + second.getId()));
        assertThat(response.path("code").asInt()).isEqualTo(1);
        assertThat(response.path("msg").asText()).isEqualTo("success");
        assertThat(response.path("data").isNull()).isTrue();
        assertThat(empMapper.selectById(first.getId())).isNull();
        assertThat(empMapper.selectById(second.getId())).isNull();
        assertThat(experiencesOf(first.getId())).isEmpty();
        assertThat(experiencesOf(second.getId())).isEmpty();

        // 不存在的 id 视为已删除，接口保持成功
        JsonNode idempotent = call(delete("/emps").param("ids", "999999"));
        assertThat(idempotent.path("code").asInt()).isEqualTo(1);
        JsonNode missingIds = call(delete("/emps"));
        assertThat(missingIds.path("code").asInt()).isEqualTo(0);
        assertThat(missingIds.path("msg").asText()).isEqualTo("缺少必填参数: ids");
    }

    @Test
    void listAllReturnsEveryEmployee() throws Exception {
        long total = empMapper.selectCount(null);
        Emp seed = firstEmployee();
        JsonNode response = call(get("/emps/list"));
        assertThat(response.path("code").asInt()).isEqualTo(1);
        assertThat(response.path("msg").asText()).isEqualTo("success");
        JsonNode data = response.path("data");
        assertThat(data.isArray()).isTrue();
        assertThat(data.size()).isEqualTo((int) total);
        JsonNode matched = null;
        for (JsonNode item : data) {
            assertThat(item.has("exprList")).isFalse();
            assertThat(item.has("username")).isTrue();
            assertThat(item.has("phone")).isTrue();
            if (item.path("id").asLong() == seed.getId()) {
                matched = item;
            }
        }
        assertThat(matched).isNotNull();
        assertThat(matched.path("name").asText()).isEqualTo(seed.getName());
        assertThat(matched.path("position").asText()).isEqualTo(seed.getPosition());
    }

    @Test
    void invalidRequestBodiesReturnActionableMessages() throws Exception {
        // 文档样例中存在 "2019-3-15" 这种非 ISO 日期（月份没有补零），Jackson 无法解析为 LocalDate
        JsonNode badDate = postJsonRaw(put("/emps"), "{\"id\":2,\"username\":\"wangwei\",\"name\":\"王伟\","
                + "\"gender\":1,\"exprList\":[{\"begin\":\"2019-3-15\",\"end\":\"2023-03-01\","
                + "\"company\":\"阿里巴巴科技股份有限公司\",\"job\":\"架构师\"}]}");
        assertThat(badDate.path("code").asInt()).isEqualTo(0);
        assertThat(badDate.path("msg").asText()).isEqualTo("请求体格式错误：字段 begin 的日期格式应为 yyyy-MM-dd");

        // 复制的文档样例缺少逗号，JSON 语法不合法
        JsonNode malformed = postJsonRaw(put("/emps"), "{\"id\":2,\"name\":\"王伟\",}");
        assertThat(malformed.path("code").asInt()).isEqualTo(0);
        assertThat(malformed.path("msg").asText()).isEqualTo("请求体不是合法的 JSON 格式，请检查逗号、引号和括号");
    }

    private JsonNode call(MockHttpServletRequestBuilder builder) throws Exception {
        MvcResult result = mockMvc.perform(builder.header(LoginInterceptor.TOKEN_HEADER, token))
                .andExpect(status().isOk())
                .andReturn();
        String content = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        return objectMapper.readTree(content);
    }

    private JsonNode postJson(MockHttpServletRequestBuilder builder, Map<String, Object> payload) throws Exception {
        return call(builder.contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload)));
    }

    @Test
    void convertsOwnBucketAvatarDirectUrlToProxyUrlInResponses() throws Exception {
        String key = "zxyf/emp/2026/12/23/0123456789abcdef0123456789abcdef.png";
        String endpoint = ossProperties.getEndpoint().replaceFirst("^https?://", "");
        String directUrl = "https://" + ossProperties.getBucketName() + "." + endpoint + "/" + key;
        Map<String, Object> payload = empPayload("testimgproxy", "头像代理", 1, "13900000002", 2, 2);
        payload.put("image", directUrl);

        JsonNode addResponse = postJson(post("/emps"), payload);
        assertThat(addResponse.path("code").asInt()).isEqualTo(1);
        Emp created = findEmp("testimgproxy");
        // 数据库保留上传时的原始地址，接口输出时转换为可访问的代理地址
        assertThat(created.getAvatar()).isEqualTo(directUrl);

        JsonNode detail = call(get("/emps/{id}", created.getId()));
        assertThat(detail.path("data").path("image").asText()).isEqualTo("/files/" + key);
    }

    private JsonNode postJsonRaw(MockHttpServletRequestBuilder builder, String rawBody) throws Exception {
        return call(builder.contentType(MediaType.APPLICATION_JSON).content(rawBody));
    }

    private Emp firstEmployee() {
        return empMapper.selectList(new LambdaQueryWrapper<Emp>().orderByAsc(Emp::getId)).get(0);
    }

    private Emp otherEmployee(Long excludeId) {
        return empMapper.selectList(new LambdaQueryWrapper<Emp>()
                .ne(Emp::getId, excludeId)
                .orderByAsc(Emp::getId)).get(0);
    }

    private Emp findEmp(String username) {
        return empMapper.selectOne(new LambdaQueryWrapper<Emp>().eq(Emp::getUsername, username));
    }

    private List<EmpWorkExperience> experiencesOf(Long empId) {
        return empWorkExperienceMapper.selectList(new LambdaQueryWrapper<EmpWorkExperience>()
                .eq(EmpWorkExperience::getEmpId, empId)
                .orderByAsc(EmpWorkExperience::getStartDate)
                .orderByAsc(EmpWorkExperience::getId));
    }

    private Map<String, Object> empPayload(String username, String name, int gender, String phone,
                                           int job, long deptId) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("username", username);
        payload.put("name", name);
        payload.put("gender", gender);
        payload.put("phone", phone);
        payload.put("job", job);
        payload.put("salary", 8000);
        payload.put("entryDate", "2023-03-01");
        payload.put("deptId", deptId);
        payload.put("image", "https://example.com/a.jpg");
        List<Map<String, Object>> exprList = new ArrayList<>();
        exprList.add(expr("2019-01-01", "2021-06-30", "测试公司", "开发工程师"));
        payload.put("exprList", exprList);
        return payload;
    }

    private Map<String, Object> expr(String begin, String end, String company, String job) {
        Map<String, Object> expr = new LinkedHashMap<>();
        expr.put("begin", begin);
        expr.put("end", end);
        expr.put("company", company);
        expr.put("job", job);
        return expr;
    }

    private Integer jobCode(String position) {
        if (position == null) {
            return null;
        }
        return switch (position) {
            case "班主任" -> 1;
            case "讲师" -> 2;
            case "学工主管" -> 3;
            case "教研主管" -> 4;
            case "咨询师" -> 5;
            default -> null;
        };
    }
}
