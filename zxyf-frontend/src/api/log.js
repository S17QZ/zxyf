import http from './http'

/**
 * 操作日志接口封装（对应后端 /log）。
 * 统一由 http.js 处理 token 与错误提示。
 */

/** 操作日志分页查询：{ page, pageSize } -> { total, rows }；按 operate_time DESC, id DESC 排序 */
export function fetchLogs(params, config) {
  return http.get('/log/page', { params, ...config })
}
