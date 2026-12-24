package com.zxyf.management.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zxyf.management.entity.Clazz;
import com.zxyf.management.entity.Department;
import com.zxyf.management.entity.Emp;
import com.zxyf.management.entity.OperateLog;
import com.zxyf.management.entity.Student;
import com.zxyf.management.mapper.ClazzMapper;
import com.zxyf.management.mapper.DepartmentMapper;
import com.zxyf.management.mapper.EmpMapper;
import com.zxyf.management.mapper.OperateLogMapper;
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
 * 操作日志（@Log + AOP）集成测试，每个用例事务回滚。
 * 覆盖：/log/page 分页/排序/operateEmpName、各写接口标注范围、异常日志、超长参数截断、查询/登录不记录日志、401。
 * 说明：测试类带 @Transactional，AOP 切面在 Controller 外层写入的日志与测试处于同一事务，用例结束后回滚，
 * 用例内通过 OperateLogMapper 直接查询即可验证刚落库的记录。
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class OperateLogTests {

    private static final String DEPT_CLASS = "com.zxyf.management.controller.DepartmentController";
    private static final String EMP_CLASS = "com.zxyf.management.controller.EmpController";
    private static final String CLAZZ_CLASS = "com.zxyf.management.controller.ClazzController";
    private static final String STUDENT_CLASS = "com.zxyf.management.controller.StudentController";
    private static final String SUCCESS_RETURN = "Result(code=1, msg=success, data=null)";
    private static final LocalDate TODAY = LocalDate.now();

    /** 测试令牌使用员工 3（李红），用于验证 operateEmpId / operateEmpName 关联 */
    private static final long OPERATOR_ID = 3L;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private OperateLogMapper operateLogMapper;

    @Autowired
    private DepartmentMapper departmentMapper;

    @Autowired
    private EmpMapper empMapper;

    @Autowired
    private ClazzMapper clazzMapper;

    @Autowired
    private StudentMapper studentMapper;

    @Autowired
    private JwtUtil jwtUtil;

    private String token;

    @BeforeEach
    void initToken() {
        token = jwtUtil.generateToken(OPERATOR_ID, "lihong");
    }

    @Test
    void logPageReturnsPagedRowsOrderedByOperateTimeAndIdWithOperateEmpName() throws Exception {
        LocalDateTime base = LocalDateTime.now().withNano(0);
        OperateLog a = insertLog(1L, base.minusMinutes(5), "com.zxyf.management.controller.TestController", "m1",
                "p1", "r1", 11L);
        OperateLog b = insertLog(2L, base.minusMinutes(1), "com.zxyf.management.controller.TestController", "m2",
                "p2", "r2", 22L);
        OperateLog c = insertLog(999999L, base, "com.zxyf.management.controller.TestController", "m3",
                "p3", "r3", 33L);
        OperateLog d = insertLog(null, base, "com.zxyf.management.controller.TestController", "m4",
                "p4", "r4", 44L);
        OperateLog e = insertLog(1L, base.minusMinutes(1), "com.zxyf.management.controller.TestController", "m5",
                "p5", "r5", 55L);
        long total = operateLogMapper.selectCount(null);

        JsonNode page = call(get("/log/page").param("page", "1").param("pageSize", "10000"));
        assertThat(page.path("code").asInt()).isEqualTo(1);
        // 成功响应 msg 统一为 success
        assertThat(page.path("msg").asText()).isEqualTo("success");
        assertThat(page.path("data").path("total").asLong()).isEqualTo(total);
        JsonNode rows = page.path("data").path("rows");
        assertThat(rows.isArray()).isTrue();
        assertThat(rows.size()).isEqualTo((int) total);

        // 排序：operate_time DESC, id DESC
        for (int i = 1; i < rows.size(); i++) {
            LocalDateTime previous = LocalDateTime.parse(rows.get(i - 1).path("operateTime").asText());
            LocalDateTime current = LocalDateTime.parse(rows.get(i).path("operateTime").asText());
            assertThat(previous).isAfterOrEqualTo(current);
            if (previous.isEqual(current)) {
                assertThat(rows.get(i - 1).path("id").asLong())
                        .as("operate_time 相同时按 id 倒序")
                        .isGreaterThan(rows.get(i).path("id").asLong());
            }
        }

        // 行结构字段
        JsonNode rowA = rowById(a.getId(), rows);
        assertThat(rowA).isNotNull();
        for (String field : List.of("id", "operateEmpId", "operateTime", "className", "methodName",
                "methodParams", "returnValue", "costTime", "operateEmpName")) {
            assertThat(rowA.has(field)).as("日志行应包含字段 %s", field).isTrue();
        }
        assertThat(rowA.path("operateEmpId").asLong()).isEqualTo(1L);
        assertThat(rowA.path("operateTime").asText()).matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}");
        assertThat(LocalDateTime.parse(rowA.path("operateTime").asText())).isEqualTo(a.getOperateTime());
        assertThat(rowA.path("className").asText()).isEqualTo("com.zxyf.management.controller.TestController");
        assertThat(rowA.path("methodName").asText()).isEqualTo("m1");
        assertThat(rowA.path("methodParams").asText()).isEqualTo("p1");
        assertThat(rowA.path("returnValue").asText()).isEqualTo("r1");
        assertThat(rowA.path("costTime").asLong()).isEqualTo(11L);
        assertThat(rowA.path("operateEmpName").asText()).isEqualTo(empMapper.selectById(1L).getName());

        // operateEmpName：按 operate_emp_id 查 emp.name，查不到为 null；operateEmpId 为 null 时也为 null
        assertThat(rowById(b.getId(), rows).path("operateEmpName").asText())
                .isEqualTo(empMapper.selectById(2L).getName());
        assertThat(rowById(c.getId(), rows).path("operateEmpId").asLong()).isEqualTo(999999L);
        assertThat(rowById(c.getId(), rows).has("operateEmpName")).isTrue();
        assertThat(rowById(c.getId(), rows).path("operateEmpName").isNull()).isTrue();
        assertThat(rowById(d.getId(), rows).has("operateEmpId")).isTrue();
        assertThat(rowById(d.getId(), rows).path("operateEmpId").isNull()).isTrue();
        assertThat(rowById(d.getId(), rows).has("operateEmpName")).isTrue();
        assertThat(rowById(d.getId(), rows).path("operateEmpName").isNull()).isTrue();
        assertThat(rowById(e.getId(), rows).path("operateEmpName").asText())
                .isEqualTo(empMapper.selectById(1L).getName());

        // 我们插入的 5 条日志相对顺序：同时间 id 大在前；不同时间新的在前 → d, c, e, b, a
        List<Long> ourIds = new ArrayList<>(List.of(a.getId(), b.getId(), c.getId(), d.getId(), e.getId()));
        List<Long> actualOurOrder = new ArrayList<>();
        for (JsonNode row : rows) {
            long id = row.path("id").asLong();
            if (ourIds.contains(id)) {
                actualOurOrder.add(id);
            }
        }
        assertThat(actualOurOrder).containsExactly(d.getId(), c.getId(), e.getId(), b.getId(), a.getId());

        // 分页：按整表顺序（pageSize=2）切片
        List<Long> fullIds = idsOf(rows);
        for (int pageNo = 1; pageNo <= 3; pageNo++) {
            JsonNode paged = call(get("/log/page").param("page", String.valueOf(pageNo)).param("pageSize", "2"));
            assertThat(paged.path("data").path("total").asLong()).isEqualTo(total);
            int start = (pageNo - 1) * 2;
            List<Long> expected = start >= fullIds.size() ? List.of() : fullIds.subList(start, Math.min(start + 2, fullIds.size()));
            assertThat(idsOf(paged.path("data").path("rows"))).isEqualTo(expected);
        }

        // 默认分页：page=1、pageSize=10
        JsonNode defaultPage = call(get("/log/page"));
        assertThat(defaultPage.path("data").path("total").asLong()).isEqualTo(total);
        assertThat(defaultPage.path("data").path("rows").size()).isEqualTo((int) Math.min(10, total));

        // 分页参数校验
        for (String[] params : new String[][]{{"0", "10"}, {"1", "0"}, {"-1", "10"}, {"1", "-5"}}) {
            JsonNode bad = call(get("/log/page").param("page", params[0]).param("pageSize", params[1]));
            assertThat(bad.path("code").asInt()).isEqualTo(0);
            assertThat(bad.path("msg").asText()).isEqualTo("分页参数必须大于0");
            assertThat(bad.path("data").isNull()).isTrue();
        }
    }

    @Test
    void departmentAndEmployeeWritesAreLogged() throws Exception {
        long before = latestLogId();
        // 部门：新增、修改、查询参数删除、新增后路径删除
        assertThat(postJson(post("/depts"), Map.of("name", "日志测试部")).path("code").asInt()).isEqualTo(1);
        Department dept1 = findDepartment("日志测试部");
        assertThat(dept1).isNotNull();
        assertThat(postJson(put("/depts"), Map.of("id", dept1.getId(), "name", "日志测试改名部")).path("code").asInt())
                .isEqualTo(1);
        assertThat(postJson(post("/depts"), Map.of("name", "日志测试二部")).path("code").asInt()).isEqualTo(1);
        Department dept2 = findDepartment("日志测试二部");
        assertThat(call(delete("/depts").param("id", String.valueOf(dept2.getId()))).path("code").asInt()).isEqualTo(1);
        assertThat(postJson(post("/depts"), Map.of("name", "日志测试三部")).path("code").asInt()).isEqualTo(1);
        Department dept3 = findDepartment("日志测试三部");
        assertThat(call(delete("/depts/{id}", dept3.getId())).path("code").asInt()).isEqualTo(1);

        List<OperateLog> deptLogs = logsAfter(before);
        assertThat(deptLogs).extracting(OperateLog::getClassName).containsOnly(DEPT_CLASS);
        assertThat(deptLogs).extracting(OperateLog::getMethodName)
                .containsExactly("add", "update", "add", "delete", "add", "deleteByPath");
        assertThat(deptLogs).extracting(OperateLog::getOperateEmpId).containsOnly(OPERATOR_ID);
        assertThat(deptLogs).extracting(OperateLog::getReturnValue).containsOnly(SUCCESS_RETURN);

        OperateLog deptAddLog = deptLogs.get(0);
        assertThat(deptAddLog.getMethodParams()).startsWith("[").contains("name=日志测试部");
        assertThat(deptAddLog.getCostTime()).isNotNull().isGreaterThanOrEqualTo(0L);
        assertThat(deptAddLog.getOperateTime()).isNotNull();
        assertThat(deptAddLog.getOperateEmpId()).isEqualTo(OPERATOR_ID);
        // 通过 /log/page 验证 operateEmpName 关联 == 员工 3 的姓名
        JsonNode deptLogRow = rowById(deptAddLog.getId(), allLogRows());
        assertThat(deptLogRow).isNotNull();
        assertThat(deptLogRow.path("operateEmpName").asText()).isEqualTo(empName(OPERATOR_ID));
        assertThat(deptLogRow.path("className").asText()).isEqualTo(DEPT_CLASS);
        assertThat(deptLogRow.path("methodName").asText()).isEqualTo("add");
        assertThat(deptLogRow.path("returnValue").asText()).isEqualTo(SUCCESS_RETURN);
        // 员工编辑日志的参数为 Department 的 Lombok @Data toString
        assertThat(deptLogs.get(1).getMethodParams()).contains("id=" + dept1.getId());

        // 员工：新增、修改、批量删除（查询参数 ids）
        long beforeEmp = latestLogId();
        Map<String, Object> empPayload = new LinkedHashMap<>();
        empPayload.put("username", "logtester");
        empPayload.put("name", "日志员工");
        empPayload.put("gender", 1);
        empPayload.put("phone", "13977770001");
        empPayload.put("job", 1);
        empPayload.put("salary", 8000);
        empPayload.put("entryDate", "2023-03-01");
        empPayload.put("deptId", 1);
        empPayload.put("exprList", List.of());
        assertThat(postJson(post("/emps"), empPayload).path("code").asInt()).isEqualTo(1);
        Emp createdEmp = findEmp("logtester");
        assertThat(createdEmp).isNotNull();

        Map<String, Object> empUpdate = new LinkedHashMap<>(empPayload);
        empUpdate.put("id", createdEmp.getId());
        empUpdate.put("name", "日志员工改");
        assertThat(postJson(put("/emps"), empUpdate).path("code").asInt()).isEqualTo(1);
        assertThat(call(delete("/emps").param("ids", String.valueOf(createdEmp.getId()))).path("code").asInt())
                .isEqualTo(1);

        List<OperateLog> empLogs = logsAfter(beforeEmp);
        assertThat(empLogs).extracting(OperateLog::getClassName).containsOnly(EMP_CLASS);
        assertThat(empLogs).extracting(OperateLog::getMethodName).containsExactly("add", "update", "delete");
        assertThat(empLogs).extracting(OperateLog::getOperateEmpId).containsOnly(OPERATOR_ID);
        assertThat(empLogs).extracting(OperateLog::getReturnValue).containsOnly(SUCCESS_RETURN);
        assertThat(empLogs.get(0).getMethodParams()).contains("username=logtester").contains("name=日志员工");
        assertThat(empLogs.get(1).getMethodParams()).contains("name=日志员工改");
        // 删除接口参数为 List<Long>，Arrays.toString 后是 [[id]]
        assertThat(empLogs.get(2).getMethodParams()).isEqualTo("[[" + createdEmp.getId() + "]]");
    }

    @Test
    void clazzAndStudentWritesAreLogged() throws Exception {
        // 班级：新增、修改、删除
        long beforeClazz = latestLogId();
        Map<String, Object> clazzPayload = new LinkedHashMap<>();
        clazzPayload.put("name", "日志班级");
        clazzPayload.put("room", "101");
        clazzPayload.put("beginDate", TODAY.toString());
        clazzPayload.put("endDate", TODAY.plusDays(10).toString());
        clazzPayload.put("masterId", 1);
        clazzPayload.put("subject", 1);
        assertThat(postJson(post("/clazzs"), clazzPayload).path("code").asInt()).isEqualTo(1);
        Clazz createdClazz = findClazz("日志班级");
        assertThat(createdClazz).isNotNull();

        Map<String, Object> clazzUpdate = new LinkedHashMap<>();
        clazzUpdate.put("id", createdClazz.getId());
        clazzUpdate.put("name", "日志班级改");
        clazzUpdate.put("beginDate", TODAY.toString());
        clazzUpdate.put("endDate", TODAY.plusDays(10).toString());
        clazzUpdate.put("room", null);
        clazzUpdate.put("masterId", null);
        clazzUpdate.put("subject", null);
        assertThat(postJson(put("/clazzs"), clazzUpdate).path("code").asInt()).isEqualTo(1);
        assertThat(call(delete("/clazzs/{id}", createdClazz.getId())).path("code").asInt()).isEqualTo(1);

        List<OperateLog> clazzLogs = logsAfter(beforeClazz);
        assertThat(clazzLogs).extracting(OperateLog::getClassName).containsOnly(CLAZZ_CLASS);
        assertThat(clazzLogs).extracting(OperateLog::getMethodName).containsExactly("add", "update", "delete");
        assertThat(clazzLogs).extracting(OperateLog::getOperateEmpId).containsOnly(OPERATOR_ID);
        assertThat(clazzLogs).extracting(OperateLog::getReturnValue).containsOnly(SUCCESS_RETURN);
        assertThat(clazzLogs.get(0).getMethodParams()).startsWith("[ClazzRequest(").contains("name=日志班级");
        assertThat(clazzLogs.get(1).getMethodParams()).contains("name=日志班级改");
        assertThat(clazzLogs.get(2).getMethodParams()).isEqualTo("[" + createdClazz.getId() + "]");

        // 学员：新增、修改、违纪、批量删除
        long beforeStudent = latestLogId();
        Map<String, Object> studentPayload = new LinkedHashMap<>();
        studentPayload.put("name", "日志学员");
        studentPayload.put("no", "TLOG0001");
        studentPayload.put("gender", 1);
        studentPayload.put("phone", "13977770002");
        studentPayload.put("degree", 4);
        studentPayload.put("isCollege", 1);
        studentPayload.put("clazzId", 1);
        assertThat(postJson(post("/students"), studentPayload).path("code").asInt()).isEqualTo(1);
        Student createdStudent = findStudent("TLOG0001");
        assertThat(createdStudent).isNotNull();

        Map<String, Object> studentUpdate = new LinkedHashMap<>();
        studentUpdate.put("id", createdStudent.getId());
        studentUpdate.put("name", "日志学员改");
        studentUpdate.put("no", "TLOG0001");
        studentUpdate.put("gender", 1);
        studentUpdate.put("phone", "13977770002");
        assertThat(postJson(put("/students"), studentUpdate).path("code").asInt()).isEqualTo(1);
        assertThat(call(put("/students/violation/{id}/{score}", createdStudent.getId(), 2)).path("code").asInt())
                .isEqualTo(1);
        assertThat(call(delete("/students/{ids}", String.valueOf(createdStudent.getId()))).path("code").asInt())
                .isEqualTo(1);

        List<OperateLog> studentLogs = logsAfter(beforeStudent);
        assertThat(studentLogs).extracting(OperateLog::getClassName).containsOnly(STUDENT_CLASS);
        assertThat(studentLogs).extracting(OperateLog::getMethodName)
                .containsExactly("add", "update", "violation", "delete");
        assertThat(studentLogs).extracting(OperateLog::getOperateEmpId).containsOnly(OPERATOR_ID);
        assertThat(studentLogs).extracting(OperateLog::getReturnValue).containsOnly(SUCCESS_RETURN);
        assertThat(studentLogs.get(0).getMethodParams()).startsWith("[StudentRequest(").contains("name=日志学员");
        assertThat(studentLogs.get(1).getMethodParams()).contains("name=日志学员改");
        assertThat(studentLogs.get(2).getMethodParams())
                .isEqualTo("[" + createdStudent.getId() + ", 2]");
        assertThat(studentLogs.get(3).getMethodParams()).isEqualTo("[[" + createdStudent.getId() + "]]");
        assertThat(studentLogs.get(2).getCostTime()).isNotNull().isGreaterThanOrEqualTo(0L);

        // 违纪日志通过 /log/page 关联到操作人姓名
        JsonNode violationRow = rowById(studentLogs.get(2).getId(), allLogRows());
        assertThat(violationRow).isNotNull();
        assertThat(violationRow.path("operateEmpName").asText()).isEqualTo(empName(OPERATOR_ID));
        assertThat(violationRow.path("methodName").asText()).isEqualTo("violation");
    }

    @Test
    void queriesAndLoginAreNotLogged() throws Exception {
        long beforeCount = operateLogMapper.selectCount(null);
        long beforeLatest = latestLogId();

        for (String path : List.of("/depts", "/depts/1", "/emps", "/emps/list", "/emps/1", "/api/health",
                "/clazzs", "/clazzs/list", "/clazzs/1", "/students", "/students/1",
                "/report/empGenderData", "/report/empJobData", "/report/studentDegreeData",
                "/report/studentCountData", "/log/page")) {
            assertThat(call(get(path)).path("code").asInt()).as("GET %s 应成功", path).isEqualTo(1);
        }
        // 登录不记录日志
        JsonNode login = call(post("/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"nobodyuser\",\"password\":\"123456\"}"));
        assertThat(login.path("code").asInt()).isEqualTo(0);
        // 请求在进入 Controller 之前就失败（路径参数类型错误），切面未触发，也不记录日志
        JsonNode badPath = call(delete("/students/abc"));
        assertThat(badPath.path("code").asInt()).isEqualTo(0);
        assertThat(badPath.path("msg").asText()).isEqualTo("参数类型错误: ids");

        assertThat(operateLogMapper.selectCount(null)).isEqualTo(beforeCount);
        assertThat(latestLogId()).isEqualTo(beforeLatest);
    }

    @Test
    void failedBusinessOperationIsLoggedAsExceptionAndRethrown() throws Exception {
        // 修改不存在的班级：Controller 抛出 BizException → 记录 "异常: 班级不存在" 并继续抛出 → 全局处理器返回 code=0
        long before = latestLogId();
        Map<String, Object> clazzPayload = new LinkedHashMap<>();
        clazzPayload.put("id", 999999L);
        clazzPayload.put("name", "不存在的班级");
        clazzPayload.put("beginDate", TODAY.toString());
        clazzPayload.put("endDate", TODAY.plusDays(1).toString());
        JsonNode failed = postJson(put("/clazzs"), clazzPayload);
        assertThat(failed.path("code").asInt()).isEqualTo(0);
        assertThat(failed.path("msg").asText()).isEqualTo("班级不存在");
        assertThat(failed.path("data").isNull()).isTrue();

        List<OperateLog> logs = logsAfter(before);
        assertThat(logs).hasSize(1);
        OperateLog failedLog = logs.get(0);
        assertThat(failedLog.getClassName()).isEqualTo(CLAZZ_CLASS);
        assertThat(failedLog.getMethodName()).isEqualTo("update");
        assertThat(failedLog.getReturnValue()).isEqualTo("异常: 班级不存在");
        assertThat(failedLog.getMethodParams()).contains("id=999999");
        assertThat(failedLog.getOperateEmpId()).isEqualTo(OPERATOR_ID);
        assertThat(failedLog.getOperateTime()).isNotNull();
        assertThat(failedLog.getCostTime()).isNotNull().isGreaterThanOrEqualTo(0L);
        // 异常日志同样可在 /log/page 看到并关联操作人
        JsonNode row = rowById(failedLog.getId(), allLogRows());
        assertThat(row).isNotNull();
        assertThat(row.path("returnValue").asText()).isEqualTo("异常: 班级不存在");
        assertThat(row.path("operateEmpName").asText()).isEqualTo(empName(OPERATOR_ID));

        // 违纪不存在的学员
        long beforeViolation = latestLogId();
        JsonNode violationFailed = call(put("/students/violation/{id}/{score}", 999999L, 2));
        assertThat(violationFailed.path("code").asInt()).isEqualTo(0);
        assertThat(violationFailed.path("msg").asText()).isEqualTo("学员不存在");
        List<OperateLog> violationLogs = logsAfter(beforeViolation);
        assertThat(violationLogs).hasSize(1);
        assertThat(violationLogs.get(0).getClassName()).isEqualTo(STUDENT_CLASS);
        assertThat(violationLogs.get(0).getMethodName()).isEqualTo("violation");
        assertThat(violationLogs.get(0).getReturnValue()).isEqualTo("异常: 学员不存在");
        assertThat(violationLogs.get(0).getMethodParams()).isEqualTo("[999999, 2]");

        // 删除仍有学员的班级
        long beforeDelete = latestLogId();
        JsonNode deleteFailed = call(delete("/clazzs/{id}", 1L));
        assertThat(deleteFailed.path("code").asInt()).isEqualTo(0);
        assertThat(deleteFailed.path("msg").asText()).isEqualTo("该班级下存在学员，无法删除");
        List<OperateLog> deleteLogs = logsAfter(beforeDelete);
        assertThat(deleteLogs).hasSize(1);
        assertThat(deleteLogs.get(0).getMethodName()).isEqualTo("delete");
        assertThat(deleteLogs.get(0).getReturnValue()).isEqualTo("异常: 该班级下存在学员，无法删除");
        assertThat(deleteLogs.get(0).getMethodParams()).isEqualTo("[1]");

        // 新增时的业务校验异常
        long beforeAdd = latestLogId();
        Map<String, Object> badAdd = new LinkedHashMap<>();
        badAdd.put("name", " ");
        badAdd.put("beginDate", TODAY.toString());
        badAdd.put("endDate", TODAY.plusDays(1).toString());
        JsonNode addFailed = postJson(post("/clazzs"), badAdd);
        assertThat(addFailed.path("code").asInt()).isEqualTo(0);
        assertThat(addFailed.path("msg").asText()).isEqualTo("班级名称不能为空");
        List<OperateLog> addLogs = logsAfter(beforeAdd);
        assertThat(addLogs).hasSize(1);
        assertThat(addLogs.get(0).getMethodName()).isEqualTo("add");
        assertThat(addLogs.get(0).getReturnValue()).isEqualTo("异常: 班级名称不能为空");
        assertThat(addLogs.get(0).getMethodParams()).startsWith("[ClazzRequest(");
    }

    @Test
    void longMethodParamsAreTruncatedTo2000Chars() throws Exception {
        long before = latestLogId();
        Map<String, Object> payload = new LinkedHashMap<>();
        long nameSize = 2500;
        payload.put("name", "a".repeat((int) nameSize));
        payload.put("beginDate", TODAY.toString());
        payload.put("endDate", TODAY.plusDays(1).toString());
        JsonNode response = postJson(post("/clazzs"), payload);
        assertThat(response.path("code").asInt()).isEqualTo(0);
        assertThat(response.path("msg").asText()).isEqualTo("班级名称长度必须为2-30位");

        List<OperateLog> logs = logsAfter(before);
        assertThat(logs).hasSize(1);
        OperateLog log = logs.get(0);
        // methodParams 入库前截断到 2000 字符
        assertThat(log.getMethodParams()).hasSize(2000);
        assertThat(log.getMethodParams()).startsWith("[ClazzRequest(");
        assertThat(log.getMethodParams()).isEqualTo(log.getMethodParams().substring(0, 2000));
        // 异常信息较短，returnValue 不截断
        assertThat(log.getReturnValue()).isEqualTo("异常: 班级名称长度必须为2-30位");
        assertThat(log.getReturnValue().length()).isLessThanOrEqualTo(2000);
    }

    @Test
    void requiresToken() throws Exception {
        List<MockHttpServletRequestBuilder> requests = new ArrayList<>();
        requests.add(get("/log/page"));
        requests.add(post("/depts").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"未登录部门\"}"));
        requests.add(put("/clazzs").contentType(MediaType.APPLICATION_JSON)
                .content("{\"id\":1,\"name\":\"未登录班级\",\"beginDate\":\"2026-12-01\",\"endDate\":\"2026-12-31\"}"));
        requests.add(delete("/students/1"));
        for (MockHttpServletRequestBuilder request : requests) {
            MvcResult result = mockMvc.perform(request).andExpect(status().isUnauthorized()).andReturn();
            JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
            assertThat(body.path("code").asInt()).isEqualTo(0);
            assertThat(body.path("msg").asText()).isEqualTo("未登录");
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

    private OperateLog insertLog(Long empId, LocalDateTime time, String className, String methodName,
                                 String params, String returnValue, long costTime) {
        OperateLog log = new OperateLog();
        log.setOperateEmpId(empId);
        log.setOperateTime(time);
        log.setClassName(className);
        log.setMethodName(methodName);
        log.setMethodParams(params);
        log.setReturnValue(returnValue);
        log.setCostTime(costTime);
        operateLogMapper.insert(log);
        return log;
    }

    private long latestLogId() {
        OperateLog latest = operateLogMapper.selectOne(new LambdaQueryWrapper<OperateLog>()
                .orderByDesc(OperateLog::getId).last("LIMIT 1"));
        return latest == null ? 0L : latest.getId();
    }

    private List<OperateLog> logsAfter(long id) {
        return operateLogMapper.selectList(new LambdaQueryWrapper<OperateLog>()
                .gt(OperateLog::getId, id).orderByAsc(OperateLog::getId));
    }

    private JsonNode allLogRows() throws Exception {
        long total = operateLogMapper.selectCount(null);
        return call(get("/log/page").param("page", "1")
                .param("pageSize", String.valueOf(total + 10))).path("data").path("rows");
    }

    private JsonNode rowById(long id, JsonNode rows) {
        for (JsonNode row : rows) {
            if (row.path("id").asLong() == id) {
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

    private String empName(long empId) {
        Emp emp = empMapper.selectById(empId);
        return emp == null ? null : emp.getName();
    }

    private Department findDepartment(String name) {
        return departmentMapper.selectOne(new LambdaQueryWrapper<Department>()
                .eq(Department::getName, name).last("LIMIT 1"));
    }

    private Emp findEmp(String username) {
        return empMapper.selectOne(new LambdaQueryWrapper<Emp>().eq(Emp::getUsername, username));
    }

    private Clazz findClazz(String name) {
        return clazzMapper.selectOne(new LambdaQueryWrapper<Clazz>().eq(Clazz::getName, name)
                .orderByDesc(Clazz::getId).last("LIMIT 1"));
    }

    private Student findStudent(String no) {
        return studentMapper.selectOne(new LambdaQueryWrapper<Student>().eq(Student::getNo, no));
    }
}
