package com.zxyf.management.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zxyf.management.common.BizException;
import com.zxyf.management.dto.EmpRequest;
import com.zxyf.management.dto.WorkExperienceDTO;
import com.zxyf.management.entity.Department;
import com.zxyf.management.entity.Emp;
import com.zxyf.management.entity.EmpWorkExperience;
import com.zxyf.management.mapper.DepartmentMapper;
import com.zxyf.management.mapper.EmpMapper;
import com.zxyf.management.mapper.EmpWorkExperienceMapper;
import com.zxyf.management.service.FileStorageService;
import com.zxyf.management.service.EmpService;
import com.zxyf.management.vo.EmpVO;
import com.zxyf.management.vo.PageResult;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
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
public class EmpServiceImpl implements EmpService {

    /** 职位编码（job）与 emp.position 职位名称的对应关系 */
    private static final Map<Integer, String> JOB_LABELS = Map.of(
            1, "班主任",
            2, "讲师",
            3, "学工主管",
            4, "教研主管",
            5, "咨询师"
    );

    private static final Map<String, Integer> LABEL_TO_JOB = Map.of(
            "班主任", 1,
            "讲师", 2,
            "学工主管", 3,
            "教研主管", 4,
            "咨询师", 5
    );

    private static final int DEFAULT_PAGE = 1;
    private static final int DEFAULT_PAGE_SIZE = 10;

    private final EmpMapper empMapper;
    private final EmpWorkExperienceMapper empWorkExperienceMapper;
    private final DepartmentMapper departmentMapper;
    private final PasswordEncoder passwordEncoder;
    private final FileStorageService fileStorageService;

    @Value("${app.security.initial-password:123456}")
    private String initialPassword;

    @Override
    public PageResult<EmpVO> page(String name, Integer gender, LocalDate begin, LocalDate end,
                                  Integer page, Integer pageSize) {
        int pageNum = page == null ? DEFAULT_PAGE : page;
        int size = pageSize == null ? DEFAULT_PAGE_SIZE : pageSize;
        if (pageNum < 1 || size < 1) {
            throw new BizException("分页参数必须大于0");
        }
        if (begin != null && end != null && begin.isAfter(end)) {
            throw new BizException("入职开始日期不能晚于结束日期");
        }
        String dbGender = gender == null ? null : toDbGender(gender);
        String keyword = name == null ? null : name.trim();
        if (keyword != null && keyword.isEmpty()) {
            keyword = null;
        }

        LambdaQueryWrapper<Emp> wrapper = new LambdaQueryWrapper<Emp>();
        if (keyword != null) {
            wrapper.like(Emp::getName, keyword);
        }
        if (dbGender != null) {
            wrapper.eq(Emp::getGender, dbGender);
        }
        if (begin != null) {
            wrapper.ge(Emp::getEntryDate, begin);
        }
        if (end != null) {
            wrapper.le(Emp::getEntryDate, end);
        }
        wrapper.orderByDesc(Emp::getUpdateTime).orderByDesc(Emp::getId);

        Page<Emp> result = empMapper.selectPage(new Page<>(pageNum, size), wrapper);
        Map<Long, String> deptNames = loadDeptNames(result.getRecords());
        List<EmpVO> rows = result.getRecords().stream()
                .map(emp -> toVO(emp, deptNames))
                .toList();
        return new PageResult<>(result.getTotal(), rows);
    }

    @Override
    public List<EmpVO> listAll() {
        List<Emp> employees = empMapper.selectList(new LambdaQueryWrapper<Emp>()
                .orderByDesc(Emp::getUpdateTime)
                .orderByDesc(Emp::getId));
        Map<Long, String> deptNames = loadDeptNames(employees);
        return employees.stream().map(emp -> toVO(emp, deptNames)).toList();
    }

    @Override
    public EmpVO getDetail(Long id) {
        Long empId = requireId(id);
        Emp emp = empMapper.selectById(empId);
        if (emp == null) {
            throw new BizException("员工不存在");
        }
        EmpVO vo = toVO(emp, loadDeptNames(List.of(emp)));
        List<EmpWorkExperience> experiences = empWorkExperienceMapper.selectList(
                new LambdaQueryWrapper<EmpWorkExperience>()
                        .eq(EmpWorkExperience::getEmpId, empId)
                        .orderByAsc(EmpWorkExperience::getStartDate)
                        .orderByAsc(EmpWorkExperience::getId));
        vo.setExprList(experiences.stream().map(this::toExperienceDTO).toList());
        return vo;
    }

