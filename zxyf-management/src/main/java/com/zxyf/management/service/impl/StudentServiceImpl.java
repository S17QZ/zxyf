package com.zxyf.management.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zxyf.management.common.BizException;
import com.zxyf.management.dto.StudentRequest;
import com.zxyf.management.entity.Clazz;
import com.zxyf.management.entity.Student;
import com.zxyf.management.mapper.ClazzMapper;
import com.zxyf.management.mapper.StudentMapper;
import com.zxyf.management.service.StudentService;
import com.zxyf.management.vo.PageResult;
import com.zxyf.management.vo.StudentVO;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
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
public class StudentServiceImpl implements StudentService {

    private static final int DEFAULT_PAGE = 1;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final int MIN_NAME_LENGTH = 2;
    private static final int MAX_NAME_LENGTH = 20;
    private static final int MIN_NO_LENGTH = 2;
    private static final int MAX_NO_LENGTH = 20;
    private static final int MIN_DEGREE = 1;
    private static final int MAX_DEGREE = 6;
    private static final int MAX_ADDRESS_LENGTH = 100;
    private static final String PHONE_PATTERN = "\\d{11}";

    private final StudentMapper studentMapper;
    private final ClazzMapper clazzMapper;

    @Override
    public PageResult<StudentVO> page(String name, Integer degree, Long clazzId,
                                      Integer page, Integer pageSize) {
        int pageNum = page == null ? DEFAULT_PAGE : page;
        int size = pageSize == null ? DEFAULT_PAGE_SIZE : pageSize;
        if (pageNum < 1 || size < 1) {
            throw new BizException("分页参数必须大于0");
        }
        String keyword = name == null ? null : name.trim();
        if (keyword != null && keyword.isEmpty()) {
            keyword = null;
        }

        LambdaQueryWrapper<Student> wrapper = new LambdaQueryWrapper<Student>();
        if (keyword != null) {
            wrapper.like(Student::getName, keyword);
        }
        if (degree != null) {
            wrapper.eq(Student::getDegree, degree);
        }
        if (clazzId != null) {
            wrapper.eq(Student::getClazzId, clazzId);
        }
        wrapper.orderByDesc(Student::getUpdateTime).orderByDesc(Student::getId);

        Page<Student> result = studentMapper.selectPage(new Page<>(pageNum, size), wrapper);
        Map<Long, String> clazzNames = loadClazzNames(result.getRecords());
        List<StudentVO> rows = new ArrayList<>();
        for (Student student : result.getRecords()) {
            rows.add(toVO(student, clazzNames));
        }
        return new PageResult<>(result.getTotal(), rows);
    }

    @Override
    public Student getDetail(Long id) {
        Student student = studentMapper.selectById(requireId(id));
        if (student == null) {
            throw new BizException("学员不存在");
        }
        return student;
    }

    @Override
    @Transactional
    public void add(StudentRequest request) {
        if (request == null) {
            throw new BizException("请求参数不能为空");
        }
        NormalizedStudent fields = normalize(request);
        ensureNoAvailable(fields.no(), null);

        Student entity = new Student();
        applyFields(entity, fields);
        // 违纪次数/扣分由违纪接口维护，新增时固定为 0（请求中的同名字段忽略）
        entity.setViolationCount(0);
        entity.setViolationScore(0);
        try {
            studentMapper.insert(entity);
        } catch (DuplicateKeyException e) {
            // 并发新增相同学号时由数据库唯一索引 uk_student_no 兜底
            throw new BizException("学号已存在");
        }
    }

