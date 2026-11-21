import request from './request'

export function getRolePage(params) {
  return request.get('/auth/role/page', { params })
}
export function getRoleList() {
  return request.get('/auth/role/list')
}
export function getRole(id) {
  return request.get('/auth/role/' + id)
}
export function createRole(data) {
  return request.post('/auth/role', data)
}
export function updateRole(data) {
  return request.put('/auth/role', data)
}
export function deleteRole(id) {
  return request.delete('/auth/role/' + id)
}
export function assignPerms(roleId, permIds) {
  return request.post('/auth/role/' + roleId + '/perms', permIds)
}