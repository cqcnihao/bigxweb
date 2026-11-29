import request from './request'

export function getDeptTree() {
  return request.get('/auth/dept/tree')
}
export function getDeptList() {
  return request.get('/auth/dept/list')
}
export function getDept(id) {
  return request.get('/auth/dept/' + id)
}
export function createDept(data) {
  return request.post('/auth/dept', data)
}
export function updateDept(data) {
  return request.put('/auth/dept', data)
}
export function deleteDept(id) {
  return request.delete('/auth/dept/' + id)
}
export function getDeptRoles(deptId) {
  return request.get('/auth/dept-role/' + deptId)
}
export function assignDeptRoles(deptId, roleCodes) {
  return request.post('/auth/dept-role/' + deptId, roleCodes)
}