    @Override
    @Transactional
    public void add(EmpRequest request) {
        if (request == null) {
            throw new BizException("请求参数不能为空");
        }
        String username = normalizeUsername(request.getUsername());
        String name = normalizeName(request.getName());
        String dbGender = toDbGender(request.getGender());
        String phone = normalizePhone(request.getPhone(), true);
        String position = toJobLabel(request.getJob());
        validateSalary(request.getSalary());
        validateDepartment(request.getDeptId());
        List<WorkExperienceDTO> experiences = normalizeExprList(request.getExprList());
        String newPassword = resolvePassword(request.getPassword());

        ensureUsernameAvailable(username, null);
        ensurePhoneAvailable(phone, null);

        Emp emp = new Emp();
        emp.setUsername(username);
        emp.setName(name);
        emp.setGender(dbGender);
        emp.setPhone(phone);
        emp.setPosition(position);
        emp.setPassword(passwordEncoder.encode(
                newPassword == null ? defaultInitialPassword() : newPassword));
        emp.setSalary(request.getSalary());
        emp.setAvatar(request.getImage());
        emp.setEntryDate(request.getEntryDate());
        emp.setDepartmentId(request.getDeptId());
        try {
            empMapper.insert(emp);
        } catch (DuplicateKeyException e) {
            // 并发新增时由数据库唯一索引兜底
            throw new BizException("用户名或手机号已存在");
        }
        insertExperiences(emp.getId(), experiences);
    }

    @Override
    @Transactional
    public void update(EmpRequest request) {
        if (request == null) {
            throw new BizException("请求参数不能为空");
        }
        Long id = requireId(request.getId());
        String username = normalizeUsername(request.getUsername());
        String name = normalizeName(request.getName());
        String dbGender = toDbGender(request.getGender());
        String phone = normalizePhone(request.getPhone(), false);
        String position = toJobLabel(request.getJob());
        validateSalary(request.getSalary());
        validateDepartment(request.getDeptId());
        List<WorkExperienceDTO> experiences = normalizeExprList(request.getExprList());
        String newPassword = resolvePassword(request.getPassword());

        if (empMapper.selectById(id) == null) {
            throw new BizException("员工不存在");
        }
        ensureUsernameAvailable(username, id);
        if (phone != null) {
            ensurePhoneAvailable(phone, id);
        }

        try {
            LambdaUpdateWrapper<Emp> wrapper = new LambdaUpdateWrapper<Emp>()
                    .eq(Emp::getId, id)
                    .set(Emp::getUsername, username)
                    .set(Emp::getName, name)
                    .set(Emp::getGender, dbGender)
                    .set(Emp::getPosition, position)
                    .set(Emp::getSalary, request.getSalary())
                    .set(Emp::getAvatar, request.getImage())
                    .set(Emp::getEntryDate, request.getEntryDate())
                    .set(Emp::getDepartmentId, request.getDeptId());
            if (phone != null) {
                // 更新请求未携带 phone 时保持原手机号（接口文档的修改请求样例不含 phone）
                wrapper.set(Emp::getPhone, phone);
            }
            if (newPassword != null) {
                // 未携带 password 时保持原密码；携带时更新为新的 BCrypt 哈希
                wrapper.set(Emp::getPassword, passwordEncoder.encode(newPassword));
            }
            // 只更新员工字段；update_time 由数据库的 ON UPDATE CURRENT_TIMESTAMP 自动刷新
            empMapper.update(null, wrapper);
        } catch (DuplicateKeyException e) {
            throw new BizException("用户名或手机号已存在");
        }

        // 工作经历采用“先删后插”的整体替换策略
        empWorkExperienceMapper.delete(new LambdaQueryWrapper<EmpWorkExperience>()
                .eq(EmpWorkExperience::getEmpId, id));
        insertExperiences(id, experiences);
    }

