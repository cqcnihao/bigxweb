import request from './request'

export function getDictItems(dictCode) {
  return request.get(`/auth/dict/${dictCode}`)
}

export function getAllDict() {
  return request.get('/auth/dict/all')
}

export function getAllDictWithType() {
  return request.get('/auth/dict/all-with-type')
}

export function getDictLabel(dictCode, itemCode) {
  return request.get(`/auth/dict/${dictCode}/${itemCode}/label`)
}

export function refreshDictCache(dictCode) {
  const params = dictCode ? { dictCode } : {}
  return request.get('/auth/dict/cache/refresh', { params })
}

export function createDictType(data) {
  return request.post('/auth/dict/type', data)
}

export function updateDictType(data) {
  return request.put('/auth/dict/type', data)
}

export function deleteDictType(dictCode) {
  return request.delete(`/auth/dict/type/${dictCode}`)
}

export function listDictData(dictCode) {
  return request.get('/auth/dict/data', { params: { dictCode } })
}

export function createDictData(data) {
  return request.post('/auth/dict/data', data)
}

export function updateDictData(data) {
  return request.put('/auth/dict/data', data)
}

export function deleteDictData(id) {
  return request.delete(`/auth/dict/data/${id}`)
}

export function pageDictType(current, size, keyword) {
  // 后端接收 current/size
  return request.get('/auth/dict/type/page', {
    params: { current: current ?? 1, size: size ?? 10, keyword: keyword || undefined }
  })
}

export function pageDictData(dictCode, current, size, keyword, status) {
  // 后端接收 current/size
  return request.get('/auth/dict/data/page', {
    params: {
      dictCode,
      current: current ?? 1,
      size: size ?? 10,
      keyword: keyword || undefined,
      status: status ?? undefined
    }
  })
}
export function getDictTranslations(id) {
  return request.get(`/auth/dict/data/${id}/translations`)
}