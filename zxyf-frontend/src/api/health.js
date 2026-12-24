import http from './http'

/**
 * 健康检查：返回
 * { status, database, departmentCount, empCount, empWorkExperienceCount, clazzCount, studentCount }
 * 侧栏服务卡片据此展示员工 / 部门 / 班级 / 学员数量。
 */
export function fetchHealth(config) {
  return http.get('/api/health', config)
}
