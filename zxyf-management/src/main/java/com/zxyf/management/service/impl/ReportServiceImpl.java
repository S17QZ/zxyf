package com.zxyf.management.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zxyf.management.entity.Clazz;
import com.zxyf.management.entity.Emp;
import com.zxyf.management.entity.Student;
import com.zxyf.management.mapper.ClazzMapper;
import com.zxyf.management.mapper.EmpMapper;
import com.zxyf.management.mapper.StudentMapper;
import com.zxyf.management.service.ReportService;
import com.zxyf.management.vo.JobDataVO;
import com.zxyf.management.vo.NameValueVO;
import com.zxyf.management.vo.StudentCountDataVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ReportServiceImpl implements ReportService {

    /** 员工职位统计固定顺序 */
    private static final List<String> JOB_LIST =
            List.of("教研主管", "学工主管", "其他", "班主任", "咨询师", "讲师");

    /** 计入具体职位的 5 个已知职位；其余（含空）统一归入“其他” */
    private static final Set<String> KNOWN_POSITIONS =
            Set.of("班主任", "讲师", "学工主管", "教研主管", "咨询师");

    /** 学历编码 1-6 对应的展示名称 */
    private static final List<String> DEGREE_LABELS =
            List.of("初中", "高中", "大专", "本科", "硕士", "博士");

    private static final String OTHER = "其他";

    private final EmpMapper empMapper;
    private final StudentMapper studentMapper;
    private final ClazzMapper clazzMapper;

    @Override
    public List<NameValueVO> empGenderData() {
        long male = empMapper.selectCount(new LambdaQueryWrapper<Emp>().eq(Emp::getGender, "男"));
        long female = empMapper.selectCount(new LambdaQueryWrapper<Emp>().eq(Emp::getGender, "女"));
        List<NameValueVO> result = new ArrayList<>();
        if (male > 0) {
            result.add(new NameValueVO("男性员工", male));
        }
        if (female > 0) {
            result.add(new NameValueVO("女性员工", female));
        }
        return result;
    }

    @Override
    public JobDataVO empJobData() {
        // 注意：只 select 可空列时 MyBatis 会把“全部列为 null”的行映射为 null 元素，
        // 这里直接查询完整实体，避免 position 为 null 的员工被漏计（应归入“其他”）。
        List<Emp> employees = empMapper.selectList(null);
        Map<String, Long> counts = new LinkedHashMap<>();
        for (String label : JOB_LIST) {
            counts.put(label, 0L);
        }
        for (Emp emp : employees) {
            String position = emp.getPosition() == null ? "" : emp.getPosition().trim();
            if (KNOWN_POSITIONS.contains(position)) {
                counts.merge(position, 1L, Long::sum);
            } else {
                counts.merge(OTHER, 1L, Long::sum);
            }
        }
        List<Long> dataList = new ArrayList<>();
        for (String label : JOB_LIST) {
            dataList.add(counts.get(label));
        }
        return new JobDataVO(JOB_LIST, dataList);
    }

    @Override
    public List<NameValueVO> studentDegreeData() {
        // 直接查询完整实体，避免 degree 为 null 的学员被 MyBatis 映射为 null 元素而漏计（应归入“其他”）。
        List<Student> students = studentMapper.selectList(null);
        // 下标 1..6 对应学历编码，下标 0 汇总未知/空学历
        long[] counts = new long[DEGREE_LABELS.size() + 1];
        for (Student student : students) {
            Integer degree = student.getDegree();
            if (degree != null && degree >= 1 && degree <= DEGREE_LABELS.size()) {
                counts[degree]++;
            } else {
                counts[0]++;
            }
        }
        List<NameValueVO> result = new ArrayList<>();
        for (int degree = 1; degree <= DEGREE_LABELS.size(); degree++) {
            if (counts[degree] > 0) {
                result.add(new NameValueVO(DEGREE_LABELS.get(degree - 1), counts[degree]));
            }
        }
        if (counts[0] > 0) {
            result.add(new NameValueVO(OTHER, counts[0]));
        }
        return result;
    }

    @Override
    public StudentCountDataVO studentCountData() {
        List<Clazz> clazzes = clazzMapper.selectList(new LambdaQueryWrapper<Clazz>()
                .orderByAsc(Clazz::getId));
        // 直接查询完整实体，避免 clazz_id 为 null 的未分班学员被映射为 null 元素导致空指针。
        List<Student> students = studentMapper.selectList(null);
        Map<Long, Long> counts = new HashMap<>();
        for (Student student : students) {
            if (student.getClazzId() != null) {
                counts.merge(student.getClazzId(), 1L, Long::sum);
            }
        }
        List<String> clazzList = new ArrayList<>();
        List<Long> dataList = new ArrayList<>();
        for (Clazz clazz : clazzes) {
            clazzList.add(clazz.getName());
            dataList.add(counts.getOrDefault(clazz.getId(), 0L));
        }
        return new StudentCountDataVO(clazzList, dataList);
    }
}
