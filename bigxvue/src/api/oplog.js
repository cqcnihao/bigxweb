import request from './request'

/** 分页查询操作日志（keyword 模糊匹配 URI/描述） */
export function pageOperationLog(params) {
  return request.get('/auth/oplog/page', { params })
}
