package com.zxyf.management.service;

import com.zxyf.management.vo.JobDataVO;
import com.zxyf.management.vo.NameValueVO;
import com.zxyf.management.vo.StudentCountDataVO;

import java.util.List;

public interface ReportService {

    /**
     * 员工性别统计：仅返回有数据的性别，男在前、女在后。
     */
    List<NameValueVO> empGenderData();

    /**
     * 员工职位统计：固定 6 项顺序，其他 = position 为空或不属于 5 个已知职位。
     */
    JobDataVO empJobData();

    /**
     * 学员学历统计：按 1→6 顺序仅返回有数据的学历，未知/空学历归入“其他”最后。
     */
    List<NameValueVO> studentDegreeData();

    /**
     * 班级人数统计：全部班级按 id 升序（含 0 人），统计 student.clazz_id。
     */
    StudentCountDataVO studentCountData();
}