    @Override
    @Transactional
    public void deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new BizException("员工ID不能为空");
        }
        List<Long> distinctIds = ids.stream().filter(Objects::nonNull).distinct().toList();
        if (distinctIds.isEmpty()) {
            throw new BizException("员工ID不能为空");
        }
        // 先删除工作经历，再删除员工；不存在的 id 会被忽略
        empWorkExperienceMapper.delete(new LambdaQueryWrapper<EmpWorkExperience>()
                .in(EmpWorkExperience::getEmpId, distinctIds));
        empMapper.deleteBatchIds(distinctIds);
    }

    @Override
    public long count() {
        return empMapper.selectCount(null);
    }

    private void insertExperiences(Long empId, List<WorkExperienceDTO> experiences) {
        if (experiences == null) {
            return;
        }
        for (WorkExperienceDTO item : experiences) {
            EmpWorkExperience entity = new EmpWorkExperience();
            entity.setEmpId(empId);
            entity.setStartDate(item.getBegin());
            entity.setEndDate(item.getEnd());
            entity.setCompanyName(item.getCompany());
            entity.setPosition(item.getJob());
            empWorkExperienceMapper.insert(entity);
        }
    }

    private EmpVO toVO(Emp emp, Map<Long, String> deptNames) {
        EmpVO vo = new EmpVO();
        vo.setId(emp.getId());
        vo.setUsername(emp.getUsername());
        vo.setName(emp.getName());
        vo.setGender(toGenderCode(emp.getGender()));
        vo.setImage(fileStorageService.resolveImageUrl(emp.getAvatar()));
        vo.setJob(toJobCode(emp.getPosition()));
        vo.setSalary(emp.getSalary());
        vo.setEntryDate(emp.getEntryDate());
        vo.setDeptId(emp.getDepartmentId());
        vo.setDeptName(emp.getDepartmentId() == null ? null : deptNames.get(emp.getDepartmentId()));
        vo.setPhone(emp.getPhone());
        vo.setPosition(emp.getPosition());
        vo.setCreateTime(emp.getCreateTime());
        vo.setUpdateTime(emp.getUpdateTime());
        return vo;
    }

    private WorkExperienceDTO toExperienceDTO(EmpWorkExperience entity) {
        WorkExperienceDTO dto = new WorkExperienceDTO();
        dto.setId(entity.getId());
        dto.setBegin(entity.getStartDate());
        dto.setEnd(entity.getEndDate());
        dto.setCompany(entity.getCompanyName());
        dto.setJob(entity.getPosition());
        dto.setEmpId(entity.getEmpId());
        return dto;
    }

    private Map<Long, String> loadDeptNames(Collection<Emp> employees) {
        Set<Long> deptIds = employees.stream()
                .map(Emp::getDepartmentId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (deptIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, String> names = new HashMap<>();
        for (Department department : departmentMapper.selectBatchIds(deptIds)) {
            names.put(department.getId(), department.getName());
        }
        return names;
    }

    private void ensureUsernameAvailable(String username, Long excludeId) {
        LambdaQueryWrapper<Emp> wrapper = new LambdaQueryWrapper<Emp>()
                .eq(Emp::getUsername, username);
        if (excludeId != null) {
            wrapper.ne(Emp::getId, excludeId);
        }
        if (empMapper.selectCount(wrapper) > 0) {
            throw new BizException("用户名已存在");
        }
    }

    private void ensurePhoneAvailable(String phone, Long excludeId) {
        LambdaQueryWrapper<Emp> wrapper = new LambdaQueryWrapper<Emp>()
                .eq(Emp::getPhone, phone);
        if (excludeId != null) {
            wrapper.ne(Emp::getId, excludeId);
        }
        if (empMapper.selectCount(wrapper) > 0) {
            throw new BizException("手机号已存在");
        }
    }

    private Long requireId(Long id) {
        if (id == null) {
            throw new BizException("员工ID不能为空");
        }
        return id;
    }

    private String normalizeUsername(String username) {
        if (username == null) {
            throw new BizException("用户名不能为空");
        }
        String value = username.trim();
        if (value.isEmpty()) {
            throw new BizException("用户名不能为空");
        }
        if (value.length() < 2 || value.length() > 20) {
            throw new BizException("用户名长度必须为2-20位");
        }
        if (!value.matches("[A-Za-z]+")) {
            throw new BizException("用户名只能包含字母");
        }
        return value;
    }

    private String normalizeName(String name) {
        if (name == null) {
            throw new BizException("姓名不能为空");
        }
        String value = name.trim();
        if (value.isEmpty()) {
            throw new BizException("姓名不能为空");
        }
        if (value.length() < 2 || value.length() > 10) {
            throw new BizException("姓名长度必须为2-10位");
        }
        return value;
    }

    private String normalizePhone(String phone, boolean required) {
        if (phone == null || phone.trim().isEmpty()) {
            if (required) {
                throw new BizException("手机号不能为空");
            }
            return null;
        }
        String value = phone.trim();
        if (!value.matches("\\d{11}")) {
            throw new BizException("手机号格式错误");
        }
        return value;
    }

    private String toDbGender(Integer gender) {
        if (gender == null) {
            throw new BizException("性别不能为空");
        }
        if (gender == 1) {
            return "男";
        }
        if (gender == 2) {
            return "女";
        }
        throw new BizException("性别参数错误");
    }

    private Integer toGenderCode(String gender) {
        if ("男".equals(gender)) {
            return 1;
        }
        if ("女".equals(gender)) {
            return 2;
        }
        return null;
    }

    private String toJobLabel(Integer job) {
        if (job == null) {
            return null;
        }
        String label = JOB_LABELS.get(job);
        if (label == null) {
            throw new BizException("职位参数错误");
        }
        return label;
    }

    private Integer toJobCode(String position) {
        if (position == null) {
            return null;
        }
        return LABEL_TO_JOB.get(position.trim());
    }

    private void validateSalary(BigDecimal salary) {
        if (salary != null && salary.signum() < 0) {
            throw new BizException("薪资不能为负数");
        }
    }

    private void validateDepartment(Long deptId) {
        if (deptId != null && departmentMapper.selectById(deptId) == null) {
            throw new BizException("所属部门不存在");
        }
    }

    private List<WorkExperienceDTO> normalizeExprList(List<WorkExperienceDTO> exprList) {
        if (exprList == null) {
            return null;
        }
        List<WorkExperienceDTO> normalized = new ArrayList<>();
        for (WorkExperienceDTO item : exprList) {
            if (item == null) {
                throw new BizException("工作经历不能为空");
            }
            if (item.getBegin() == null) {
                throw new BizException("工作经历开始日期不能为空");
            }
            if (item.getEnd() != null && item.getEnd().isBefore(item.getBegin())) {
                throw new BizException("工作经历结束日期不能早于开始日期");
            }
            String company = item.getCompany() == null ? "" : item.getCompany().trim();
            if (company.isEmpty()) {
                throw new BizException("工作经历公司不能为空");
            }
            if (company.length() < 2 || company.length() > 50) {
                throw new BizException("工作经历公司长度必须为2-50位");
            }
            String job = item.getJob() == null ? "" : item.getJob().trim();
            if (job.isEmpty()) {
                throw new BizException("工作经历职位不能为空");
            }
            if (job.length() < 2 || job.length() > 50) {
                throw new BizException("工作经历职位长度必须为2-50位");
            }
            WorkExperienceDTO experience = new WorkExperienceDTO();
            experience.setId(item.getId());
            experience.setBegin(item.getBegin());
            experience.setEnd(item.getEnd());
            experience.setCompany(company);
            experience.setJob(job);
            experience.setEmpId(item.getEmpId());
            normalized.add(experience);
        }
        return normalized;
    }

    /**
     * 解析请求中可选的登录密码：null 或空白表示未提供。
     * 添加时未提供使用初始密码，修改时未提供保持原密码。
     */
    private String resolvePassword(String rawPassword) {
        if (rawPassword == null || rawPassword.trim().isEmpty()) {
            return null;
        }
        if (rawPassword.length() < 6 || rawPassword.length() > 20) {
            throw new BizException("密码长度必须为6-20位");
        }
        return rawPassword;
    }

    private String defaultInitialPassword() {
        return initialPassword == null || initialPassword.isBlank() ? "123456" : initialPassword;
    }
}
