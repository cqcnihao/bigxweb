import request from './request'

const post = (url, data = {}) => request.post(url, data)
const get = (url, params) => request.get(url, { params })

export const jetApi = {
  // 模型 / 表单 / 分组（/flow-jet REST）
  modelList: params => get('/flow-jet/models', params),
  modelDetail: (modelKey, version) => get(`/flow-jet/models/${encodeURIComponent(modelKey)}`, version ? { version } : undefined),
  saveModel: data => post('/flow-jet/models', data),
  deployModel: (modelKey, data = {}) => post(`/flow-jet/models/${encodeURIComponent(modelKey)}/deploy`, data),
  formList: () => get('/flow-jet/models/forms'),
  formDetail: formKey => get(`/flow-jet/models/forms/${encodeURIComponent(formKey)}`),
  saveForm: data => post('/flow-jet/models/forms', data),
  modelGroups: () => get('/flow-jet/models/groups'),
  saveGroup: data => post('/flow-jet/models/groups', data),
  bindBusiness: data => post('/flow-jet/models/bindings', data),

  // 兼容旧 /flow_jet/def 端点
  createModel: data => post('/flow_jet/def/create', data),
  getFlow: modelId => post('/flow_jet/def/get_flow', { modelId }),
  deploy: data => post('/flow_jet/def/deploy', data),
  tempSave: data => post('/flow_jet/def/temp_save', data),
  createForm: data => post('/flow_jet/def/create_form', data),
  oaList: () => post('/flow_jet/def/oa_list'),
  defList: data => post('/flow_jet/def/def_list', data),
  defModelList: data => post('/flow_jet/def/model_list', data),
  start: data => post('/flow_jet/def/start', data),
  startBizFlow: data => post('/flow_jet/def/start_biz_flow', data),
  resubmit: data => post('/flow_jet/def/resubmit', data),

  // 任务 / 审批（/flow_jet/task）
  todoList: data => post('/flow_jet/task/todo_list', data),
  todoCount: data => post('/flow_jet/task/todo_count', data),
  finishedList: data => post('/flow_jet/task/finished_list', data),
  finishedCount: data => post('/flow_jet/task/finished_count', data),
  startByMeList: data => post('/flow_jet/task/start_by_me_list', data),
  startByMeCount: data => post('/flow_jet/task/start_by_me_count', data),
  claim: (taskId, userId) => post('/flow_jet/task/claim', { taskId, userId }),
  transfer: data => post('/flow_jet/task/transfer', data),
  cancel: data => post('/flow_jet/task/cancel', data),
  delegate: data => post('/flow_jet/task/delegate', data),
  urge: data => post('/flow_jet/task/urge', data),
  returnTask: data => post('/flow_jet/task/return', data),
  rejectTargets: taskId => post('/flow_jet/task/reject_targets', { taskId }),
  complete: data => post('/flow_jet/task/complete', data),
  taskDetail: taskId => post('/flow_jet/task/task_detail', { taskId }),
  approveDetail: processInstanceId => post('/flow_jet/task/approve_detail', { processInstanceId }),
  bizApproveDetail: data => post('/flow_jet/task/biz_approve_detail', data),
  trace: taskId => post('/flow_jet/task/trace', { taskId }),

  // 抄送
  ccList: data => post('/flow_jet/task/cc_list', data),
  ccCount: data => post('/flow_jet/task/cc_count', data),
  ccRead: (ccId, userId) => post('/flow_jet/task/cc_read', { ccId, userId }),
  ccUnreadCount: data => post('/flow_jet/task/cc_unread_count', data),
  ccAdd: data => post('/flow_jet/task/cc_add', data),

  // 配置 / 分组
  configPage: data => post('/flow_jet/config/page', data),
  saveConfig: data => post('/flow_jet/config/saveConfig', data),
  groupList: () => post('/flow_jet/group/list'),
  groupAdd: data => post('/flow_jet/group/add', data),

  // 事件（自建 HTTP outbox）
  events: params => get('/flow-jet/events', params),
  deadLetters: params => get('/flow-jet/events/dead-letters', params),
  retryEvent: id => post(`/flow-jet/events/${id}/retry`)
}
