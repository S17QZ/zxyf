package com.zxyf.management.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zxyf.management.entity.Clazz;
import com.zxyf.management.entity.Student;
import com.zxyf.management.mapper.ClazzMapper;
import com.zxyf.management.mapper.StudentMapper;
import com.zxyf.management.security.JwtUtil;
import com.zxyf.management.security.LoginInterceptor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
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
 * 学员管理 6 个接口（/students）集成测试，每个用例事务回滚。
 * 覆盖：分页/筛选/排序、clazzName 与详情字段差异、全部校验文案、默认值、学号唯一、批量删除、违纪处理与 401。
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class StudentControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private StudentMapper studentMapper;

    @Autowired
    private ClazzMapper clazzMapper;

    @Autowired
    private JwtUtil jwtUtil;

    private String token;

    @BeforeEach
    void initToken() {
        token = jwtUtil.generateToken(1L, "tester");
    }

    @Test
    void pageSupportsPaginationFiltersSortingAndClazzName() throws Exception {
        long total = studentMapper.selectCount(null);
        Map<Long, String> clazzNames = new LinkedHashMap<>();
        for (Clazz clazz : clazzMapper.selectList(null)) {
            clazzNames.put(clazz.getId(), clazz.getName());
        }

        JsonNode page = call(get("/students").param("page", "1").param("pageSize", "100"));
        assertThat(page.path("code").asInt()).isEqualTo(1);
        assertThat(page.path("msg").asText()).isEqualTo("success");
        assertThat(page.path("data").path("total").asLong()).isEqualTo(total);
        JsonNode rows = page.path("data").path("rows");
        assertThat(rows.size()).isEqualTo((int) total);

        for (String field : List.of("id", "name", "no", "gender", "phone", "degree", "idCard", "isCollege",
                "address", "graduationDate", "violationCount", "violationScore", "clazzId",
                "createTime", "updateTime", "clazzName")) {
            assertThat(rows.get(0).has(field)).as("列表行应包含字段 %s", field).isTrue();
        }
        for (JsonNode row : rows) {
            if (row.path("clazzId").isNull()) {
                assertThat(row.path("clazzName").isNull()).isTrue();
            } else {
                assertThat(row.path("clazzName").asText()).isEqualTo(clazzNames.get(row.path("clazzId").asLong()));
            }
        }
        assertStudentRowsSorted(rows);

        // 种子学员 1（张三，已分班到班级 1）
        Student seed = studentMapper.selectById(1L);
        JsonNode seedRow = findRow(rows, "id", 1L);
        assertThat(seedRow).isNotNull();
        assertThat(seedRow.path("name").asText()).isEqualTo(seed.getName());
        assertThat(seedRow.path("no").asText()).isEqualTo(seed.getNo());
        assertThat(seedRow.path("gender").asInt()).isEqualTo(seed.getGender());
        assertThat(seedRow.path("phone").asText()).isEqualTo(seed.getPhone());
        assertThat(seedRow.path("degree").asInt()).isEqualTo(seed.getDegree());
        assertThat(seedRow.path("idCard").asText()).isEqualTo(seed.getIdCard());
        assertThat(seedRow.path("isCollege").asInt()).isEqualTo(seed.getIsCollege());
        assertThat(seedRow.path("address").asText()).isEqualTo(seed.getAddress());
        assertThat(seedRow.path("graduationDate").asText()).isEqualTo(seed.getGraduationDate().toString());
        assertThat(seedRow.path("violationCount").asInt()).isEqualTo(seed.getViolationCount());
        assertThat(seedRow.path("violationScore").asInt()).isEqualTo(seed.getViolationScore());
        assertThat(seedRow.path("clazzId").asLong()).isEqualTo(seed.getClazzId());
        assertThat(seedRow.path("clazzName").asText()).isEqualTo(clazzNames.get(1L));

        // 未分班学员 8：clazzId 与 clazzName 均为 null，但字段存在
        JsonNode unassigned = findRow(rows, "id", 8L);
        assertThat(unassigned).isNotNull();
        assertThat(unassigned.has("clazzId")).isTrue();
        assertThat(unassigned.path("clazzId").isNull()).isTrue();
        assertThat(unassigned.has("clazzName")).isTrue();
        assertThat(unassigned.path("clazzName").isNull()).isTrue();

        // 姓名模糊
        long expectedByName = studentMapper.selectCount(new LambdaQueryWrapper<Student>().like(Student::getName, "张"));
        JsonNode byName = call(get("/students").param("name", "张").param("page", "1").param("pageSize", "100"));
        assertThat(byName.path("data").path("total").asLong()).isEqualTo(expectedByName);
        assertThat(expectedByName).isGreaterThanOrEqualTo(1);
        for (JsonNode row : byName.path("data").path("rows")) {
            assertThat(row.path("name").asText()).contains("张");
        }
        assertThat(findRow(byName.path("data").path("rows"), "id", 1L)).isNotNull();

        // 学历精确
        long expectedByDegree = studentMapper.selectCount(new LambdaQueryWrapper<Student>().eq(Student::getDegree, 4));
        JsonNode byDegree = call(get("/students").param("degree", "4").param("page", "1").param("pageSize", "100"));
        assertThat(byDegree.path("data").path("total").asLong()).isEqualTo(expectedByDegree);
        for (JsonNode row : byDegree.path("data").path("rows")) {
            assertThat(row.path("degree").asInt()).isEqualTo(4);
        }

        // 班级精确
        long expectedByClazz = studentMapper.selectCount(new LambdaQueryWrapper<Student>().eq(Student::getClazzId, 1L));
        JsonNode byClazz = call(get("/students").param("clazzId", "1").param("page", "1").param("pageSize", "100"));
        assertThat(byClazz.path("data").path("total").asLong()).isEqualTo(expectedByClazz);
        for (JsonNode row : byClazz.path("data").path("rows")) {
            assertThat(row.path("clazzId").asLong()).isEqualTo(1L);
            assertThat(row.path("clazzName").asText()).isEqualTo(clazzNames.get(1L));
        }

        // 组合筛选
        long expectedCombined = studentMapper.selectCount(new LambdaQueryWrapper<Student>()
                .like(Student::getName, "张").eq(Student::getDegree, 4).eq(Student::getClazzId, 1L));
        JsonNode combined = call(get("/students").param("name", "张").param("degree", "4")
                .param("clazzId", "1").param("page", "1").param("pageSize", "100"));
        assertThat(combined.path("data").path("total").asLong()).isEqualTo(expectedCombined);
        assertThat(expectedCombined).isGreaterThanOrEqualTo(1);
        assertThat(findRow(combined.path("data").path("rows"), "id", 1L)).isNotNull();

        // 空白 name 视为未传
        JsonNode blankName = call(get("/students").param("name", "   ").param("page", "1").param("pageSize", "100"));
        assertThat(blankName.path("data").path("total").asLong()).isEqualTo(total);

        // 分页
        JsonNode firstPage = call(get("/students").param("page", "1").param("pageSize", "2"));
        JsonNode secondPage = call(get("/students").param("page", "2").param("pageSize", "2"));
        assertThat(firstPage.path("data").path("total").asLong()).isEqualTo(total);
        assertThat(firstPage.path("data").path("rows").size()).isEqualTo(2);
        assertThat(secondPage.path("data").path("rows").size()).isEqualTo(2);
        List<Long> firstIds = idsOf(firstPage.path("data").path("rows"));
        List<Long> secondIds = idsOf(secondPage.path("data").path("rows"));
        assertThat(firstIds).doesNotContainAnyElementsOf(secondIds);
        JsonNode emptyPage = call(get("/students").param("page", "9999").param("pageSize", "10"));
        assertThat(emptyPage.path("data").path("total").asLong()).isEqualTo(total);
        assertThat(emptyPage.path("data").path("rows").size()).isZero();

        // 分页参数校验
        for (String[] params : new String[][]{{"0", "10"}, {"1", "0"}, {"-1", "10"}, {"1", "-5"}}) {
            JsonNode badPage = call(get("/students").param("page", params[0]).param("pageSize", params[1]));
            assertThat(badPage.path("code").asInt()).isEqualTo(0);
            assertThat(badPage.path("msg").asText()).isEqualTo("分页参数必须大于0");
            assertThat(badPage.path("data").isNull()).isTrue();
        }
    }

    @Test
    void getDetailReturnsAllFieldsExceptClazzName() throws Exception {
        Student seed = studentMapper.selectById(1L);
        JsonNode response = call(get("/students/{id}", 1L));
        assertThat(response.path("code").asInt()).isEqualTo(1);
        assertThat(response.path("msg").asText()).isEqualTo("success");
        JsonNode data = response.path("data");
        for (String field : List.of("id", "name", "no", "gender", "phone", "degree", "idCard", "isCollege",
                "address", "graduationDate", "violationCount", "violationScore", "clazzId",
                "createTime", "updateTime")) {
            assertThat(data.has(field)).as("详情应包含字段 %s", field).isTrue();
        }
        // 详情不含 clazzName
        assertThat(data.has("clazzName")).isFalse();
        assertThat(data.path("id").asLong()).isEqualTo(1L);
        assertThat(data.path("name").asText()).isEqualTo(seed.getName());
        assertThat(data.path("no").asText()).isEqualTo(seed.getNo());
        assertThat(data.path("gender").asInt()).isEqualTo(seed.getGender());
        assertThat(data.path("phone").asText()).isEqualTo(seed.getPhone());
        assertThat(data.path("degree").asInt()).isEqualTo(seed.getDegree());
        assertThat(data.path("idCard").asText()).isEqualTo(seed.getIdCard());
        assertThat(data.path("isCollege").asInt()).isEqualTo(seed.getIsCollege());
        assertThat(data.path("address").asText()).isEqualTo(seed.getAddress());
        assertThat(data.path("graduationDate").asText()).isEqualTo(seed.getGraduationDate().toString());
        assertThat(data.path("violationCount").asInt()).isEqualTo(seed.getViolationCount());
        assertThat(data.path("violationScore").asInt()).isEqualTo(seed.getViolationScore());
        assertThat(data.path("clazzId").asLong()).isEqualTo(seed.getClazzId());

        JsonNode notFound = call(get("/students/{id}", 999999L));
        assertThat(notFound.path("code").asInt()).isEqualTo(0);
        assertThat(notFound.path("msg").asText()).isEqualTo("学员不存在");
        assertThat(notFound.path("data").isNull()).isTrue();

        JsonNode badId = call(get("/students/{id}", "abc"));
        assertThat(badId.path("code").asInt()).isEqualTo(0);
        assertThat(badId.path("msg").asText()).isEqualTo("参数类型错误: id");
    }

    @Test
    void addStudentPersistsFieldsAppliesDefaultsAndValidatesEveryRule() throws Exception {
        // 完整字段 + 请求中携带 violationCount/violationScore（应被忽略）；name/no 含首尾空格（应 trim 后保存）
        Map<String, Object> payload = studentPayload("  测试学员甲  ", " T2026001 ");
        payload.put("gender", 1);
        payload.put("phone", " 13911110001 ");
        payload.put("degree", 4);
        payload.put("idCard", "110101200001010011");
        payload.put("isCollege", 1);
        payload.put("address", " 北京市海淀区测试路1号 ");
        payload.put("graduationDate", "2022-07-01");
        payload.put("clazzId", 2);
        payload.put("violationCount", 99);
        payload.put("violationScore", 88);
        JsonNode added = postJson(post("/students"), payload);
        assertThat(added.path("code").asInt()).isEqualTo(1);
        assertThat(added.path("msg").asText()).isEqualTo("success");
        assertThat(added.path("data").isNull()).isTrue();

        Student created = findByNo("T2026001");
        assertThat(created).isNotNull();
        assertThat(created.getName()).isEqualTo("测试学员甲");
        assertThat(created.getNo()).isEqualTo("T2026001");
        assertThat(created.getGender()).isEqualTo(1);
        assertThat(created.getPhone()).isEqualTo("13911110001");
        assertThat(created.getDegree()).isEqualTo(4);
        assertThat(created.getIdCard()).isEqualTo("110101200001010011");
        assertThat(created.getIsCollege()).isEqualTo(1);
        assertThat(created.getAddress()).isEqualTo("北京市海淀区测试路1号");
        assertThat(created.getGraduationDate().toString()).isEqualTo("2022-07-01");
        assertThat(created.getClazzId()).isEqualTo(2L);
        // 违纪次数/扣分默认 0，请求中的 99/88 被忽略
        assertThat(created.getViolationCount()).isZero();
        assertThat(created.getViolationScore()).isZero();
        assertThat(created.getCreateTime()).isNotNull();
        assertThat(created.getUpdateTime()).isNotNull();

        // 仅必填字段 + 空白可选字段（idCard/address 空白视为未填写，isCollege 未传默认 0）
        Map<String, Object> minimal = studentPayload("最简学员", "T2026002");
        minimal.put("gender", 2);
        minimal.put("phone", "13911110002");
        minimal.remove("degree");
        minimal.remove("graduationDate");
        minimal.remove("clazzId");
        minimal.remove("isCollege");
        minimal.put("idCard", "   ");
        minimal.put("address", "   ");
        assertThat(postJson(post("/students"), minimal).path("code").asInt()).isEqualTo(1);
        Student minimalCreated = findByNo("T2026002");
        assertThat(minimalCreated).isNotNull();
        assertThat(minimalCreated.getDegree()).isNull();
        assertThat(minimalCreated.getIdCard()).isNull();
        assertThat(minimalCreated.getIsCollege()).isZero();
        assertThat(minimalCreated.getAddress()).isNull();
        assertThat(minimalCreated.getGraduationDate()).isNull();
        assertThat(minimalCreated.getClazzId()).isNull();
        assertThat(minimalCreated.getViolationCount()).isZero();
        assertThat(minimalCreated.getViolationScore()).isZero();

        // 身份证号合法形态：15 位、18 位末位 X、18 位末位 x
        Map<String, Object> idCard15 = studentPayload("十五位学员", "T2026015");
        idCard15.put("idCard", "110101200001011");
        assertThat(postJson(post("/students"), idCard15).path("code").asInt()).isEqualTo(1);
        Map<String, Object> idCardX = studentPayload("身份证X学员", "T2026018");
        idCardX.put("idCard", "11010120000101001X");
        assertThat(postJson(post("/students"), idCardX).path("code").asInt()).isEqualTo(1);
        Map<String, Object> idCardLowerX = studentPayload("身份证x学员", "T2026019");
        idCardLowerX.put("idCard", "11010120000101001x");
        assertThat(postJson(post("/students"), idCardLowerX).path("code").asInt()).isEqualTo(1);
        assertThat(findByNo("T2026015").getIdCard()).isEqualTo("110101200001011");
        assertThat(findByNo("T2026018").getIdCard()).isEqualTo("11010120000101001X");
        assertThat(findByNo("T2026019").getIdCard()).isEqualTo("11010120000101001x");

        // 住址 100 位边界（首尾空格 trim 后 100 位）
        Map<String, Object> addressBoundary = studentPayload("住址边界学员", "T2026100");
        addressBoundary.put("address", " " + "地".repeat(100) + " ");
        assertThat(postJson(post("/students"), addressBoundary).path("code").asInt()).isEqualTo(1);
        assertThat(findByNo("T2026100").getAddress()).isEqualTo("地".repeat(100));

        long countBeforeInvalid = studentMapper.selectCount(null);

        // 姓名
        assertAddFails(withoutKey(studentPayload("合法学员", "TINV001"), "name"), "学员姓名不能为空");
        Map<String, Object> blankName = studentPayload("合法学员", "TINV001");
        blankName.put("name", "   ");
        assertAddFails(blankName, "学员姓名不能为空");
        assertAddFails(studentPayload("A", "TINV001"), "学员姓名长度必须为2-20位");
        assertAddFails(studentPayload("A".repeat(21), "TINV001"), "学员姓名长度必须为2-20位");
        assertAddFails(studentPayload(" A ", "TINV001"), "学员姓名长度必须为2-20位");

        // 学号
        assertAddFails(withoutKey(studentPayload("合法学员", "TINV001"), "no"), "学号不能为空");
        Map<String, Object> blankNo = studentPayload("合法学员", "TINV001");
        blankNo.put("no", "   ");
        assertAddFails(blankNo, "学号不能为空");
        assertAddFails(studentPayload("合法学员", "A"), "学号长度必须为2-20位");
        assertAddFails(studentPayload("合法学员", "A".repeat(21)), "学号长度必须为2-20位");
        assertAddFails(studentPayload("合法学员", "2026001001"), "学号已存在");
        assertAddFails(studentPayload("合法学员", "T2026001"), "学号已存在");

        // 性别
        assertAddFails(withoutKey(studentPayload("合法学员", "TINV001"), "gender"), "性别参数错误");
        Map<String, Object> gender0 = studentPayload("合法学员", "TINV001");
        gender0.put("gender", 0);
        assertAddFails(gender0, "性别参数错误");
        Map<String, Object> gender3 = studentPayload("合法学员", "TINV001");
        gender3.put("gender", 3);
        assertAddFails(gender3, "性别参数错误");

        // 手机号
        assertAddFails(withoutKey(studentPayload("合法学员", "TINV001"), "phone"), "手机号格式错误");
        Map<String, Object> blankPhone = studentPayload("合法学员", "TINV001");
        blankPhone.put("phone", "   ");
        assertAddFails(blankPhone, "手机号格式错误");
        Map<String, Object> shortPhone = studentPayload("合法学员", "TINV001");
        shortPhone.put("phone", "123");
        assertAddFails(shortPhone, "手机号格式错误");
        Map<String, Object> letterPhone = studentPayload("合法学员", "TINV001");
        letterPhone.put("phone", "1380000000a");
        assertAddFails(letterPhone, "手机号格式错误");
        Map<String, Object> longPhone = studentPayload("合法学员", "TINV001");
        longPhone.put("phone", "138000000001");
        assertAddFails(longPhone, "手机号格式错误");

        // 学历
        Map<String, Object> degree0 = studentPayload("合法学员", "TINV001");
        degree0.put("degree", 0);
        assertAddFails(degree0, "学历参数错误");
        Map<String, Object> degree7 = studentPayload("合法学员", "TINV001");
        degree7.put("degree", 7);
        assertAddFails(degree7, "学历参数错误");

        // 身份证号
        Map<String, Object> idCard3 = studentPayload("合法学员", "TINV001");
        idCard3.put("idCard", "123");
        assertAddFails(idCard3, "身份证号格式错误");
        Map<String, Object> idCard17 = studentPayload("合法学员", "TINV001");
        idCard17.put("idCard", "11010120000101001");
        assertAddFails(idCard17, "身份证号格式错误");
        Map<String, Object> idCardBadLast = studentPayload("合法学员", "TINV001");
        idCardBadLast.put("idCard", "11010120000101001A");
        assertAddFails(idCardBadLast, "身份证号格式错误");

        // 是否毕业
        Map<String, Object> isCollege2 = studentPayload("合法学员", "TINV001");
        isCollege2.put("isCollege", 2);
        assertAddFails(isCollege2, "是否毕业参数错误");
        Map<String, Object> isCollegeNegative = studentPayload("合法学员", "TINV001");
        isCollegeNegative.put("isCollege", -1);
        assertAddFails(isCollegeNegative, "是否毕业参数错误");

        // 住址
        Map<String, Object> longAddress = studentPayload("合法学员", "TINV001");
        longAddress.put("address", "地".repeat(101));
        assertAddFails(longAddress, "住址长度不能超过100位");

        // 班级
        Map<String, Object> badClazz = studentPayload("合法学员", "TINV001");
        badClazz.put("clazzId", 999999);
        assertAddFails(badClazz, "班级不存在");
        Map<String, Object> zeroClazz = studentPayload("合法学员", "TINV001");
        zeroClazz.put("clazzId", 0);
        assertAddFails(zeroClazz, "班级不存在");

        // 校验失败不应新增任何学员
        assertThat(studentMapper.selectCount(null)).isEqualTo(countBeforeInvalid);

        // 请求体日期格式错误
        JsonNode badDate = postRaw(post("/students"),
                "{\"name\":\"日期格式学员\",\"no\":\"T2026BAD\",\"gender\":1,\"phone\":\"13911110009\","
                        + "\"graduationDate\":\"2022-7-1\"}");
        assertThat(badDate.path("code").asInt()).isEqualTo(0);
        assertThat(badDate.path("msg").asText())
                .isEqualTo("请求体格式错误：字段 graduationDate 的日期格式应为 yyyy-MM-dd");
    }

    @Test
    void updateStudentUpdatesClearsFieldsIgnoresViolationAndValidates() throws Exception {
        postJson(post("/students"), studentPayload("待修改学员", "TUPD001"));
        Student created = findByNo("TUPD001");
        assertThat(created).isNotNull();
        Long id = created.getId();

        // 先制造违纪数据：违纪次数 2、扣分 5
        assertThat(call(put("/students/violation/{id}/{score}", id, 2)).path("code").asInt()).isEqualTo(1);
        assertThat(call(put("/students/violation/{id}/{score}", id, 3)).path("code").asInt()).isEqualTo(1);
        Student beforeUpdate = studentMapper.selectById(id);
        assertThat(beforeUpdate.getViolationCount()).isEqualTo(2);
        assertThat(beforeUpdate.getViolationScore()).isEqualTo(5);

        Thread.sleep(1100);

        // 第一次修改：全字段变更 + 清空 graduationDate/clazzId + 携带 violation 字段（应忽略）
        Map<String, Object> update1 = new LinkedHashMap<>();
        update1.put("id", id);
        update1.put("name", "修改后学员");
        update1.put("no", "TUPD002");
        update1.put("gender", 2);
        update1.put("phone", "13911110010");
        update1.put("degree", 5);
        update1.put("idCard", "110101200001011");
        update1.put("isCollege", 0);
        update1.put("address", "上海市浦东新区测试路2号");
        update1.put("graduationDate", null);
        update1.put("clazzId", null);
        update1.put("violationCount", 99);
        update1.put("violationScore", 88);
        JsonNode updated = postJson(put("/students"), update1);
        assertThat(updated.path("code").asInt()).isEqualTo(1);
        assertThat(updated.path("msg").asText()).isEqualTo("success");
        assertThat(updated.path("data").isNull()).isTrue();

        Student afterUpdate = studentMapper.selectById(id);
        assertThat(afterUpdate.getName()).isEqualTo("修改后学员");
        assertThat(afterUpdate.getNo()).isEqualTo("TUPD002");
        assertThat(afterUpdate.getGender()).isEqualTo(2);
        assertThat(afterUpdate.getPhone()).isEqualTo("13911110010");
        assertThat(afterUpdate.getDegree()).isEqualTo(5);
        assertThat(afterUpdate.getIdCard()).isEqualTo("110101200001011");
        assertThat(afterUpdate.getIsCollege()).isZero();
        assertThat(afterUpdate.getAddress()).isEqualTo("上海市浦东新区测试路2号");
        assertThat(afterUpdate.getGraduationDate()).isNull();
        assertThat(afterUpdate.getClazzId()).isNull();
        // 违纪字段被忽略
        assertThat(afterUpdate.getViolationCount()).isEqualTo(2);
        assertThat(afterUpdate.getViolationScore()).isEqualTo(5);
        assertThat(afterUpdate.getUpdateTime()).isAfter(beforeUpdate.getUpdateTime());

        // 详情：clazzId 为 null，不含 clazzName；违纪数据保持
        JsonNode detail = call(get("/students/{id}", id));
        assertThat(detail.path("data").path("name").asText()).isEqualTo("修改后学员");
        assertThat(detail.path("data").path("degree").asInt()).isEqualTo(5);
        assertThat(detail.path("data").has("clazzId")).isTrue();
        assertThat(detail.path("data").path("clazzId").isNull()).isTrue();
        assertThat(detail.path("data").path("violationCount").asInt()).isEqualTo(2);
        assertThat(detail.path("data").path("violationScore").asInt()).isEqualTo(5);
        assertThat(detail.path("data").has("clazzName")).isFalse();

        // 列表：clazzName 字段存在且为 null
        JsonNode rows = call(get("/students").param("name", "修改后学员")
                .param("page", "1").param("pageSize", "10")).path("data").path("rows");
        assertThat(rows.size()).isEqualTo(1);
        assertThat(rows.get(0).has("clazzName")).isTrue();
        assertThat(rows.get(0).path("clazzName").isNull()).isTrue();
        assertThat(rows.get(0).path("clazzId").isNull()).isTrue();
        assertThat(rows.get(0).path("violationCount").asInt()).isEqualTo(2);
        assertThat(rows.get(0).path("violationScore").asInt()).isEqualTo(5);

        // 第二次修改：学号保持不变（唯一性排除自身）；清空 degree/idCard/address，分班到班级 2
        Map<String, Object> update2 = new LinkedHashMap<>();
        update2.put("id", id);
        update2.put("name", "自排除学号");
        update2.put("no", "TUPD002");
        update2.put("gender", 1);
        update2.put("phone", "13911110011");
        update2.put("degree", null);
        update2.put("idCard", null);
        update2.put("isCollege", 1);
        update2.put("address", null);
        update2.put("graduationDate", "2023-06-30");
        update2.put("clazzId", 2);
        assertThat(postJson(put("/students"), update2).path("code").asInt()).isEqualTo(1);

        Student afterUpdate2 = studentMapper.selectById(id);
        assertThat(afterUpdate2.getNo()).isEqualTo("TUPD002");
        assertThat(afterUpdate2.getDegree()).isNull();
        assertThat(afterUpdate2.getIdCard()).isNull();
        assertThat(afterUpdate2.getAddress()).isNull();
        assertThat(afterUpdate2.getGraduationDate().toString()).isEqualTo("2023-06-30");
        assertThat(afterUpdate2.getClazzId()).isEqualTo(2L);
        assertThat(afterUpdate2.getIsCollege()).isEqualTo(1);
        assertThat(afterUpdate2.getViolationCount()).isEqualTo(2);
        assertThat(afterUpdate2.getViolationScore()).isEqualTo(5);

        JsonNode rowAfterUpdate2 = call(get("/students").param("name", "自排除学号")
                .param("page", "1").param("pageSize", "10")).path("data").path("rows").get(0);
        assertThat(rowAfterUpdate2.path("clazzId").asLong()).isEqualTo(2L);
        assertThat(rowAfterUpdate2.path("clazzName").asText())
                .isEqualTo(clazzMapper.selectById(2L).getName());
        assertThat(rowAfterUpdate2.path("degree").isNull()).isTrue();
        assertThat(rowAfterUpdate2.path("idCard").isNull()).isTrue();
        assertThat(rowAfterUpdate2.path("address").isNull()).isTrue();
        assertThat(rowAfterUpdate2.path("graduationDate").asText()).isEqualTo("2023-06-30");

        // 学号重复（修改时排除自身，重复他人学号报错）
        postJson(post("/students"), studentPayload("另一学员", "TUPD003"));
        Student second = findByNo("TUPD003");
        assertThat(second).isNotNull();
        Map<String, Object> duplicateNo = studentPayload("另一学员", "TUPD002");
        duplicateNo.put("id", second.getId());
        assertUpdateFails(duplicateNo, "学号已存在");
        assertThat(studentMapper.selectById(second.getId()).getNo()).isEqualTo("TUPD003");

        // 学员不存在 / 缺少 id
        Map<String, Object> unknownId = studentPayload("未知学员", "TNEW999");
        unknownId.put("id", 999999L);
        JsonNode unknownResp = postJson(put("/students"), unknownId);
        assertThat(unknownResp.path("code").asInt()).isEqualTo(0);
        assertThat(unknownResp.path("msg").asText()).isEqualTo("学员不存在");
        assertThat(unknownResp.path("data").isNull()).isTrue();
        Map<String, Object> missingId = studentPayload("缺ID学员", "TNEW998");
        assertThat(postJson(put("/students"), missingId).path("msg").asText()).isEqualTo("学员ID不能为空");

        // 修改校验
        Map<String, Object> shortName = studentPayload("A", "TNEW997");
        shortName.put("id", id);
        assertUpdateFails(shortName, "学员姓名长度必须为2-20位");
        Map<String, Object> badGender = studentPayload("合法学员", "TNEW997");
        badGender.put("id", id);
        badGender.put("gender", 3);
        assertUpdateFails(badGender, "性别参数错误");
        Map<String, Object> badPhone = studentPayload("合法学员", "TNEW997");
        badPhone.put("id", id);
        badPhone.put("phone", "123");
        assertUpdateFails(badPhone, "手机号格式错误");
        Map<String, Object> badDegree = studentPayload("合法学员", "TNEW997");
        badDegree.put("id", id);
        badDegree.put("degree", 7);
        assertUpdateFails(badDegree, "学历参数错误");
        Map<String, Object> badIdCard = studentPayload("合法学员", "TNEW997");
        badIdCard.put("id", id);
        badIdCard.put("idCard", "123");
        assertUpdateFails(badIdCard, "身份证号格式错误");
        Map<String, Object> badIsCollege = studentPayload("合法学员", "TNEW997");
        badIsCollege.put("id", id);
        badIsCollege.put("isCollege", 2);
        assertUpdateFails(badIsCollege, "是否毕业参数错误");
        Map<String, Object> longAddress = studentPayload("合法学员", "TNEW997");
        longAddress.put("id", id);
        longAddress.put("address", "地".repeat(101));
        assertUpdateFails(longAddress, "住址长度不能超过100位");
        Map<String, Object> badClazz = studentPayload("合法学员", "TNEW997");
        badClazz.put("id", id);
        badClazz.put("clazzId", 888888);
        assertUpdateFails(badClazz, "班级不存在");
        Map<String, Object> seedNo = studentPayload("合法学员", "2026001001");
        seedNo.put("id", id);
        assertUpdateFails(seedNo, "学号已存在");
    }

    @Test
    void deleteStudentsBatchSupportsCommaSeparatedPathAndIgnoresMissingIds() throws Exception {
        createStudent(studentPayload("删除学员甲", "TDL001"));
        createStudent(studentPayload("删除学员乙", "TDL002"));
        createStudent(studentPayload("删除学员丙", "TDL003"));
        Student first = findByNo("TDL001");
        Student second = findByNo("TDL002");
        Student third = findByNo("TDL003");
        assertThat(first).isNotNull();
        assertThat(second).isNotNull();
        assertThat(third).isNotNull();

        JsonNode deleted = call(delete("/students/{ids}", first.getId() + "," + second.getId()));
        assertThat(deleted.path("code").asInt()).isEqualTo(1);
        assertThat(deleted.path("msg").asText()).isEqualTo("success");
        assertThat(deleted.path("data").isNull()).isTrue();
        assertThat(studentMapper.selectById(first.getId())).isNull();
        assertThat(studentMapper.selectById(second.getId())).isNull();
        assertThat(studentMapper.selectById(third.getId())).isNotNull();

        // 不存在的 id 忽略，其余正常删除
        JsonNode partial = call(delete("/students/{ids}", third.getId() + ",999999"));
        assertThat(partial.path("code").asInt()).isEqualTo(1);
        assertThat(studentMapper.selectById(third.getId())).isNull();

        // 全部不存在也视为成功
        JsonNode idempotent = call(delete("/students/{ids}", "999999"));
        assertThat(idempotent.path("code").asInt()).isEqualTo(1);
        assertThat(idempotent.path("msg").asText()).isEqualTo("success");

        // 批量删除路径参数类型错误由全局异常处理器返回 code=0
        for (String badIds : List.of("abc", "1,abc")) {
            JsonNode bad = call(delete("/students/{ids}", badIds));
            assertThat(bad.path("code").asInt()).isEqualTo(0);
            assertThat(bad.path("msg").asText()).isEqualTo("参数类型错误: ids");
            assertThat(bad.path("data").isNull()).isTrue();
        }
    }

    @Test
    void violationIncrementsCountAndScoreAndValidates() throws Exception {
        Student before = studentMapper.selectById(1L);
        int countBefore = before.getViolationCount();
        int scoreBefore = before.getViolationScore();

        JsonNode handled = call(put("/students/violation/{id}/{score}", 1L, 3));
        assertThat(handled.path("code").asInt()).isEqualTo(1);
        assertThat(handled.path("msg").asText()).isEqualTo("success");
        assertThat(handled.path("data").isNull()).isTrue();
        Student afterFirst = studentMapper.selectById(1L);
        assertThat(afterFirst.getViolationCount()).isEqualTo(countBefore + 1);
        assertThat(afterFirst.getViolationScore()).isEqualTo(scoreBefore + 3);

        assertThat(call(put("/students/violation/{id}/{score}", 1L, 2)).path("code").asInt()).isEqualTo(1);
        Student afterSecond = studentMapper.selectById(1L);
        assertThat(afterSecond.getViolationCount()).isEqualTo(countBefore + 2);
        assertThat(afterSecond.getViolationScore()).isEqualTo(scoreBefore + 5);

        // 详情同步反映违纪结果
        JsonNode detail = call(get("/students/{id}", 1L));
        assertThat(detail.path("data").path("violationCount").asInt()).isEqualTo(countBefore + 2);
        assertThat(detail.path("data").path("violationScore").asInt()).isEqualTo(scoreBefore + 5);

        // score < 1 校验，且不修改数据
        for (int badScore : new int[]{0, -1}) {
            JsonNode bad = call(put("/students/violation/{id}/{score}", 1L, badScore));
            assertThat(bad.path("code").asInt()).isEqualTo(0);
            assertThat(bad.path("msg").asText()).isEqualTo("违纪扣分必须大于0");
            assertThat(bad.path("data").isNull()).isTrue();
        }
        Student unchanged = studentMapper.selectById(1L);
        assertThat(unchanged.getViolationCount()).isEqualTo(countBefore + 2);
        assertThat(unchanged.getViolationScore()).isEqualTo(scoreBefore + 5);

        // 学员不存在
        JsonNode notFound = call(put("/students/violation/{id}/{score}", 999999L, 2));
        assertThat(notFound.path("code").asInt()).isEqualTo(0);
        assertThat(notFound.path("msg").asText()).isEqualTo("学员不存在");
        assertThat(notFound.path("data").isNull()).isTrue();

        // 路径参数类型错误
        JsonNode badScore = call(put("/students/violation/{id}/{score}", 1L, "abc"));
        assertThat(badScore.path("code").asInt()).isEqualTo(0);
        assertThat(badScore.path("msg").asText()).isEqualTo("参数类型错误: score");
        JsonNode badId = call(put("/students/violation/{id}/{score}", "abc", 1));
        assertThat(badId.path("code").asInt()).isEqualTo(0);
        assertThat(badId.path("msg").asText()).isEqualTo("参数类型错误: id");
    }

    @Test
    void requiresToken() throws Exception {
        List<MockHttpServletRequestBuilder> requests = new ArrayList<>();
        requests.add(get("/students"));
        requests.add(get("/students/1"));
        requests.add(post("/students").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"未登录学员\",\"no\":\"TNO0001\",\"gender\":1,\"phone\":\"13900000001\"}"));
        requests.add(put("/students").contentType(MediaType.APPLICATION_JSON)
                .content("{\"id\":1,\"name\":\"未登录学员\",\"no\":\"TNO0001\",\"gender\":1,\"phone\":\"13900000001\"}"));
        requests.add(delete("/students/1"));
        requests.add(put("/students/violation/1/1"));

        for (MockHttpServletRequestBuilder request : requests) {
            MvcResult result = mockMvc.perform(request).andExpect(status().isUnauthorized()).andReturn();
            JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
            assertThat(body.path("code").asInt()).isEqualTo(0);
            assertThat(body.path("msg").asText()).isEqualTo("未登录");
            assertThat(body.path("data").isNull()).isTrue();
        }
    }

    private JsonNode call(MockHttpServletRequestBuilder builder) throws Exception {
        MvcResult result = mockMvc.perform(builder.header(LoginInterceptor.TOKEN_HEADER, token))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private JsonNode postJson(MockHttpServletRequestBuilder builder, Map<String, Object> payload) throws Exception {
        return call(builder.contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload)));
    }

    private JsonNode postRaw(MockHttpServletRequestBuilder builder, String rawBody) throws Exception {
        return call(builder.contentType(MediaType.APPLICATION_JSON).content(rawBody));
    }

    private Map<String, Object> studentPayload(String name, String no) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("name", name);
        payload.put("no", no);
        payload.put("gender", 1);
        payload.put("phone", "13911110001");
        payload.put("degree", 4);
        payload.put("idCard", "110101200001010011");
        payload.put("isCollege", 1);
        payload.put("address", "北京市海淀区测试路1号");
        payload.put("graduationDate", "2022-07-01");
        payload.put("clazzId", 1);
        return payload;
    }

    private Map<String, Object> withoutKey(Map<String, Object> payload, String key) {
        payload.remove(key);
        return payload;
    }

    private void assertAddFails(Map<String, Object> payload, String expectedMsg) throws Exception {
        JsonNode response = postJson(post("/students"), payload);
        assertThat(response.path("code").asInt()).as("应校验失败：%s", expectedMsg).isEqualTo(0);
        assertThat(response.path("msg").asText()).isEqualTo(expectedMsg);
        assertThat(response.path("data").isNull()).isTrue();
    }

    private void assertUpdateFails(Map<String, Object> payload, String expectedMsg) throws Exception {
        JsonNode response = postJson(put("/students"), payload);
        assertThat(response.path("code").asInt()).as("应校验失败：%s", expectedMsg).isEqualTo(0);
        assertThat(response.path("msg").asText()).isEqualTo(expectedMsg);
        assertThat(response.path("data").isNull()).isTrue();
    }

    private void createStudent(Map<String, Object> payload) throws Exception {
        JsonNode response = postJson(post("/students"), payload);
        assertThat(response.path("code").asInt()).as("创建学员失败：%s", response.path("msg").asText()).isEqualTo(1);
    }

    private Student findByNo(String no) {
        return studentMapper.selectOne(new LambdaQueryWrapper<Student>().eq(Student::getNo, no));
    }

    private void assertStudentRowsSorted(JsonNode rows) {
        for (int i = 1; i < rows.size(); i++) {
            LocalDateTime previous = LocalDateTime.parse(rows.get(i - 1).path("updateTime").asText());
            LocalDateTime current = LocalDateTime.parse(rows.get(i).path("updateTime").asText());
            assertThat(previous).isAfterOrEqualTo(current);
            if (previous.isEqual(current)) {
                assertThat(rows.get(i - 1).path("id").asLong())
                        .as("update_time 相同时按 id 倒序")
                        .isGreaterThan(rows.get(i).path("id").asLong());
            }
        }
    }

    private JsonNode findRow(JsonNode rows, String field, long value) {
        for (JsonNode row : rows) {
            if (row.path(field).asLong() == value) {
                return row;
            }
        }
        return null;
    }

    private List<Long> idsOf(JsonNode rows) {
        List<Long> ids = new ArrayList<>();
        for (JsonNode row : rows) {
            ids.add(row.path("id").asLong());
        }
        return ids;
    }
}
