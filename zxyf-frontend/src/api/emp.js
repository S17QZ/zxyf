import http from './http'

/** 员工条件分页查询：{ name, gender, begin, end, page, pageSize } -> { total, rows } */
export function fetchEmployees(params, config) {
  return http.get('/emps', { params, ...config })
}

/** 查询全部员工（不分页，用于统计与部门成员数） */
export function fetchAllEmployees(config) {
  return http.get('/emps/list', config)
}

/** 员工详情（含工作经历 exprList） */
export function fetchEmployee(id) {
  return http.get(`/emps/${id}`)
}

export function createEmployee(data) {
  return http.post('/emps', data)
}

export function updateEmployee(data) {
  return http.put('/emps', data)
}

/** 批量删除：DELETE /emps?ids=1,2,3（逗号分隔，不能用数组序列化） */
export function deleteEmployees(ids) {
  const list = Array.isArray(ids) ? ids : [ids]
  return http.delete('/emps', { params: { ids: list.join(',') } })
}