    @Override
    @Transactional
    public void update(StudentRequest request) {
        if (request == null) {
            throw new BizException("请求参数不能为空");
        }
        Long id = requireId(request.getId());
        NormalizedStudent fields = normalize(request);
        if (studentMapper.selectById(id) == null) {
            throw new BizException("学员不存在");
        }
        ensureNoAvailable(fields.no(), id);
        try {
            // 显式 set 所有可修改字段（包括可为空的 degree/idCard/address/graduationDate/clazzId），
            // 确保传 null 时能清空；violation_count/violation_score 不在更新列中，传了也忽略
            int rows = studentMapper.update(null, new LambdaUpdateWrapper<Student>()
                    .eq(Student::getId, id)
                    .set(Student::getName, fields.name())
                    .set(Student::getNo, fields.no())
                    .set(Student::getGender, fields.gender())
                    .set(Student::getPhone, fields.phone())
                    .set(Student::getDegree, fields.degree())
                    .set(Student::getIdCard, fields.idCard())
                    .set(Student::getIsCollege, fields.isCollege())
                    .set(Student::getAddress, fields.address())
                    .set(Student::getGraduationDate, fields.graduationDate())
                    .set(Student::getClazzId, fields.clazzId()));
            if (rows == 0) {
                throw new BizException("学员不存在");
            }
        } catch (DuplicateKeyException e) {
            throw new BizException("学号已存在");
        }
    }

    @Override
    @Transactional
    public void deleteByIds(List<Long> ids) {
        List<Long> distinctIds = ids == null ? List.of() : ids.stream()
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (distinctIds.isEmpty()) {
            throw new BizException("学员ID不能为空");
        }
        // 不存在的 id 会被忽略，批量删除保持幂等
        studentMapper.deleteBatchIds(distinctIds);
    }

    @Override
    @Transactional
    public void handleViolation(Long id, Integer score) {
        if (score == null || score < 1) {
            throw new BizException("违纪扣分必须大于0");
        }
        Long studentId = requireId(id);
        if (studentMapper.selectById(studentId) == null) {
            throw new BizException("学员不存在");
        }
        // score 已校验为正整数，直接拼入 SQL 无注入风险；update_time 由数据库 ON UPDATE 自动刷新
        int rows = studentMapper.update(null, new LambdaUpdateWrapper<Student>()
                .eq(Student::getId, studentId)
                .setSql("violation_count = violation_count + 1")
                .setSql("violation_score = violation_score + " + score));
        if (rows == 0) {
            throw new BizException("学员不存在");
        }
    }

    @Override
    public long count() {
        return studentMapper.selectCount(null);
    }

    /**
     * 业务校验与字段规范化，校验顺序与接口文档错误汇总一致。
     */
    private NormalizedStudent normalize(StudentRequest request) {
        String name = normalizeName(request.getName());
        String no = normalizeNo(request.getNo());
        Integer gender = request.getGender();
        if (gender == null || (gender != 1 && gender != 2)) {
            throw new BizException("性别参数错误");
        }
        String phone = normalizePhone(request.getPhone());
        Integer degree = request.getDegree();
        if (degree != null && (degree < MIN_DEGREE || degree > MAX_DEGREE)) {
            throw new BizException("学历参数错误");
        }
        String idCard = normalizeIdCard(request.getIdCard());
        Integer isCollege = normalizeIsCollege(request.getIsCollege());
        String address = normalizeAddress(request.getAddress());
        Long clazzId = request.getClazzId();
        if (clazzId != null && clazzMapper.selectById(clazzId) == null) {
            throw new BizException("班级不存在");
        }
        LocalDate graduationDate = request.getGraduationDate();
        return new NormalizedStudent(name, no, gender, phone, degree, idCard, isCollege,
                address, graduationDate, clazzId);
    }

    private void applyFields(Student entity, NormalizedStudent fields) {
        entity.setName(fields.name());
        entity.setNo(fields.no());
        entity.setGender(fields.gender());
        entity.setPhone(fields.phone());
        entity.setDegree(fields.degree());
        entity.setIdCard(fields.idCard());
        entity.setIsCollege(fields.isCollege());
        entity.setAddress(fields.address());
        entity.setGraduationDate(fields.graduationDate());
        entity.setClazzId(fields.clazzId());
    }

    private String normalizeName(String name) {
        if (name == null) {
            throw new BizException("学员姓名不能为空");
        }
        String value = name.trim();
        if (value.isEmpty()) {
            throw new BizException("学员姓名不能为空");
        }
        if (value.length() < MIN_NAME_LENGTH || value.length() > MAX_NAME_LENGTH) {
            throw new BizException("学员姓名长度必须为2-20位");
        }
        return value;
    }

