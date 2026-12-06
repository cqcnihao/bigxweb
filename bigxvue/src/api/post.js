import request from './request'

/** 岗位全量列表（管理页 + 用户分配岗位弹窗数据源） */
export function listPosts() {
  return request.get('/auth/post/list')
}

export function createPost(data) {
  return request.post('/auth/post', data)
}

export function updatePost(data) {
  return request.put('/auth/post', data)
}

/** 删除岗位（有关联用户时后端拒绝） */
export function deletePost(postId) {
  return request.delete(`/auth/post/${postId}`)
}
