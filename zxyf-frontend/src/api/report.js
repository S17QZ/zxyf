import http from './http'

/**
 * 数据统计接口封装（对应后端 /report）。
 * 统一由 http.js 处理 token 与错误提示。
 */

/** 员工性别分布：[{ name: '男性员工', value: 5 }, { name: '女性员工', value: 6 }] */
export function fetchEmpGenderData(config) {
  return http.get('/report/empGenderData', config)
}

/** 员工职位分布：{ jobList: [...6 项固定顺序], dataList: [...对应人数] } */
export function fetchEmpJobData(config) {
  return http.get('/report/empJobData', config)
}

/** 学员学历分布：[{ name: '本科', value: 5 }, ...]，仅返回有数据的学历 */
export function fetchStudentDegreeData(config) {
  return http.get('/report/studentDegreeData', config)
}

/** 班级人数：{ clazzList: [班级名...], dataList: [人数...] }，返回全部班级（含 0 人） */
export function fetchStudentCountData(config) {
  return http.get('/report/studentCountData', config)
}
