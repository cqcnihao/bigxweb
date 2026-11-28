/**
 * 流程模块字段归一化工具
 *
 * 后端历史原因：FlowDefinition 相关数据在部分接口返回 `name/flowName`、
 * `key/flowCode`、`id/flowDefinitionId` 双套字段名。为避免每个页面写
 * `row.name || row.flowName` 式的双重兼容，统一在 API 层归一化。
 */

/**
 * 归一化流程定义/收藏等对象字段（原地补齐，返回同一对象）
 *  - name  ← name || flowName
 *  - key   ← key || flowCode
 *  - id    ← id ?? flowDefinitionId
 */
export function normalizeFlowDef(row) {
  if (!row || typeof row !== 'object') return row
  if (row.name == null) row.name = row.flowName
  if (row.key == null) row.key = row.flowCode
  if (row.id == null) row.id = row.flowDefinitionId
  return row
}

/** 归一化数组响应（records/list/纯数组三种结构均可） */
export function normalizeFlowDefList(data) {
  const list = Array.isArray(data)
    ? data
    : data?.records || data?.list || []
  list.forEach(normalizeFlowDef)
  return data
}

/**
 * 提交方向归一化：前端表单用 name/key，后端 FlowDefinition 实体是
 * flowName/flowCode（@NotBlank 校验 + FlowDefinitionServiceImpl 手工校验），
 * 提交前必须补齐后端字段，否则报"流程名称/编码不能为空"。
 */
export function toBackendFlowDef(data) {
  if (!data || typeof data !== 'object') return data
  return {
    ...data,
    flowName: data.name ?? data.flowName,
    flowCode: data.key ?? data.flowCode
  }
}
