import request from './request'

export function getJobPage(params) {
  return request.get('/quartz/job/page', { params })
}
export function createJob(data) {
  return request.post('/quartz/job', data)
}
export function updateJob(data) {
  return request.put('/quartz/job', data)
}
export function deleteJob(id) {
  return request.delete('/quartz/job/' + id)
}
export function pauseJob(id) {
  return request.post('/quartz/job/' + id + '/pause')
}
export function resumeJob(id) {
  return request.post('/quartz/job/' + id + '/resume')
}
export function triggerJob(id) {
  return request.post('/quartz/job/' + id + '/trigger')
}