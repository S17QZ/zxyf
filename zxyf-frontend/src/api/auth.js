import http from './http'

/**
 * 员工登录：POST /login，成功返回 { id, username, name, token }。
 * silent: true 由登录页自行展示错误信息（避免重复弹出提示）。
 */
export function login(data) {
  return http.post('/login', data, { silent: true })
}
