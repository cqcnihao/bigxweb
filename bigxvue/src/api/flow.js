import request from './request'

export function getDefPage(params) {
  return request.get('/flow/definition/page', { params })
}
export function createDef(data) {
  return request.post('/flow/definition', data)
}
export function updateDef(data) {
  return request.put('/flow/definition', data)
}
export function deleteDef(id) {
  return request.delete('/flow/definition/' + id)
}
export function publishDef(id) {
  return request.post('/flow/definition/' + id + '/publish')
}
export function suspendDef(id) {
  return request.post('/flow/definition/' + id + '/suspend')
}
export function resumeDef(id) {
  return request.post('/flow/definition/' + id + '/resume')
}

export function getInstPage(params) {
  return request.get('/flow/instance/page', { params })
}
export function startInst(data) {
  return request.post('/flow/instance/start', data)
}
export function terminateInst(id) {
  return request.post('/flow/instance/' + id + '/terminate')
}
export function suspendInst(id) {
  return request.post('/flow/instance/' + id + '/suspend')
}
export function resumeInst(id) {
  return request.post('/flow/instance/' + id + '/resume')
}
export function urgeInst(id) {
  return request.post('/flow/instance/' + id + '/urge')
}
export function withdrawInst(id) {
  return request.post('/flow/instance/' + id + '/withdraw')
}
export function getInstDiagram(id) {
  return request.get('/flow/instance/' + id + '/diagram')
}

export function getTaskPage(params) {
  return request.get('/flow/task/page', { params })
}
export function claimTask(taskId) {
  return request.post('/flow/task/' + taskId + '/claim')
}
export function completeTask(taskId, data) {
  return request.post('/flow/task/' + taskId + '/complete', data)
}
export function rejectTask(taskId, reason) {
  return request.post('/flow/task/' + taskId + '/reject', { reason })
}
export function transferTask(taskId, userId) {
  return request.post('/flow/task/' + taskId + '/transfer', { userId })
}
export function delegateTask(taskId, userId) {
  return request.post('/flow/task/' + taskId + '/delegate', { userId })
}

export function getLogPage(params) {
  return request.get('/flow/operation-log/page', { params })
}
export function getLog(id) {
  return request.get('/flow/operation-log/' + id)
}
export function cleanLogs(beforeDays) {
  return request.post('/flow/operation-log/clean', null, { params: { beforeDays } })
}
export function getLogStats(params) {
  return request.get('/flow/operation-log/stats', { params })
}

export function getCategoryList() {
  return request.get('/flow/category/all')
}
export function getCategory(id) {
  return request.get('/flow/category/' + id)
}
export function createCategory(data) {
  return request.post('/flow/category', data)
}
export function updateCategory(id, data) {
  return request.put('/flow/category/' + id, data)
}
export function deleteCategory(id) {
  return request.delete('/flow/category/' + id)
}
export function updateCategoryStatus(id, status) {
  return request.put('/flow/category/' + id + '/status', null, { params: { status } })
}

export function getTplPage(params) {
  return request.get('/flow/approval-template/page', { params })
}
export function getTplList() {
  return request.get('/flow/approval-template/list')
}
export function getTpl(id) {
  return request.get('/flow/approval-template/' + id)
}
export function createTpl(data) {
  return request.post('/flow/approval-template', data)
}
export function updateTpl(id, data) {
  return request.put('/flow/approval-template/' + id, data)
}
export function deleteTpl(id) {
  return request.delete('/flow/approval-template/' + id)
}

export function getFormPage(params) {
  return request.get('/flow/form/page', { params })
}
export function getFormList() {
  return request.get('/flow/form/list')
}
export function getForm(id) {
  return request.get('/flow/form/' + id)
}
export function getFormByDef(defId) {
  return request.get('/flow/form/by-definition/' + defId)
}
export function createForm(data) {
  return request.post('/flow/form', data)
}
export function updateForm(id, data) {
  return request.put('/flow/form/' + id, data)
}
export function publishForm(id) {
  return request.post('/flow/form/' + id + '/publish')
}
export function deleteForm(id) {
  return request.delete('/flow/form/' + id)
}

export function getGroupPage(params) {
  return request.get('/flow/candidate-group/page', { params })
}
export function createGroup(data) {
  return request.post('/flow/candidate-group', data)
}
export function updateGroup(id, data) {
  return request.put('/flow/candidate-group/' + id, data)
}
export function deleteGroup(id) {
  return request.delete('/flow/candidate-group/' + id)
}
export function updateGroupStatus(id, status) {
  return request.put('/flow/candidate-group/' + id + '/status', null, { params: { status } })
}
export function getGroupMembers(id) {
  return request.get('/flow/candidate-group/' + id + '/members')
}
export function addGroupMember(data) {
  return request.post('/flow/candidate-group/members', data)
}
export function removeGroupMember(groupId, memberId) {
  return request.delete('/flow/candidate-group/' + groupId + '/members', { params: { memberId } })
}