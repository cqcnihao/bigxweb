import request from './request'

export function getOnlineList(params) {
  return request.get('/auth/online/list', { params })
}
export function kickoutOnlineUser(userId) {
  return request.post('/auth/online/kickout/' + userId)
}
