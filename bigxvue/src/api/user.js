import request from './request'

export function getUserPage(params) {
  return request.get('/auth/user/page', { params })
}
export function getUserList() {
  return request.get('/auth/user/list')
}
export function getUser(id) {
  return request.get('/auth/user/' + id)
}
export function createUser(data) {
  return request.post('/auth/user', data)
}
export function updateUser(data) {
  return request.put('/auth/user', data)
}
export function deleteUser(id) {
  return request.delete('/auth/user/' + id)
}
export function assignRoles(userId, roleIds) {
  return request.post('/auth/user/' + userId + '/roles', roleIds)
}
export function resetPassword(userId) {
  return request.post('/auth/user/' + userId + '/reset-password')
}
export function kickoutUser(userId) {
  return request.post('/auth/user/' + userId + '/kickout')
}