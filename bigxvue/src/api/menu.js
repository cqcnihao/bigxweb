import request from './request'

export function getMenuTree() {
  return request.get('/auth/menu/tree')
}
export function getMenuList() {
  return request.get('/auth/menu/list')
}
export function createMenu(data) {
  return request.post('/auth/menu', data)
}
export function updateMenu(data) {
  return request.put('/auth/menu', data)
}
export function deleteMenu(id) {
  return request.delete('/auth/menu/' + id)
}
export function assignMenu(roleId, menuIds) {
  return request.post('/auth/menu/assign/' + roleId, menuIds)
}
export function getAssignedMenuIds(roleId) {
  return request.get('/auth/menu/assigned/' + roleId)
}