import request from './request'

export function getPermPage(params) {
  return request.get('/auth/perm/page', { params })
}
export function getPermTree() {
  return request.get('/auth/perm/tree')
}
export function createPerm(data) {
  return request.post('/auth/perm', data)
}
export function updatePerm(data) {
  return request.put('/auth/perm', data)
}
export function deletePerm(id) {
  return request.delete('/auth/perm/' + id)
}
export function getPermConsistency() {
  return request.get('/auth/perm/consistency')
}