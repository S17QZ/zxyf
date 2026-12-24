package com.zxyf.management.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zxyf.management.common.BizException;
import com.zxyf.management.dto.ClazzRequest;
import com.zxyf.management.entity.Clazz;
import com.zxyf.management.entity.Emp;
import com.zxyf.management.entity.Student;
import com.zxyf.management.mapper.ClazzMapper;
import com.zxyf.management.mapper.EmpMapper;
import com.zxyf.management.mapper.StudentMapper;
import com.zxyf.management.service.ClazzService;
import com.zxyf.management.vo.ClazzVO;
import com.zxyf.management.vo.PageResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ClazzServiceImpl implements ClazzService {

    private static final int DEFAULT_PAGE = 1;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final int MIN_NAME_LENGTH = 2;
    private static final int MAX_NAME_LENGTH = 30;
    private static final int MAX_ROOM_LENGTH = 20;
    private static final int MIN_SUBJECT = 1;
    private static final int MAX_SUBJECT = 9;

    public static final String STATUS_NOT_STARTED = "未开班";
    public static final String STATUS_IN_PROGRESS = "已开班";
    public static final String STATUS_FINISHED = "已结课";

    private final ClazzMapper clazzMapper;
    private final EmpMapper empMapper;
    private final StudentMapper studentMapper;

    @Override
    public PageResult<ClazzVO> page(String name, LocalDate begin, LocalDate end,
                                    Integer page, Integer pageSize) {
        int pageNum = page == null ? DEFAULT_PAGE : page;
        int size = pageSize == null ? DEFAULT_PAGE_SIZE : pageSize;
        if (pageNum < 1 || size < 1) {
            throw new BizException("分页参数必须大于0");
        }
        if (begin != null && end != null && begin.isAfter(end)) {
            throw new BizException("开班开始日期不能晚于结束日期");
        }
        String keyword = name == null ? null : name.trim();
        if (keyword != null && keyword.isEmpty()) {
            keyword = null;
        }

        LambdaQueryWrapper<Clazz> wrapper = new LambdaQueryWrapper<Clazz>();
        if (keyword != null) {
            wrapper.like(Clazz::getName, keyword);
        }
        if (begin != null) {
            wrapper.ge(Clazz::getBeginDate, begin);
        }
        if (end != null) {
            wrapper.le(Clazz::getBeginDate, end);
        }
        wrapper.orderByDesc(Clazz::getUpdateTime).orderByDesc(Clazz::getId);

        Page<Clazz> result = clazzMapper.selectPage(new Page<>(pageNum, size), wrapper);
        Map<Long, String> masterNames = loadMasterNames(result.getRecords());
        LocalDate today = LocalDate.now();
        List<ClazzVO> rows = new ArrayList<>();
        for (Clazz clazz : result.getRecords()) {
            rows.add(toVO(clazz, masterNames, today));
        }
        return new PageResult<>(result.getTotal(), rows);
    }

    @Override
    public List<Clazz> listAll() {
        return clazzMapper.selectList(new LambdaQueryWrapper<Clazz>()
                .orderByDesc(Clazz::getUpdateTime)
                .orderByDesc(Clazz::getId));
    }

    @Override
    public Clazz getById(Long id) {
        Clazz clazz = clazzMapper.selectById(requireId(id));
        if (clazz == null) {
            throw new BizException("班级不存在");
        }
        return clazz;
    }

    @Override
    @Transactional
    public void add(ClazzRequest request) {
        if (request == null) {
            throw new BizException("请求参数不能为空");
        }
        NormalizedClazz fields = normalize(request);
        Clazz entity = new Clazz();
        entity.setName(fields.name());
        entity.setRoom(fields.room());
        entity.setBeginDate(fields.beginDate());
        entity.setEndDate(fields.endDate());
        entity.setMasterId(fields.masterId());
        entity.setSubject(fields.subject());
        clazzMapper.insert(entity);
    }

    @Override
    @Transactional
    public void update(ClazzRequest request) {
        if (request == null) {
            throw new BizException("请求参数不能为空");
        }
        Long id = requireId(request.getId());
        NormalizedClazz fields = normalize(request);
        if (clazzMapper.selectById(id) == null) {
            throw new BizException("班级不存在");
        }
        // 显式 set 所有可修改字段（包括可为空的 room/masterId/subject），确保传 null 时能清空
        int rows = clazzMapper.update(null, new LambdaUpdateWrapper<Clazz>()
                .eq(Clazz::getId, id)
                .set(Clazz::getName, fields.name())
                .set(Clazz::getRoom, fields.room())
                .set(Clazz::getBeginDate, fields.beginDate())
                .set(Clazz::getEndDate, fields.endDate())
                .set(Clazz::getMasterId, fields.masterId())
                .set(Clazz::getSubject, fields.subject()));
        if (rows == 0) {
            throw new BizException("班级不存在");
        }
    }

    @Override
    @Transactional
    public void deleteById(Long id) {
        Long clazzId = requireId(id);
        if (clazzMapper.selectById(clazzId) == null) {
            throw new BizException("班级不存在");
        }
        long studentCount = studentMapper.selectCount(new LambdaQueryWrapper<Student>()
                .eq(Student::getClazzId, clazzId));
        if (studentCount > 0) {
            throw new BizException("该班级下存在学员，无法删除");
        }
        clazzMapper.deleteById(clazzId);
    }

    @Override
    public long count() {
        return clazzMapper.selectCount(null);
    }

    /**
     * 业务校验与字段规范化，校验顺序与接口文档错误汇总一致。
     */
    private NormalizedClazz normalize(ClazzRequest request) {
        String name = normalizeName(request.getName());
        String room = normalizeRoom(request.getRoom());
        LocalDate beginDate = request.getBeginDate();
        if (beginDate == null) {
            throw new BizException("开班日期不能为空");
        }
        LocalDate endDate = request.getEndDate();
        if (endDate == null) {
            throw new BizException("结课日期不能为空");
        }
        if (endDate.isBefore(beginDate)) {
            throw new BizException("结课日期不能早于开班日期");
        }
        Long masterId = request.getMasterId();
        if (masterId != null && empMapper.selectById(masterId) == null) {
            throw new BizException("班主任不存在");
        }
        Integer subject = request.getSubject();
        if (subject != null && (subject < MIN_SUBJECT || subject > MAX_SUBJECT)) {
            throw new BizException("学科参数错误");
        }
        return new NormalizedClazz(name, room, beginDate, endDate, masterId, subject);
    }

    private String normalizeName(String name) {
        if (name == null) {
            throw new BizException("班级名称不能为空");
        }
        String value = name.trim();
        if (value.isEmpty()) {
            throw new BizException("班级名称不能为空");
        }
        if (value.length() < MIN_NAME_LENGTH || value.length() > MAX_NAME_LENGTH) {
            throw new BizException("班级名称长度必须为2-30位");
        }
        return value;
    }

    private String normalizeRoom(String room) {
        if (room == null) {
            return null;
        }
        String value = room.trim();
        if (value.isEmpty()) {
            // 空白教室名称统一存为 null
            return null;
        }
        if (value.length() > MAX_ROOM_LENGTH) {
            throw new BizException("教室名称长度不能超过20位");
        }
        return value;
    }

    private Long requireId(Long id) {
        if (id == null) {
            throw new BizException("班级ID不能为空");
        }
        return id;
    }

    private Map<Long, String> loadMasterNames(Collection<Clazz> clazzes) {
        Set<Long> masterIds = clazzes.stream()
                .map(Clazz::getMasterId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (masterIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, String> names = new HashMap<>();
        for (Emp emp : empMapper.selectBatchIds(masterIds)) {
            if (emp.getName() != null && !emp.getName().isBlank()) {
                names.put(emp.getId(), emp.getName());
            }
        }
        return names;
    }

    private ClazzVO toVO(Clazz clazz, Map<Long, String> masterNames, LocalDate today) {
        ClazzVO vo = new ClazzVO();
        vo.setId(clazz.getId());
        vo.setName(clazz.getName());
        vo.setRoom(clazz.getRoom());
        vo.setBeginDate(clazz.getBeginDate());
        vo.setEndDate(clazz.getEndDate());
        vo.setMasterId(clazz.getMasterId());
        vo.setSubject(clazz.getSubject());
        vo.setCreateTime(clazz.getCreateTime());
        vo.setUpdateTime(clazz.getUpdateTime());
        vo.setMasterName(clazz.getMasterId() == null ? null : masterNames.get(clazz.getMasterId()));
        vo.setStatus(calcStatus(clazz, today));
        return vo;
    }

    /**
     * 按当天日期实时计算班级状态（不落库）：
     * today < beginDate → 未开班；today > endDate → 已结课；其余（含边界当天）→ 已开班。
     */
    static String calcStatus(LocalDate beginDate, LocalDate endDate, LocalDate today) {
        if (today.isBefore(beginDate)) {
            return STATUS_NOT_STARTED;
        }
        if (today.isAfter(endDate)) {
            return STATUS_FINISHED;
        }
        return STATUS_IN_PROGRESS;
    }

    private String calcStatus(Clazz clazz, LocalDate today) {
        return calcStatus(clazz.getBeginDate(), clazz.getEndDate(), today);
    }

    private record NormalizedClazz(String name, String room, LocalDate beginDate, LocalDate endDate,
                                   Long masterId, Integer subject) {
    }
}
