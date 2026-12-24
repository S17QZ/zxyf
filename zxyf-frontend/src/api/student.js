import http from './http'

/**
 * 学员接口封装（对应后端 /students）。
 * 统一由 http.js 处理 token、{ code, msg, data } 响应与错误提示。
 */

/** 学员条件分页查询：{ name, degree, clazzId, page, pageSize } -> { total, rows }；列表行含 clazzName */
export function fetchStudents(params, config) {
  return http.get('/students', { params, ...config })
}

/** 学员详情（不含 clazzName；含违纪次数与扣分） */
export function fetchStudent(id) {
  return http.get(`/students/${id}`)
}

export function createStudent(data) {
  return http.post('/students', data)
}

export function updateStudent(data) {
  return http.put('/students', data)
}

/** 批量删除：DELETE /students/1,2,3（路径参数逗号分隔，不存在的 id 会被后端忽略） */
export function deleteStudents(ids) {
  const list = Array.isArray(ids) ? ids : [ids]
  return http.delete(`/students/${list.join(',')}`)
}

/** 违纪处理：PUT /students/violation/{id}/{score}；score 为正整数，次数 +1、扣分累加 */
export function addStudentViolation(id, score) {
  return http.put(`/students/violation/${id}/${score}`)
}
