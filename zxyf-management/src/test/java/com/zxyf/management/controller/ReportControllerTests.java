package com.zxyf.management.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zxyf.management.entity.Clazz;
import com.zxyf.management.entity.Emp;
import com.zxyf.management.entity.Student;
import com.zxyf.management.mapper.ClazzMapper;
import com.zxyf.management.mapper.EmpMapper;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 数据统计 4 个接口（/report）集成测试，每个用例事务回滚。
 * 期望值按数据库实时数据计算，覆盖空数据省略、固定顺序、其他归并、全部班级含 0 人、401。
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ReportControllerTests {

    private static final List<String> JOB_LIST =
            List.of("教研主管", "学工主管", "其他", "班主任", "咨询师", "讲师");
    private static final Set<String> KNOWN_POSITIONS =
            Set.of("班主任", "讲师", "学工主管", "教研主管", "咨询师");
    private static final List<String> DEGREE_LABELS =
            List.of("初中", "高中", "大专", "本科", "硕士", "博士");
    private static final LocalDate TODAY = LocalDate.now();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private EmpMapper empMapper;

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
    void empGenderDataReturnsOnlyNonEmptyGendersMaleFirst() throws Exception {
        long male = empMapper.selectCount(new LambdaQueryWrapper<Emp>().eq(Emp::getGender, "男"));
        long female = empMapper.selectCount(new LambdaQueryWrapper<Emp>().eq(Emp::getGender, "女"));

        JsonNode response = call(get("/report/empGenderData"));
        assertThat(response.path("code").asInt()).isEqualTo(1);
        assertThat(response.path("msg").asText()).isEqualTo("success");
        JsonNode data = response.path("data");
        assertThat(data.isArray()).isTrue();
        List<String> expectedNames = new ArrayList<>();
        List<Long> expectedValues = new ArrayList<>();
        if (male > 0) {
            expectedNames.add("男性员工");
            expectedValues.add(male);
        }
        if (female > 0) {
            expectedNames.add("女性员工");
            expectedValues.add(female);
        }
        assertThat(namesOf(data)).isEqualTo(expectedNames);
        assertThat(valuesOf(data)).isEqualTo(expectedValues);
        if (male > 0 && female > 0) {
            // 男在前、女在后
            assertThat(data.get(0).path("name").asText()).isEqualTo("男性员工");
            assertThat(data.get(1).path("name").asText()).isEqualTo("女性员工");
        }

        // 仅返回有数据的性别：删除全部男性员工后只剩女性员工
        empMapper.delete(new LambdaQueryWrapper<Emp>().eq(Emp::getGender, "男"));
        JsonNode onlyFemale = call(get("/report/empGenderData"));
        assertThat(onlyFemale.path("code").asInt()).isEqualTo(1);
        assertThat(namesOf(onlyFemale.path("data"))).containsExactly("女性员工");
        assertThat(valuesOf(onlyFemale.path("data"))).containsExactly(female);

        // 再删除全部女性员工：返回空数组
        empMapper.delete(new LambdaQueryWrapper<Emp>().eq(Emp::getGender, "女"));
        JsonNode none = call(get("/report/empGenderData"));
        assertThat(none.path("code").asInt()).isEqualTo(1);
        assertThat(none.path("msg").asText()).isEqualTo("success");
        assertThat(none.path("data").isArray()).isTrue();
        assertThat(none.path("data").size()).isZero();
    }

    @Test
    void empJobDataReturnsFixedOrderAndGroupsUnknownPositionsIntoOther() throws Exception {
        List<Long> expectedBefore = expectedJobData();
        JsonNode response = call(get("/report/empJobData"));
        assertThat(response.path("code").asInt()).isEqualTo(1);
        assertThat(response.path("msg").asText()).isEqualTo("success");
        assertThat(stringsOf(response.path("data").path("jobList"))).isEqualTo(JOB_LIST);
        assertThat(longsOf(response.path("data").path("dataList"))).isEqualTo(expectedBefore);
        assertThat(response.path("data").path("jobList").size())
                .isEqualTo(response.path("data").path("dataList").size());

        // 新增：position 为 null、空串、未知岗位、培训讲师 → 归入“其他”；班主任 → 班主任
        insertEmp("rptjob1", "报表员工一", "男", "13988880001", null);
        insertEmp("rptjob2", "报表员工二", "男", "13988880002", "");
        insertEmp("rptjob3", "报表员工三", "女", "13988880003", "未知岗位");
        insertEmp("rptjob4", "报表员工四", "男", "13988880004", "培训讲师");
        insertEmp("rptjob5", "报表员工五", "女", "13988880005", "班主任");

        List<Long> expectedAfter = expectedJobData();
        JsonNode after = call(get("/report/empJobData"));
        assertThat(after.path("code").asInt()).isEqualTo(1);
        assertThat(stringsOf(after.path("data").path("jobList"))).isEqualTo(JOB_LIST);
        assertThat(longsOf(after.path("data").path("dataList"))).isEqualTo(expectedAfter);

        // 其他 +4、班主任 +1，其余不变
        Map<String, Long> beforeMap = jobMap(expectedBefore);
        Map<String, Long> afterMap = jobMap(expectedAfter);
        assertThat(afterMap.get("其他")).isEqualTo(beforeMap.get("其他") + 4);
        assertThat(afterMap.get("班主任")).isEqualTo(beforeMap.get("班主任") + 1);
        assertThat(afterMap.get("讲师")).isEqualTo(beforeMap.get("讲师"));
        assertThat(afterMap.get("学工主管")).isEqualTo(beforeMap.get("学工主管"));
        assertThat(afterMap.get("教研主管")).isEqualTo(beforeMap.get("教研主管"));
        assertThat(afterMap.get("咨询师")).isEqualTo(beforeMap.get("咨询师"));
        // 总数 = 全部员工数
        assertThat(afterMap.values().stream().mapToLong(Long::longValue).sum())
                .isEqualTo(empMapper.selectCount(null));
    }

    @Test
    void studentDegreeDataGroupsOrderedWithOtherLast() throws Exception {
        long[] beforeCounts = degreeCounts();
        JsonNode response = call(get("/report/studentDegreeData"));
        assertThat(response.path("code").asInt()).isEqualTo(1);
        assertThat(response.path("msg").asText()).isEqualTo("success");
        assertThat(namesOf(response.path("data"))).isEqualTo(expectedDegreeNames(beforeCounts));
        assertThat(valuesOf(response.path("data"))).isEqualTo(expectedDegreeValues(beforeCounts));
        // 仅返回有数据的学历：无数据的学历（如当前无博士）不出现
        assertThat(response.path("data").size()).isEqualTo(expectedDegreeNames(beforeCounts).size());
        assertThat(namesOf(response.path("data"))).doesNotContain("其他");

        // 新增：博士（6）、空学历（null）、未知学历（9）→ 博士按 1→6 顺序，未知/空归入“其他”最后
        insertStudent("学历博士学员", "RD0001", 6, null);
        insertStudent("学历空值学员", "RD0002", null, null);
        insertStudent("学历未知学员", "RD0003", 9, null);

        long[] afterCounts = degreeCounts();
        assertThat(afterCounts[6]).isEqualTo(beforeCounts[6] + 1);
        assertThat(afterCounts[0]).isEqualTo(beforeCounts[0] + 2);

        JsonNode after = call(get("/report/studentDegreeData"));
        List<String> afterNames = namesOf(after.path("data"));
        List<Long> afterValues = valuesOf(after.path("data"));
        assertThat(afterNames).isEqualTo(expectedDegreeNames(afterCounts));
        assertThat(afterValues).isEqualTo(expectedDegreeValues(afterCounts));
        assertThat(afterNames.get(afterNames.size() - 1)).isEqualTo("其他");
        assertThat(afterNames).contains("博士");
        assertThat(afterNames.indexOf("博士")).isLessThan(afterNames.indexOf("其他"));
        // 顺序为 初中/高中/大专/本科/硕士/博士（存在的数据），其他在最后
        List<String> orderedKnown = new ArrayList<>(DEGREE_LABELS);
        List<String> filteredNames = new ArrayList<>(afterNames);
        filteredNames.remove("其他");
        assertThat(filteredNames).isEqualTo(orderedKnown.stream().filter(filteredNames::contains).toList());
        Map<String, Long> afterMap = nameValueMap(after.path("data"));
        assertThat(afterMap.get("其他")).isEqualTo(2L);
        assertThat(afterMap.get("博士")).isEqualTo(1L);
    }

    @Test
    void studentCountDataReturnsAllClassesOrderedByIdIncludingZero() throws Exception {
        List<String> expectedNames = expectedClazzNames();
        List<Long> expectedCounts = expectedClazzCounts();
        JsonNode response = call(get("/report/studentCountData"));
        assertThat(response.path("code").asInt()).isEqualTo(1);
        assertThat(response.path("msg").asText()).isEqualTo("success");
        assertThat(stringsOf(response.path("data").path("clazzList"))).isEqualTo(expectedNames);
        assertThat(longsOf(response.path("data").path("dataList"))).isEqualTo(expectedCounts);
        assertThat(response.path("data").path("clazzList").size())
                .isEqualTo(response.path("data").path("dataList").size());

        // 新增一个没有学员的班级：必须出现在最后（id 升序），人数为 0
        Clazz emptyClazz = new Clazz();
        emptyClazz.setName("统计空班级");
        emptyClazz.setBeginDate(TODAY);
        emptyClazz.setEndDate(TODAY.plusDays(10));
        clazzMapper.insert(emptyClazz);

        JsonNode afterEmpty = call(get("/report/studentCountData"));
        List<String> namesAfterEmpty = stringsOf(afterEmpty.path("data").path("clazzList"));
        List<Long> countsAfterEmpty = longsOf(afterEmpty.path("data").path("dataList"));
        assertThat(namesAfterEmpty).isEqualTo(expectedClazzNames());
        assertThat(countsAfterEmpty).isEqualTo(expectedClazzCounts());
        int emptyIndex = namesAfterEmpty.indexOf("统计空班级");
        assertThat(emptyIndex).isEqualTo(namesAfterEmpty.size() - 1);
        assertThat(countsAfterEmpty.get(emptyIndex)).isZero();

        // 给新班级加 1 人、再加 1 名未分班学员：只有分班学员计入
        insertStudent("统计班级学员", "RS0001", 4, emptyClazz.getId());
        insertStudent("统计未分班学员", "RS0002", 4, null);
        JsonNode afterStudents = call(get("/report/studentCountData"));
        List<String> namesAfterStudents = stringsOf(afterStudents.path("data").path("clazzList"));
        List<Long> countsAfterStudents = longsOf(afterStudents.path("data").path("dataList"));
        assertThat(namesAfterStudents).isEqualTo(expectedClazzNames());
        assertThat(countsAfterStudents).isEqualTo(expectedClazzCounts());
        assertThat(countsAfterStudents.get(namesAfterStudents.indexOf("统计空班级"))).isEqualTo(1L);
        // 未分班学员不归属任何班级：dataList 合计 = 已分班学员数
        long assigned = studentMapper.selectCount(new LambdaQueryWrapper<Student>().isNotNull(Student::getClazzId));
        assertThat(countsAfterStudents.stream().mapToLong(Long::longValue).sum()).isEqualTo(assigned);
        List<Long> classIds = clazzMapper.selectList(new LambdaQueryWrapper<Clazz>().orderByAsc(Clazz::getId))
                .stream().map(Clazz::getId).toList();
        assertThat(classIds).isSorted();
        assertThat(namesAfterStudents).hasSize(classIds.size());
    }

    @Test
    void requiresToken() throws Exception {
        for (String path : List.of("/report/empGenderData", "/report/empJobData",
                "/report/studentDegreeData", "/report/studentCountData")) {
            MvcResult result = mockMvc.perform(get(path)).andExpect(status().isUnauthorized()).andReturn();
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

    private void insertEmp(String username, String name, String gender, String phone, String position) {
        Emp emp = new Emp();
        emp.setUsername(username);
        emp.setName(name);
        emp.setGender(gender);
        emp.setPhone(phone);
        emp.setPosition(position);
        empMapper.insert(emp);
    }

    private void insertStudent(String name, String no, Integer degree, Long clazzId) {
        Student student = new Student();
        student.setName(name);
        student.setNo(no);
        student.setGender(1);
        student.setPhone("13988881001");
        student.setIsCollege(0);
        student.setDegree(degree);
        student.setClazzId(clazzId);
        studentMapper.insert(student);
    }

    private List<Long> expectedJobData() {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (String label : JOB_LIST) {
            counts.put(label, 0L);
        }
        for (Emp emp : empMapper.selectList(null)) {
            String position = emp.getPosition() == null ? "" : emp.getPosition().trim();
            if (KNOWN_POSITIONS.contains(position)) {
                counts.merge(position, 1L, Long::sum);
            } else {
                counts.merge("其他", 1L, Long::sum);
            }
        }
        List<Long> dataList = new ArrayList<>();
        for (String label : JOB_LIST) {
            dataList.add(counts.get(label));
        }
        return dataList;
    }

    private Map<String, Long> jobMap(List<Long> dataList) {
        Map<String, Long> map = new LinkedHashMap<>();
        for (int i = 0; i < JOB_LIST.size(); i++) {
            map.put(JOB_LIST.get(i), dataList.get(i));
        }
        return map;
    }

    private long[] degreeCounts() {
        long[] counts = new long[DEGREE_LABELS.size() + 1];
        for (Student student : studentMapper.selectList(null)) {
            Integer degree = student.getDegree();
            if (degree != null && degree >= 1 && degree <= DEGREE_LABELS.size()) {
                counts[degree]++;
            } else {
                counts[0]++;
            }
        }
        return counts;
    }

    private List<String> expectedDegreeNames(long[] counts) {
        List<String> names = new ArrayList<>();
        for (int degree = 1; degree <= DEGREE_LABELS.size(); degree++) {
            if (counts[degree] > 0) {
                names.add(DEGREE_LABELS.get(degree - 1));
            }
        }
        if (counts[0] > 0) {
            names.add("其他");
        }
        return names;
    }

    private List<Long> expectedDegreeValues(long[] counts) {
        List<Long> values = new ArrayList<>();
        for (int degree = 1; degree <= DEGREE_LABELS.size(); degree++) {
            if (counts[degree] > 0) {
                values.add(counts[degree]);
            }
        }
        if (counts[0] > 0) {
            values.add(counts[0]);
        }
        return values;
    }

    private List<String> expectedClazzNames() {
        return clazzMapper.selectList(new LambdaQueryWrapper<Clazz>().orderByAsc(Clazz::getId))
                .stream().map(Clazz::getName).toList();
    }

    private List<Long> expectedClazzCounts() {
        List<Long> counts = new ArrayList<>();
        Map<Long, Long> byClazz = new LinkedHashMap<>();
        for (Student student : studentMapper.selectList(null)) {
            if (student.getClazzId() != null) {
                byClazz.merge(student.getClazzId(), 1L, Long::sum);
            }
        }
        for (Clazz clazz : clazzMapper.selectList(new LambdaQueryWrapper<Clazz>().orderByAsc(Clazz::getId))) {
            counts.add(byClazz.getOrDefault(clazz.getId(), 0L));
        }
        return counts;
    }

    private List<String> namesOf(JsonNode data) {
        List<String> names = new ArrayList<>();
        for (JsonNode item : data) {
            names.add(item.path("name").asText());
        }
        return names;
    }

    private List<Long> valuesOf(JsonNode data) {
        List<Long> values = new ArrayList<>();
        for (JsonNode item : data) {
            values.add(item.path("value").asLong());
        }
        return values;
    }

    private Map<String, Long> nameValueMap(JsonNode data) {
        Map<String, Long> map = new LinkedHashMap<>();
        for (JsonNode item : data) {
            map.put(item.path("name").asText(), item.path("value").asLong());
        }
        return map;
    }

    private List<String> stringsOf(JsonNode array) {
        List<String> values = new ArrayList<>();
        for (JsonNode item : array) {
            values.add(item.asText());
        }
        return values;
    }

    private List<Long> longsOf(JsonNode array) {
        List<Long> values = new ArrayList<>();
        for (JsonNode item : array) {
            values.add(item.asLong());
        }
        return values;
    }

}
