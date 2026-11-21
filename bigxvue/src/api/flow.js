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