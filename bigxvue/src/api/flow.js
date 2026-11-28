import request from './request'
import { normalizeFlowDefList, toBackendFlowDef } from '@/utils/flowCompat'

export function getDefPage(params) {
  return request.get('/flow/definition/page', { params }).then(res => {
    // 统一字段：name/flowName、key/flowCode、id/flowDefinitionId 双套命名归一
    normalizeFlowDefList(res.data)
    return res
  })
}
export function createDef(data) {
  // 后端实体字段为 flowName/flowCode（@NotBlank），提交前补齐
  return request.post('/flow/definition', toBackendFlowDef(data))
}
export function updateDef(id, data) {
  // 后端是 @PutMapping("/{id}")，必须带路径 ID（否则 405）
  return request.put('/flow/definition/' + id, toBackendFlowDef(data))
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
export function terminateInst(id, reason) {
  return request.post('/flow/instance/' + id + '/terminate', null, { params: { reason } })
}
export function suspendInst(id) {
  return request.post('/flow/instance/' + id + '/suspend')
}
export function resumeInst(id) {
  return request.post('/flow/instance/' + id + '/resume')
}
export function urgeInst(id, params) {
  return request.post('/flow/instance/' + id + '/urge', null, { params })
}
export function withdrawInst(id, params) {
  return request.post('/flow/instance/' + id + '/withdraw', null, { params })
}
export function getInstDiagram(id) {
  return request.get('/flow/instance/' + id + '/diagram')
}

export function getTaskPage(params) {
  return request.get('/flow/task/page', { params })
}
// 任务操作的 claim/complete/reject/transfer/delegate 等函数见文末"任务操作（对齐后端契约）"区块

export function getLogPage(params) {
  return request.get('/flow/operation-log/page', { params })
}
export function getLog(id) {
  return request.get('/flow/operation-log/' + id)
}
export function cleanLogs(beforeDays) {
  return request.post('/flow/operation-log/clean', null, { params: { beforeDays } })
}
// 流程中心非业务操作日志统计（通用 operation_log 表）
export function getOpLogStats() {
  return request.get('/flow/operation-log/stats')
}
// 业务级流程操作日志（flow_operation_log：审批/发起/转办等业务动作历史，FlowBizOperationLogController）
export function getBizLogPage(params) {
  return request.get('/flow/biz-log/page', { params })
}
export function getBizLogStats(params) {
  return request.get('/flow/biz-log/stats', { params })
}
export function getBizLogChart(params) {
  // type: daily/weekly/monthly/byModule/byUser
  return request.get('/flow/biz-log/chart', { params })
}
export function exportBizLogs(params) {
  return request.get('/flow/biz-log/export', { params })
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
export function createGroup(data, params) {
  // 后端另要求 @RequestParam Long userId / String userName
  return request.post('/flow/candidate-group', data, { params })
}
export function updateGroup(id, data, params) {
  return request.put('/flow/candidate-group/' + id, data, { params })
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
export function removeGroupMember(groupId, userId) {
  // 后端 @RequestParam List<String> userIds
  return request.delete('/flow/candidate-group/' + groupId + '/members', { params: { userIds: userId } })
}

// ==================== 任务操作（对齐后端契约） ====================
// 后端：POST /flow/task/{taskId}/claim?userId=&userName=
export function claimTask(taskId, userId, userName) {
  return request.post('/flow/task/' + taskId + '/claim', null, { params: { userId, userName } })
}
export function unclaimTask(taskId, userId) {
  return request.post('/flow/task/' + taskId + '/unclaim', null, { params: { userId } })
}
// CompleteTaskRequest: { taskId, action: approve|reject, comment, attachment, variables }
export function completeTask(data, userId, userName) {
  return request.post('/flow/task/complete', data, { params: { userId, userName } })
}
// TransferTaskRequest: { taskId, targetAssignee, targetAssigneeName, reason }
export function transferTask(data, userId, userName) {
  return request.post('/flow/task/transfer', data, { params: { userId, userName } })
}
export function delegateTask(taskId, targetUserId, userId, userName) {
  return request.post('/flow/task/' + taskId + '/delegate', null, { params: { targetUserId, userId, userName } })
}
// RejectRequest: { taskId, reason, targetNodeKey, variables }
export function rejectTask(data, userId, userName) {
  return request.post('/flow/task/reject', data, { params: { userId, userName } })
}
// AddSignRequest: { taskId, userIds: [], userNames: [], signType: before|after|parallel, reason }
export function addSignTask(data, userId, userName) {
  return request.post('/flow/task/addSign', data, { params: { userId, userName } })
}
export function ccTask(taskId, userIds, senderName) {
  return request.post('/flow/task/' + taskId + '/cc', null, { params: { userIds: userIds.join(','), senderName } })
}
// BatchCompleteTaskRequest: { taskIds, action: approve|reject|transfer, comment, taskComments, targetAssignee, variables }
export function batchCompleteTask(data, userId, userName) {
  return request.post('/flow/task/batchComplete', data, { params: { userId, userName } })
}

// ==================== 流程实例补充 ====================
export function getMyInstPage(params) {
  return request.get('/flow/instance/my/page', { params })
}
export function getInstById(id) {
  return request.get('/flow/instance/' + id)
}
// 审批历史（JSON 列表）
export function getApprovals(id) {
  return request.get('/flow/instance/' + id + '/approvals')
}
// 审批历史 CSV 导出（Blob）
export function exportApprovals(id) {
  return request.get('/flow/instance/' + id + '/approvals/export', { responseType: 'blob' })
}

// ==================== BPMN 文件 ====================
// 已部署 BPMN XML（application/xml，返回原始文本 response，取 response.data）
export function getDeployedBpmnXml(definitionId) {
  return request.get('/flow/file/deployed/' + definitionId, { responseType: 'text', transformResponse: [d => d] })
}
// BPMN XML 下载（Blob）
export function downloadDeployedBpmn(definitionId) {
  return request.get('/flow/file/deployed/' + definitionId, { responseType: 'blob' })
}
// BPMN 文件上传（FormData，跳过国密加密）
export function uploadBpmn(file) {
  const formData = new FormData()
  formData.append('file', file)
  return request.post('/flow/definition/upload', formData, { _skipEncrypt: true, headers: { 'Content-Type': 'multipart/form-data' } })
}
export function cloneDef(id, params) {
  return request.post('/flow/definition/' + id + '/clone', null, { params })
}
export function batchDeleteDef(ids) {
  return request.delete('/flow/definition/batch', { data: ids })
}

// ==================== 流程变量 ====================
export function getVariables(instanceId) {
  return request.get('/flow/variable/' + instanceId)
}
export function setVariable(instanceId, variableName, value) {
  return request.post('/flow/variable/' + instanceId, value, { params: { variableName } })
}

// ==================== 作业管理 ====================
export function getJobList(type) {
  return request.get('/flow/job/list', { params: { type } })
}
export function getJobCount() {
  return request.get('/flow/job/count')
}
export function retryJob(id) {
  return request.post('/flow/job/' + id + '/retry')
}
export function deleteJob(id) {
  return request.delete('/flow/job/' + id)
}
export function setVariablesBatch(instanceId, data) {
  return request.post('/flow/variable/' + instanceId + '/batch', data)
}
export function deleteVariable(instanceId, variableName) {
  return request.delete('/flow/variable/' + instanceId + '/' + variableName)
}
export function getVariableHistory(instanceId) {
  return request.get('/flow/variable/' + instanceId + '/history')
}

// ==================== 流程版本 ====================
export function getVersionList(flowDefinitionId) {
  return request.get('/flow/version/list/' + flowDefinitionId)
}
export function getActiveVersion(flowDefinitionId) {
  return request.get('/flow/version/active/' + flowDefinitionId)
}
export function publishVersion(flowDefinitionId, params) {
  return request.post('/flow/version/publish/' + flowDefinitionId, null, { params })
}
export function rollbackVersion(versionId, params) {
  return request.post('/flow/version/' + versionId + '/rollback', null, { params })
}
export function compareVersions(versionId1, versionId2) {
  return request.get('/flow/version/compare', { params: { versionId1, versionId2 } })
}

// ==================== 流程统计 ====================
export function getStatisticsDashboard() {
  return request.get('/flow/statistics/dashboard')
}
export function getStatisticsFull(params) {
  return request.get('/flow/statistics/dashboard/full', { params })
}
export function getStatisticsWorkload() {
  return request.get('/flow/statistics/workload')
}
export function getStatisticsHot(top) {
  return request.get('/flow/statistics/hot-process', { params: { top } })
}
export function getTimeoutTasks() {
  return request.get('/flow/statistics/timeout/tasks')
}
export function getUpcomingTasks(withinHours) {
  return request.get('/flow/statistics/timeout/upcoming', { params: { withinHours } })
}

// ==================== 通知中心 ====================
export function getNotificationPage(params) {
  return request.get('/flow/notification/page', { params })
}
export function getUnreadCount(userId) {
  return request.get('/flow/notification/unread-count', { params: { userId } })
}
export function readNotification(id, userId) {
  return request.post('/flow/notification/read/' + id, null, { params: { userId } })
}
export function readAllNotifications(userId) {
  return request.post('/flow/notification/read-all', null, { params: { userId } })
}
export function deleteNotification(id, userId) {
  return request.delete('/flow/notification/' + id, { params: { userId } })
}

// ==================== Webhook 管理 ====================
export function getWebhookPage(params) {
  return request.get('/flow/webhook/page', { params })
}
export function getWebhook(id) {
  return request.get('/flow/webhook/' + id)
}
export function createWebhook(data, params) {
  return request.post('/flow/webhook', data, { params })
}
export function updateWebhook(id, data) {
  return request.put('/flow/webhook/' + id, data)
}
export function deleteWebhook(id) {
  return request.delete('/flow/webhook/' + id)
}
export function updateWebhookStatus(id, status) {
  return request.put('/flow/webhook/' + id + '/status', null, { params: { status } })
}
export function testWebhook(id) {
  return request.post('/flow/webhook/' + id + '/test')
}
export function triggerWebhook(eventType, data) {
  return request.post('/flow/webhook/trigger', data, { params: { eventType } })
}
export function getWebhookLogs(params) {
  return request.get('/flow/webhook/logs', { params })
}

// ==================== SLA 配置 ====================
export function getSlaPage(params) {
  return request.get('/flow/sla/page', { params })
}
export function getSla(id) {
  return request.get('/flow/sla/' + id)
}
export function createSla(data) {
  return request.post('/flow/sla', data)
}
export function updateSla(id, data) {
  return request.put('/flow/sla/' + id, data)
}
export function deleteSla(id) {
  return request.delete('/flow/sla/' + id)
}
export function toggleSla(id, enabled) {
  return request.post('/flow/sla/' + id + '/toggle', null, { params: { enabled } })
}
export function checkSla() {
  return request.post('/flow/sla/check')
}

// ==================== 迁移/归档 ====================
export function exportDefinitions(ids) {
  return request.post('/flow/migration/export', ids)
}
export function importDefinitions(jsonText) {
  return request.post('/flow/migration/import', jsonText)
}
export function migrateInstances(params) {
  return request.post('/flow/migration/migrate', null, { params })
}
export function checkCompatibility(params) {
  return request.get('/flow/migration/compatibility', { params })
}
export function batchUpdateCategory(ids, newCategory) {
  return request.post('/flow/migration/batch-category', ids, { params: { newCategory } })
}
export function archiveInstances(beforeDays) {
  return request.post('/flow/migration/archive', null, { params: { beforeDays } })
}
export function getArchivedPage(params) {
  return request.get('/flow/migration/archived', { params })
}
export function restoreInstance(instanceId) {
  return request.post('/flow/migration/restore/' + instanceId)
}
export function getArchiveStats() {
  return request.get('/flow/migration/archive-stats')
}

// ==================== 收藏 ====================
export function addFavorite(flowDefinitionId) {
  return request.post('/flow/favorite/add', null, { params: { flowDefinitionId } })
}
export function removeFavorite(flowDefinitionId) {
  return request.delete('/flow/favorite/remove', { params: { flowDefinitionId } })
}
export function getMyFavorites() {
  return request.get('/flow/favorite/my-list').then(res => {
    normalizeFlowDefList(res.data)
    return res
  })
}
export function checkFavorite(flowDefinitionId) {
  return request.get('/flow/favorite/check', { params: { flowDefinitionId } })
}
export function getRecommendFavorites(limit) {
  return request.get('/flow/favorite/recommend', { params: { limit } }).then(res => {
    normalizeFlowDefList(res.data)
    return res
  })
}

// ==================== 流程角色授权 ====================
export function getAvailableRoles() {
  return request.get('/flow/user-role/available-roles')
}
export function getRolesOfUser(userId) {
  return request.get('/flow/user-role/roles/' + userId)
}
export function getUsersOfRole(roleCode) {
  return request.get('/flow/user-role/users', { params: { roleCode } })
}
export function assignRole(userId, roleCode) {
  return request.post('/flow/user-role/assign', null, { params: { userId, roleCode } })
}
export function batchAssignRole(userIds, roleCode) {
  return request.post('/flow/user-role/batch-assign', userIds, { params: { roleCode } })
}
export function revokeRole(userId, roleCode) {
  return request.post('/flow/user-role/revoke', null, { params: { userId, roleCode } })
}

// ==================== 流程权限（查看） ====================
export function getMyFlowPermissions() {
  return request.get('/flow/permission/my-permissions')
}
export function getAvailablePermissions() {
  return request.get('/flow/permission/available')
}
export function getMyFlowRoles() {
  return request.get('/flow/permission/my-roles')
}

// ==================== 升级规则 ====================
export function getEscalationPage(params) {
  return request.get('/flow/escalation/page', { params })
}
export function getEscalation(id) {
  return request.get('/flow/escalation/' + id)
}
export function createEscalation(data, params) {
  return request.post('/flow/escalation', data, { params })
}
export function updateEscalation(id, data) {
  return request.put('/flow/escalation/' + id, data)
}
export function deleteEscalation(id) {
  return request.delete('/flow/escalation/' + id)
}
export function updateEscalationStatus(id, status) {
  return request.put('/flow/escalation/' + id + '/status', null, { params: { status } })
}
export function runEscalationCheck() {
  return request.post('/flow/escalation/check')
}
export function getEscalationLogs(params) {
  return request.get('/flow/escalation/logs', { params })
}

// ==================== 数据一致性巡检 ====================
export function runConsistencyCheck() {
  return request.post('/flow/consistency/check')
}
export function runConsistencyRepair() {
  return request.post('/flow/consistency/repair')
}