    private String normalizeNo(String no) {
        if (no == null) {
            throw new BizException("学号不能为空");
        }
        String value = no.trim();
        if (value.isEmpty()) {
            throw new BizException("学号不能为空");
        }
        if (value.length() < MIN_NO_LENGTH || value.length() > MAX_NO_LENGTH) {
            throw new BizException("学号长度必须为2-20位");
        }
        return value;
    }

    private String normalizePhone(String phone) {
        // 契约仅约定“手机号不是 11 位数字 → 手机号格式错误”，未传/空白同样按格式错误处理
        String value = phone == null ? "" : phone.trim();
        if (!value.matches(PHONE_PATTERN)) {
            throw new BizException("手机号格式错误");
        }
        return value;
    }

    /**
     * 身份证号：null/空白视为未填写；否则长度必须为 15 或 18 位，18 位末位须为数字、X 或 x。
     */
    private String normalizeIdCard(String idCard) {
        if (idCard == null) {
            return null;
        }
        String value = idCard.trim();
        if (value.isEmpty()) {
            return null;
        }
        int length = value.length();
        if (length == 15) {
            return value;
        }
        if (length == 18) {
            char last = value.charAt(17);
            if (Character.isDigit(last) || last == 'X' || last == 'x') {
                return value;
            }
        }
        throw new BizException("身份证号格式错误");
    }

    private Integer normalizeIsCollege(Integer isCollege) {
        if (isCollege == null) {
            // 新增/修改请求未传 isCollege 时默认 0（否）
            return 0;
        }
        if (isCollege != 0 && isCollege != 1) {
            throw new BizException("是否毕业参数错误");
        }
        return isCollege;
    }

    private String normalizeAddress(String address) {
        if (address == null) {
            return null;
        }
        String value = address.trim();
        if (value.isEmpty()) {
            return null;
        }
        if (value.length() > MAX_ADDRESS_LENGTH) {
            throw new BizException("住址长度不能超过100位");
        }
        return value;
    }

    private void ensureNoAvailable(String no, Long excludeId) {
        LambdaQueryWrapper<Student> wrapper = new LambdaQueryWrapper<Student>()
                .eq(Student::getNo, no);
        if (excludeId != null) {
            wrapper.ne(Student::getId, excludeId);
        }
        if (studentMapper.selectCount(wrapper) > 0) {
            throw new BizException("学号已存在");
        }
    }

    private Long requireId(Long id) {
        if (id == null) {
            throw new BizException("学员ID不能为空");
        }
        return id;
    }

    private Map<Long, String> loadClazzNames(Collection<Student> students) {
        Set<Long> clazzIds = students.stream()
                .map(Student::getClazzId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (clazzIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, String> names = new HashMap<>();
        for (Clazz clazz : clazzMapper.selectBatchIds(clazzIds)) {
            names.put(clazz.getId(), clazz.getName());
        }
        return names;
    }

    private StudentVO toVO(Student student, Map<Long, String> clazzNames) {
        StudentVO vo = new StudentVO();
        vo.setId(student.getId());
        vo.setName(student.getName());
        vo.setNo(student.getNo());
        vo.setGender(student.getGender());
        vo.setPhone(student.getPhone());
        vo.setDegree(student.getDegree());
        vo.setIdCard(student.getIdCard());
        vo.setIsCollege(student.getIsCollege());
        vo.setAddress(student.getAddress());
        vo.setGraduationDate(student.getGraduationDate());
        vo.setViolationCount(student.getViolationCount());
        vo.setViolationScore(student.getViolationScore());
        vo.setClazzId(student.getClazzId());
        vo.setCreateTime(student.getCreateTime());
        vo.setUpdateTime(student.getUpdateTime());
        vo.setClazzName(student.getClazzId() == null ? null : clazzNames.get(student.getClazzId()));
        return vo;
    }

    private record NormalizedStudent(String name, String no, Integer gender, String phone,
                                     Integer degree, String idCard, Integer isCollege,
                                     String address, LocalDate graduationDate, Long clazzId) {
    }
}
