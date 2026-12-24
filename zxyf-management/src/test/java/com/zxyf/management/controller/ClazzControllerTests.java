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
 * 班级管理 6 个接口（/clazzs）集成测试，每个用例事务回滚。
 * 覆盖：分页/筛选/排序、状态按当天实时计算、masterName、基础字段响应、全部校验文案、删除约束与 401。
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ClazzControllerTests {

    private static final LocalDate TODAY = LocalDate.now();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ClazzMapper clazzMapper;

    @Autowired
    private StudentMapper studentMapper;

    @Autowired
    private EmpMapper empMapper;

    @Autowired
    private JwtUtil jwtUtil;

    private String token;

    @BeforeEach
    void initToken() {
        token = jwtUtil.generateToken(1L, "tester");
    }

    @Test
    void pageSupportsPaginationFiltersSortingAndComputedStatus() throws Exception {
        long total = clazzMapper.selectCount(null);

        JsonNode page = call(get("/clazzs").param("page", "1").param("pageSize", "100"));
        assertThat(page.path("code").asInt()).isEqualTo(1);
        assertThat(page.path("msg").asText()).isEqualTo("success");
        assertThat(page.path("data").path("total").asLong()).isEqualTo(total);
        JsonNode rows = page.path("data").path("rows");
        assertThat(rows.isArray()).isTrue();
        assertThat(rows.size()).isEqualTo((int) total);

        Map<Long, String> clazzNames = new LinkedHashMap<>();
        for (Clazz clazz : clazzMapper.selectList(null)) {
            clazzNames.put(clazz.getId(), clazz.getName());
        }
        for (JsonNode row : rows) {
            // 列表行字段：基础字段 + masterName + status
            for (String field : List.of("id", "name", "room", "beginDate", "endDate", "masterId",
                    "subject", "createTime", "updateTime", "masterName", "status")) {
                assertThat(row.has(field)).as("列表行应包含字段 %s", field).isTrue();
            }
            long id = row.path("id").asLong();
            assertThat(row.path("name").asText()).isEqualTo(clazzNames.get(id));
            // status 按当天日期实时计算
            assertThat(row.path("status").asText()).isEqualTo(
                    expectedStatus(row.path("beginDate").asText(), row.path("endDate").asText()));
            // masterName 按 master_id 查 emp.name
            if (row.path("masterId").isNull()) {
                assertThat(row.path("masterName").isNull()).isTrue();
            } else {
                assertThat(row.path("masterName").asText())
                        .isEqualTo(empMapper.selectById(row.path("masterId").asLong()).getName());
            }
        }
        assertClazzRowsSorted(rows);

        // 种子数据：班级 1（2026-11-01 ~ 2027-05-01）在基准日期 2026-12-23 应为已开班
        JsonNode seedRow = findRow(rows, "id", 1L);
        assertThat(seedRow).isNotNull();
        assertThat(seedRow.path("masterName").asText()).isEqualTo(empMapper.selectById(2L).getName());
        assertThat(seedRow.path("status").asText())
                .isEqualTo(expectedStatus(seedRow.path("beginDate").asText(), seedRow.path("endDate").asText()));
        assertThat(seedRow.path("room").asText()).isEqualTo("101");
        assertThat(seedRow.path("subject").asInt()).isEqualTo(1);

        // 用相对今天的日期确定性覆盖三种状态与边界（含 beginDate==today、today==endDate）
        createClazz("状态未开班班", TODAY.plusDays(1), TODAY.plusDays(30));
        createClazz("状态已开班班", TODAY.minusDays(10), TODAY.plusDays(10));
        createClazz("状态边界班", TODAY, TODAY);
        createClazz("状态已结课班", TODAY.minusDays(30), TODAY.minusDays(1));

        JsonNode byStatusName = call(get("/clazzs").param("name", "状态").param("page", "1").param("pageSize", "100"));
        assertThat(byStatusName.path("data").path("total").asLong()).isEqualTo(4);
        JsonNode statusRows = byStatusName.path("data").path("rows");
        assertThat(rowStatus(statusRows, "状态未开班班")).isEqualTo("未开班");
        assertThat(rowStatus(statusRows, "状态已开班班")).isEqualTo("已开班");
        assertThat(rowStatus(statusRows, "状态边界班")).isEqualTo("已开班");
        assertThat(rowStatus(statusRows, "状态已结课班")).isEqualTo("已结课");

        // 开班日期范围过滤：begin/end 都落在班级 beginDate 上
        JsonNode exactDay = call(get("/clazzs")
                .param("name", "状态")
                .param("begin", TODAY.toString()).param("end", TODAY.toString())
                .param("page", "1").param("pageSize", "100"));
        assertThat(exactDay.path("data").path("total").asLong()).isEqualTo(1);
        assertThat(exactDay.path("data").path("rows").get(0).path("name").asText()).isEqualTo("状态边界班");

        // 仅传 begin
        JsonNode onlyBegin = call(get("/clazzs").param("name", "状态")
                .param("begin", TODAY.plusDays(1).toString())
                .param("page", "1").param("pageSize", "100"));
        assertThat(onlyBegin.path("data").path("total").asLong()).isEqualTo(1);
        for (JsonNode row : onlyBegin.path("data").path("rows")) {
            assertThat(LocalDate.parse(row.path("beginDate").asText())).isAfterOrEqualTo(TODAY.plusDays(1));
        }
        assertThat(containsName(onlyBegin.path("data").path("rows"), "状态未开班班")).isTrue();

        // 仅传 end
        JsonNode onlyEnd = call(get("/clazzs").param("name", "状态")
                .param("end", TODAY.minusDays(1).toString())
                .param("page", "1").param("pageSize", "100"));
        assertThat(onlyEnd.path("data").path("total").asLong()).isEqualTo(2);
        for (JsonNode row : onlyEnd.path("data").path("rows")) {
            assertThat(LocalDate.parse(row.path("beginDate").asText())).isBeforeOrEqualTo(TODAY.minusDays(1));
        }

        // 名称模糊过滤
        JsonNode byName = call(get("/clazzs").param("name", "边界").param("page", "1").param("pageSize", "100"));
        assertThat(byName.path("data").path("total").asLong()).isEqualTo(1);
        assertThat(byName.path("data").path("rows").get(0).path("name").asText()).isEqualTo("状态边界班");

        // 参数校验
        assertThat(call(get("/clazzs").param("page", "0").param("pageSize", "10")).path("msg").asText())
                .isEqualTo("分页参数必须大于0");
        assertThat(call(get("/clazzs").param("page", "1").param("pageSize", "0")).path("msg").asText())
                .isEqualTo("分页参数必须大于0");
        assertThat(call(get("/clazzs").param("page", "-1").param("pageSize", "10")).path("msg").asText())
                .isEqualTo("分页参数必须大于0");
        JsonNode badRange = call(get("/clazzs")
                .param("begin", TODAY.toString()).param("end", TODAY.minusDays(1).toString()));
        assertThat(badRange.path("code").asInt()).isEqualTo(0);
        assertThat(badRange.path("msg").asText()).isEqualTo("开班开始日期不能晚于结束日期");
        JsonNode badBegin = call(get("/clazzs").param("begin", "2026/01/01"));
        assertThat(badBegin.path("code").asInt()).isEqualTo(0);
        assertThat(badBegin.path("msg").asText()).isEqualTo("参数类型错误: begin");
    }

    @Test
    void masterNameIsNullWhenMasterMissingOrBlank() throws Exception {
        // 直接写入 master_id 指向不存在员工的班级：masterName 应为 null 且字段仍存在
        Clazz missingMaster = new Clazz();
        missingMaster.setName("无班主任班级");
        missingMaster.setBeginDate(TODAY.minusDays(1));
        missingMaster.setEndDate(TODAY.plusDays(1));
        missingMaster.setMasterId(999999L);
        clazzMapper.insert(missingMaster);

        JsonNode rows = call(get("/clazzs").param("name", "无班主任班级").param("page", "1").param("pageSize", "10"))
                .path("data").path("rows");
        assertThat(rows.size()).isEqualTo(1);
        assertThat(rows.get(0).has("masterName")).isTrue();
        assertThat(rows.get(0).path("masterName").isNull()).isTrue();
        assertThat(rows.get(0).has("room")).isTrue();
        assertThat(rows.get(0).path("room").isNull()).isTrue();
        assertThat(rows.get(0).path("masterId").asLong()).isEqualTo(999999L);
        assertThat(rows.get(0).has("subject")).isTrue();
        assertThat(rows.get(0).path("subject").isNull()).isTrue();

        // 员工存在但 name 为空（纯空白）时 masterName 也应为 null
        Emp blankName = new Emp();
        blankName.setUsername("blankmaster");
        blankName.setName(" ");
        blankName.setGender("男");
        blankName.setPhone("13966660001");
        empMapper.insert(blankName);
        Clazz blankMaster = new Clazz();
        blankMaster.setName("空白班主任班");
        blankMaster.setBeginDate(TODAY);
        blankMaster.setEndDate(TODAY.plusDays(10));
        blankMaster.setMasterId(blankName.getId());
        clazzMapper.insert(blankMaster);

        JsonNode blankRows = call(get("/clazzs").param("name", "空白班主任班")
                .param("page", "1").param("pageSize", "10")).path("data").path("rows");
        assertThat(blankRows.size()).isEqualTo(1);
        assertThat(blankRows.get(0).has("masterName")).isTrue();
        assertThat(blankRows.get(0).path("masterName").isNull()).isTrue();
    }

    @Test
    void listAllAndGetByIdReturnBasicFieldsOnly() throws Exception {
        List<Clazz> expected = clazzMapper.selectList(new LambdaQueryWrapper<Clazz>()
                .orderByDesc(Clazz::getUpdateTime).orderByDesc(Clazz::getId));

        JsonNode list = call(get("/clazzs/list"));
        assertThat(list.path("code").asInt()).isEqualTo(1);
        assertThat(list.path("msg").asText()).isEqualTo("success");
        JsonNode data = list.path("data");
        assertThat(data.isArray()).isTrue();
        assertThat(data.size()).isEqualTo(expected.size());
        for (int i = 0; i < expected.size(); i++) {
            JsonNode item = data.get(i);
            assertThat(item.path("id").asLong()).isEqualTo(expected.get(i).getId());
            assertThat(item.path("name").asText()).isEqualTo(expected.get(i).getName());
            for (String field : List.of("id", "name", "room", "beginDate", "endDate", "masterId",
                    "subject", "createTime", "updateTime")) {
                assertThat(item.has(field)).as("基础字段响应应包含 %s", field).isTrue();
            }
            // list 不返回 masterName、status
            assertThat(item.has("masterName")).isFalse();
            assertThat(item.has("status")).isFalse();
        }

        Clazz seed = clazzMapper.selectById(1L);
        JsonNode detail = call(get("/clazzs/{id}", 1L));
        assertThat(detail.path("code").asInt()).isEqualTo(1);
        assertThat(detail.path("msg").asText()).isEqualTo("success");
        JsonNode detailData = detail.path("data");
        assertThat(detailData.path("id").asLong()).isEqualTo(1L);
        assertThat(detailData.path("name").asText()).isEqualTo(seed.getName());
        assertThat(detailData.path("room").asText()).isEqualTo(seed.getRoom());
        assertThat(detailData.path("beginDate").asText()).isEqualTo(seed.getBeginDate().toString());
        assertThat(detailData.path("endDate").asText()).isEqualTo(seed.getEndDate().toString());
        assertThat(detailData.path("masterId").asLong()).isEqualTo(seed.getMasterId());
        assertThat(detailData.path("subject").asInt()).isEqualTo(seed.getSubject());
        assertThat(detailData.has("masterName")).isFalse();
        assertThat(detailData.has("status")).isFalse();

        JsonNode notFound = call(get("/clazzs/{id}", 999999L));
        assertThat(notFound.path("code").asInt()).isEqualTo(0);
        assertThat(notFound.path("msg").asText()).isEqualTo("班级不存在");
        assertThat(notFound.path("data").isNull()).isTrue();

        JsonNode badId = call(get("/clazzs/{id}", "abc"));
        assertThat(badId.path("code").asInt()).isEqualTo(0);
        assertThat(badId.path("msg").asText()).isEqualTo("参数类型错误: id");
    }

    @Test
    void addClazzPersistsFieldsAndValidatesEveryRule() throws Exception {
        // 名称/教室/学科/班主任均传值，名称与教室需 trim 后保存
        Map<String, Object> payload = clazzPayload("  接口测试班级  ", TODAY, TODAY.plusDays(10));
        payload.put("room", " 101 ");
        payload.put("masterId", 2);
        payload.put("subject", 1);
        JsonNode added = postJson(post("/clazzs"), payload);
        assertThat(added.path("code").asInt()).isEqualTo(1);
        assertThat(added.path("msg").asText()).isEqualTo("success");
        assertThat(added.path("data").isNull()).isTrue();

        Clazz created = findByName("接口测试班级");
        assertThat(created).isNotNull();
        assertThat(created.getName()).isEqualTo("接口测试班级");
        assertThat(created.getRoom()).isEqualTo("101");
        assertThat(created.getBeginDate()).isEqualTo(TODAY);
        assertThat(created.getEndDate()).isEqualTo(TODAY.plusDays(10));
        assertThat(created.getMasterId()).isEqualTo(2L);
        assertThat(created.getSubject()).isEqualTo(1);
        assertThat(created.getCreateTime()).isNotNull();
        assertThat(created.getUpdateTime()).isNotNull();

        // 仅必填字段：room/masterId/subject 可为空
        Map<String, Object> minimal = new LinkedHashMap<>();
        minimal.put("name", "最简班级");
        minimal.put("beginDate", TODAY.toString());
        minimal.put("endDate", TODAY.plusDays(1).toString());
        assertThat(postJson(post("/clazzs"), minimal).path("code").asInt()).isEqualTo(1);
        Clazz minimalCreated = findByName("最简班级");
        assertThat(minimalCreated).isNotNull();
        assertThat(minimalCreated.getRoom()).isNull();
        assertThat(minimalCreated.getMasterId()).isNull();
        assertThat(minimalCreated.getSubject()).isNull();

        // 教室：原始长度 22（含首尾空格），trim 后 20 位，允许保存并保存 trim 后值
        Map<String, Object> roomBoundary = clazzPayload("教室边界班", TODAY, TODAY.plusDays(1));
        roomBoundary.put("room", " " + "R".repeat(20) + " ");
        assertThat(postJson(post("/clazzs"), roomBoundary).path("code").asInt()).isEqualTo(1);
        Clazz roomSaved = findByName("教室边界班");
        assertThat(roomSaved.getRoom()).isEqualTo("R".repeat(20));
        assertThat(roomSaved.getRoom().length()).isEqualTo(20);

        // 名称 30 位边界允许保存
        String name30 = "N".repeat(30);
        Map<String, Object> nameBoundary = clazzPayload(name30, TODAY, TODAY.plusDays(1));
        assertThat(postJson(post("/clazzs"), nameBoundary).path("code").asInt()).isEqualTo(1);
        assertThat(findByName(name30)).isNotNull();

        long countBeforeInvalid = clazzMapper.selectCount(null);

        // 名称校验
        assertAddFails(withoutKey(clazzPayload("合法班级", TODAY, TODAY.plusDays(1)), "name"), "班级名称不能为空");
        Map<String, Object> blankName = clazzPayload("合法班级", TODAY, TODAY.plusDays(1));
        blankName.put("name", "   ");
        assertAddFails(blankName, "班级名称不能为空");
        Map<String, Object> shortName = clazzPayload("A", TODAY, TODAY.plusDays(1));
        assertAddFails(shortName, "班级名称长度必须为2-30位");
        Map<String, Object> longName = clazzPayload("A".repeat(31), TODAY, TODAY.plusDays(1));
        assertAddFails(longName, "班级名称长度必须为2-30位");
        Map<String, Object> trimmedShortName = clazzPayload(" A ", TODAY, TODAY.plusDays(1));
        assertAddFails(trimmedShortName, "班级名称长度必须为2-30位");

        // 教室长度 > 20
        Map<String, Object> longRoom = clazzPayload("合法班级", TODAY, TODAY.plusDays(1));
        longRoom.put("room", "R".repeat(21));
        assertAddFails(longRoom, "教室名称长度不能超过20位");

        // 日期校验
        assertAddFails(withoutKey(clazzPayload("合法班级", TODAY, TODAY.plusDays(1)), "beginDate"), "开班日期不能为空");
        assertAddFails(withoutKey(clazzPayload("合法班级", TODAY, TODAY.plusDays(1)), "endDate"), "结课日期不能为空");
        Map<String, Object> reversed = clazzPayload("合法班级", TODAY, TODAY.minusDays(1));
        assertAddFails(reversed, "结课日期不能早于开班日期");

        // 班主任是否存在
        Map<String, Object> badMaster = clazzPayload("合法班级", TODAY, TODAY.plusDays(1));
        badMaster.put("masterId", 999999);
        assertAddFails(badMaster, "班主任不存在");

        // 学科 1-9
        for (int subject : new int[]{0, 10, -1}) {
            Map<String, Object> badSubject = clazzPayload("合法班级", TODAY, TODAY.plusDays(1));
            badSubject.put("subject", subject);
            assertAddFails(badSubject, "学科参数错误");
        }

        // 校验失败不应新增任何班级
        assertThat(clazzMapper.selectCount(null)).isEqualTo(countBeforeInvalid);

        // 请求体日期格式错误（月份未补零）由全局异常处理器返回友好文案
        JsonNode badDate = postRaw(post("/clazzs"),
                "{\"name\":\"日期格式测试\",\"beginDate\":\"2027-1-1\",\"endDate\":\"2027-02-01\"}");
        assertThat(badDate.path("code").asInt()).isEqualTo(0);
        assertThat(badDate.path("msg").asText())
                .isEqualTo("请求体格式错误：字段 beginDate 的日期格式应为 yyyy-MM-dd");
    }

    @Test
    void updateClazzUpdatesAndClearsFieldsAndValidates() throws Exception {
        Map<String, Object> createPayload = clazzPayload("待修改班级", TODAY, TODAY.plusDays(10));
        createPayload.put("room", "101");
        createPayload.put("masterId", 1);
        createPayload.put("subject", 3);
        assertThat(postJson(post("/clazzs"), createPayload).path("code").asInt()).isEqualTo(1);
        Clazz created = findByName("待修改班级");
        assertThat(created).isNotNull();

        // 等待 1 秒以上，验证 update_time 刷新后列表排序置顶（数据库 DATETIME 秒级精度）
        Thread.sleep(1100);

        Map<String, Object> updatePayload = clazzPayload("修改后班级", TODAY.minusDays(5), TODAY.plusDays(20));
        updatePayload.put("id", created.getId());
        updatePayload.put("room", null);
        updatePayload.put("masterId", 2);
        updatePayload.put("subject", 9);
        JsonNode updated = postJson(put("/clazzs"), updatePayload);
        assertThat(updated.path("code").asInt()).isEqualTo(1);
        assertThat(updated.path("msg").asText()).isEqualTo("success");
        assertThat(updated.path("data").isNull()).isTrue();

        Clazz afterUpdate = clazzMapper.selectById(created.getId());
        assertThat(afterUpdate.getName()).isEqualTo("修改后班级");
        assertThat(afterUpdate.getRoom()).isNull();
        assertThat(afterUpdate.getBeginDate()).isEqualTo(TODAY.minusDays(5));
        assertThat(afterUpdate.getEndDate()).isEqualTo(TODAY.plusDays(20));
        assertThat(afterUpdate.getMasterId()).isEqualTo(2L);
        assertThat(afterUpdate.getSubject()).isEqualTo(9);
        assertThat(afterUpdate.getUpdateTime()).isAfter(created.getUpdateTime());

        // 修改后排在分页第一位，且列表行返回新的 masterName 与实时 status
        JsonNode firstPage = call(get("/clazzs").param("page", "1").param("pageSize", "1"));
        assertThat(firstPage.path("data").path("rows").get(0).path("id").asLong()).isEqualTo(created.getId());
        JsonNode firstRow = firstPage.path("data").path("rows").get(0);
        assertThat(firstRow.path("masterName").asText()).isEqualTo(empMapper.selectById(2L).getName());
        assertThat(firstRow.path("status").asText())
                .isEqualTo(expectedStatus(TODAY.minusDays(5).toString(), TODAY.plusDays(20).toString()));

        // 清空可选字段：room/masterId/subject 传 null 必须落库为 NULL
        Map<String, Object> clearPayload = clazzPayload("清空可选班级", TODAY, TODAY.plusDays(1));
        clearPayload.put("id", created.getId());
        clearPayload.put("room", null);
        clearPayload.put("masterId", null);
        clearPayload.put("subject", null);
        assertThat(postJson(put("/clazzs"), clearPayload).path("code").asInt()).isEqualTo(1);
        Clazz cleared = clazzMapper.selectById(created.getId());
        assertThat(cleared.getRoom()).isNull();
        assertThat(cleared.getMasterId()).isNull();
        assertThat(cleared.getSubject()).isNull();

        JsonNode clearedRows = call(get("/clazzs").param("name", "清空可选班级")
                .param("page", "1").param("pageSize", "10")).path("data").path("rows");
        assertThat(clearedRows.size()).isEqualTo(1);
        assertThat(clearedRows.get(0).has("masterName")).isTrue();
        assertThat(clearedRows.get(0).path("masterName").isNull()).isTrue();
        assertThat(clearedRows.get(0).has("room")).isTrue();
        assertThat(clearedRows.get(0).path("room").isNull()).isTrue();
        assertThat(clearedRows.get(0).has("subject")).isTrue();
        assertThat(clearedRows.get(0).path("subject").isNull()).isTrue();
        assertThat(clearedRows.get(0).path("status").asText()).isEqualTo("已开班");

        // 详情返回基础字段（不含 masterName/status）
        JsonNode detail = call(get("/clazzs/{id}", created.getId()));
        assertThat(detail.path("data").path("name").asText()).isEqualTo("清空可选班级");
        assertThat(detail.path("data").has("masterName")).isFalse();
        assertThat(detail.path("data").has("status")).isFalse();

        // 修改校验
        Map<String, Object> missingId = clazzPayload("合法班级", TODAY, TODAY.plusDays(1));
        assertThat(postJson(put("/clazzs"), missingId).path("msg").asText()).isEqualTo("班级ID不能为空");

        Map<String, Object> unknownId = clazzPayload("合法班级", TODAY, TODAY.plusDays(1));
        unknownId.put("id", 999999L);
        JsonNode unknownResp = postJson(put("/clazzs"), unknownId);
        assertThat(unknownResp.path("code").asInt()).isEqualTo(0);
        assertThat(unknownResp.path("msg").asText()).isEqualTo("班级不存在");
        assertThat(unknownResp.path("data").isNull()).isTrue();

        Map<String, Object> blankName = clazzPayload(" ", TODAY, TODAY.plusDays(1));
        blankName.put("id", created.getId());
        assertUpdateFails(blankName, "班级名称不能为空");
        Map<String, Object> reversed = clazzPayload("合法班级", TODAY, TODAY.minusDays(1));
        reversed.put("id", created.getId());
        assertUpdateFails(reversed, "结课日期不能早于开班日期");
        Map<String, Object> badMaster = clazzPayload("合法班级", TODAY, TODAY.plusDays(1));
        badMaster.put("id", created.getId());
        badMaster.put("masterId", 999999);
        assertUpdateFails(badMaster, "班主任不存在");
        Map<String, Object> badSubject = clazzPayload("合法班级", TODAY, TODAY.plusDays(1));
        badSubject.put("id", created.getId());
        badSubject.put("subject", 10);
        assertUpdateFails(badSubject, "学科参数错误");
    }

    @Test
    void deleteClazzChecksExistenceAndStudents() throws Exception {
        // 无学员的班级可删除
        createClazz("待删除班级", TODAY, TODAY.plusDays(1));
        Clazz deletable = findByName("待删除班级");
        assertThat(deletable).isNotNull();

        JsonNode deleted = call(delete("/clazzs/{id}", deletable.getId()));
        assertThat(deleted.path("code").asInt()).isEqualTo(1);
        assertThat(deleted.path("msg").asText()).isEqualTo("success");
        assertThat(deleted.path("data").isNull()).isTrue();
        assertThat(clazzMapper.selectById(deletable.getId())).isNull();

        // 再删一次：班级不存在
        JsonNode again = call(delete("/clazzs/{id}", deletable.getId()));
        assertThat(again.path("code").asInt()).isEqualTo(0);
        assertThat(again.path("msg").asText()).isEqualTo("班级不存在");

        // 种子班级 1 下存在 3 名学员，无法删除
        JsonNode blocked = call(delete("/clazzs/{id}", 1L));
        assertThat(blocked.path("code").asInt()).isEqualTo(0);
        assertThat(blocked.path("msg").asText()).isEqualTo("该班级下存在学员，无法删除");
        assertThat(blocked.path("data").isNull()).isTrue();
        assertThat(clazzMapper.selectById(1L)).isNotNull();
        assertThat(studentMapper.selectCount(new LambdaQueryWrapper<Student>()
                .eq(Student::getClazzId, 1L))).isGreaterThan(0);

        // 新增班级 + 1 名学员：先被拦截，移除学员后即可删除
        createClazz("有学员班级", TODAY, TODAY.plusDays(1));
        Clazz withStudent = findByName("有学员班级");
        Student student = new Student();
        student.setName("删除测试学员");
        student.setNo("TDEL0001");
        student.setGender(1);
        student.setPhone("13900000099");
        student.setIsCollege(0);
        student.setClazzId(withStudent.getId());
        studentMapper.insert(student);

        JsonNode blocked2 = call(delete("/clazzs/{id}", withStudent.getId()));
        assertThat(blocked2.path("code").asInt()).isEqualTo(0);
        assertThat(blocked2.path("msg").asText()).isEqualTo("该班级下存在学员，无法删除");
        studentMapper.deleteById(student.getId());
        assertThat(call(delete("/clazzs/{id}", withStudent.getId())).path("code").asInt()).isEqualTo(1);
        assertThat(clazzMapper.selectById(withStudent.getId())).isNull();

        // 路径参数类型错误由全局异常处理器返回 code=0
        JsonNode badId = call(delete("/clazzs/{id}", "abc"));
        assertThat(badId.path("code").asInt()).isEqualTo(0);
        assertThat(badId.path("msg").asText()).isEqualTo("参数类型错误: id");
    }

    @Test
    void requiresToken() throws Exception {
        List<MockHttpServletRequestBuilder> requests = new ArrayList<>();
        requests.add(get("/clazzs"));
        requests.add(get("/clazzs/list"));
        requests.add(get("/clazzs/1"));
        requests.add(post("/clazzs").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"未登录班级\",\"beginDate\":\"2026-12-01\",\"endDate\":\"2026-12-31\"}"));
        requests.add(put("/clazzs").contentType(MediaType.APPLICATION_JSON)
                .content("{\"id\":1,\"name\":\"未登录班级\",\"beginDate\":\"2026-12-01\",\"endDate\":\"2026-12-31\"}"));
        requests.add(delete("/clazzs/1"));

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

    private void assertAddFails(Map<String, Object> payload, String expectedMsg) throws Exception {
        JsonNode response = postJson(post("/clazzs"), payload);
        assertThat(response.path("code").asInt()).as("应校验失败：%s", expectedMsg).isEqualTo(0);
        assertThat(response.path("msg").asText()).isEqualTo(expectedMsg);
        assertThat(response.path("data").isNull()).isTrue();
    }

    private void assertUpdateFails(Map<String, Object> payload, String expectedMsg) throws Exception {
        JsonNode response = postJson(put("/clazzs"), payload);
        assertThat(response.path("code").asInt()).as("应校验失败：%s", expectedMsg).isEqualTo(0);
        assertThat(response.path("msg").asText()).isEqualTo(expectedMsg);
        assertThat(response.path("data").isNull()).isTrue();
    }

    private Map<String, Object> clazzPayload(String name, LocalDate begin, LocalDate end) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("name", name);
        payload.put("room", "101");
        payload.put("beginDate", begin.toString());
        payload.put("endDate", end.toString());
        payload.put("masterId", 1);
        payload.put("subject", 1);
        return payload;
    }

    private Map<String, Object> withoutKey(Map<String, Object> payload, String key) {
        payload.remove(key);
        return payload;
    }

    private void createClazz(String name, LocalDate begin, LocalDate end) throws Exception {
        JsonNode response = postJson(post("/clazzs"), clazzPayload(name, begin, end));
        assertThat(response.path("code").asInt()).as("创建班级 %s 失败：%s", name, response.path("msg").asText())
                .isEqualTo(1);
    }

    private Clazz findByName(String name) {
        return clazzMapper.selectOne(new LambdaQueryWrapper<Clazz>().eq(Clazz::getName, name)
                .orderByDesc(Clazz::getId).last("LIMIT 1"));
    }

    private String expectedStatus(String begin, String end) {
        LocalDate beginDate = LocalDate.parse(begin);
        LocalDate endDate = LocalDate.parse(end);
        if (TODAY.isBefore(beginDate)) {
            return "未开班";
        }
        if (TODAY.isAfter(endDate)) {
            return "已结课";
        }
        return "已开班";
    }

    private void assertClazzRowsSorted(JsonNode rows) {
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

    private boolean containsName(JsonNode rows, String name) {
        for (JsonNode row : rows) {
            if (name.equals(row.path("name").asText())) {
                return true;
            }
        }
        return false;
    }

    private String rowStatus(JsonNode rows, String name) {
        for (JsonNode row : rows) {
            if (name.equals(row.path("name").asText())) {
                return row.path("status").asText();
            }
        }
        throw new AssertionError("未找到班级：" + name);
    }
}
