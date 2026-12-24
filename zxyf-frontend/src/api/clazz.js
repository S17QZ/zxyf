import http from './http'

/**
 * 班级接口封装（对应后端 /clazzs）。
 * 统一由 http.js 处理 token、{ code, msg, data } 响应与错误提示。
 */

/** 班级条件分页查询：{ name, begin, end, page, pageSize } -> { total, rows }；列表行含 masterName / status */
export function fetchClasses(params, config) {
  return http.get('/clazzs', { params, ...config })
}

/** 查询全部班级（不分页，仅基础字段，按 update_time DESC, id DESC） */
export function fetchAllClasses(config) {
  return http.get('/clazzs/list', config)
}

/** 班级详情（仅基础字段，不含 masterName / status） */
export function fetchClass(id) {
  return http.get(`/clazzs/${id}`)
}

export function createClass(data) {
  return http.post('/clazzs', data)
}

export function updateClass(data) {
  return http.put('/clazzs', data)
}

/** 删除班级：DELETE /clazzs/{id}；班级下存在学员时后端返回 code=0 并提示，由请求层统一弹出 */
export function deleteClass(id) {
  return http.delete(`/clazzs/${id}`)
}
