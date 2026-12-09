import request from './request'

/**
 * 文件分片上传（断点续传）API
 *
 * 加密策略（对齐后端 FileUploadController 类级 @SmEncrypt，无方法级豁免）：
 * - init / complete：JSON body 走国密信封（request.js 默认加密，不设 _skipEncrypt）
 * - chunk：FormData 二进制明文直传（_skipEncrypt 必须保留，否则 JSON.stringify 破坏分片）；
 *   响应仍会被后端加密，前端按 encrypt 标志自动解密
 * - status / list / download / delete：GET/DELETE 无 body 请求不加密；响应按 encrypt 标志自动解密
 */

/** 初始化上传：返回 uploadId 与已传分片索引（秒传命中时 completed=true） */
export function initUpload(data) {
  return request.post('/auth/file/upload/init', data)
}

/** 上传单个分片（FormData 明文，二进制无法加密；分片大小与服务端约定严格一致） */
export function uploadChunk(uploadId, chunkIndex, blob, onProgress) {
  const formData = new FormData()
  formData.append('uploadId', uploadId)
  formData.append('chunkIndex', String(chunkIndex))
  formData.append('file', blob, 'chunk-' + chunkIndex)
  return request.post('/auth/file/upload/chunk', formData, {
    _skipEncrypt: true,
    headers: { 'Content-Type': 'multipart/form-data' },
    onUploadProgress: onProgress
  })
}

/** 合并分片，返回 accessUrl */
export function completeUpload(uploadId) {
  return request.post('/auth/file/upload/complete', { uploadId })
}

/** 查询上传进度（已传分片索引列表） */
export function getUploadStatus(uploadId) {
  return request.get('/auth/file/upload/status', { params: { uploadId } })
}

/** 下载文件（Blob） */
export function downloadFile(uploadId) {
  return request.get('/auth/file/download', { params: { uploadId }, responseType: 'blob' })
}

/** 我的文件分页列表（current/size/keyword） */
export function listFiles(params) {
  return request.get('/auth/file/list', { params })
}

/** 删除我的文件 */
export function deleteFile(uploadId) {
  return request.delete('/auth/file/' + encodeURIComponent(uploadId))
}
