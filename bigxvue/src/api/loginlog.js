import request from './request'

export function getLoginLogPage(params) {
  return request.get('/auth/loginlog/page', { params })
}
