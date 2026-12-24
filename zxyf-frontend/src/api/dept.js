import http from './http'

export function fetchDepartments(config) {
  return http.get('/depts', config)
}

export function fetchDepartment(id) {
  return http.get(`/depts/${id}`)
}

export function createDepartment(data) {
  return http.post('/depts', data)
}

export function updateDepartment(data) {
  return http.put('/depts', data)
}

export function deleteDepartment(id) {
  return http.delete('/depts', { params: { id } })
}
