<template>
  <el-card shadow="never">
    <template #header>
      <div class="card-header">
        <span>流程实例</span>
        <el-button v-if="authStore.hasPermission('flow:instance:start')" type="primary" :icon="Plus" @click="openStartDialog()">发起流程</el-button>
      </div>
    </template>
    <el-form :inline="true" :model="queryForm" class="query-form">
      <el-form-item label="发起人ID"><el-input v-model="queryForm.startUserId" clearable placeholder="数字ID" /></el-form-item>
      <el-form-item label="状态">
        <el-select v-model="queryForm.status" placeholder="全部" clearable style="width: 160px">
          <el-option v-for="s in [1, 0, 2, 3]" :key="s" :label="statusText(s)" :value="s" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" :icon="Search" @click="loadData">查询</el-button>
        <el-button :icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>
    <el-table :data="tableData" v-loading="loading" border stripe>
      <el-table-column prop="id" label="实例ID" width="160">
        <template #default="{ row }"><span class="mono">{{ row.id }}</span></template>
      </el-table-column>
      <el-table-column prop="definitionName" label="流程名称" width="150" />
      <el-table-column prop="startUserId" label="发起人" width="100" />
      <el-table-column label="当前节点" width="160">
        <template #default="{ row }">
          <el-tag v-if="row.currentTask" type="warning">{{ row.currentTask }}</el-tag>
          <span v-else style="color: #c0c4cc;">-</span>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="statusTagType(row.status)">{{ statusText(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="startTime" label="发起时间" width="170" />
      <el-table-column prop="endTime" label="结束时间" width="170" />
      <el-table-column label="操作" width="420" fixed="right">
        <template #default="{ row }">
          <el-button v-if="authStore.hasPermission('flow:instance:diagram')" size="small" type="primary" link @click="handleDiagram(row)">流程图</el-button>
          <el-button v-if="authStore.hasPermission('flow:instance:approvals')" size="small" type="primary" link @click="handleApprovals(row)">审批历史</el-button>
          <el-button v-if="authStore.hasPermission('flow:variable:list') && row.status === 1" size="small" type="info" link @click="handleVariables(row)">变量</el-button>
          <el-button v-if="authStore.hasPermission('flow:instance:suspend') && row.status === 1" size="small" type="warning" link @click="handleSuspend(row)">挂起</el-button>
          <el-button v-if="authStore.hasPermission('flow:instance:resume') && row.status === 2" size="small" type="success" link @click="handleResume(row)">恢复</el-button>
          <el-button v-if="authStore.hasPermission('flow:instance:urge') && row.status === 1" size="small" type="info" link @click="handleUrge(row)">催办</el-button>
          <el-button v-if="authStore.hasPermission('flow:instance:withdraw') && row.status === 1" size="small" type="warning" link @click="handleWithdraw(row)">撤回</el-button>
          <el-button v-if="authStore.hasPermission('flow:instance:terminate') && row.status !== 0" size="small" type="danger" link @click="handleTerminate(row)">终止</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-pagination
      class="pagination"
      v-model:current-page="queryForm.current"
      v-model:page-size="queryForm.size"
      :total="total"
      layout="total, sizes, prev, pager, next, jumper"
      @size-change="loadData"
      @current-change="loadData"
    />

    <el-dialog v-model="startVisible" title="发起流程" width="520px" destroy-on-close>
      <el-form :model="startForm" label-width="100px">
        <el-form-item label="流程定义">
          <el-select v-model="startForm.flowDefinitionId" placeholder="选择已发布的流程定义" filterable style="width: 100%">
            <el-option v-for="d in definitions" :key="d.id" :label="d.flowName + '（' + d.flowCode + '）'" :value="d.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="业务主键"><el-input v-model="startForm.businessKey" placeholder="关联的业务单据ID（可选）" /></el-form-item>
        <el-form-item label="标题"><el-input v-model="startForm.title" placeholder="实例标题（必填）" /></el-form-item>
        <el-form-item label="流程变量">
          <el-input v-model="startForm.variablesJson" type="textarea" :rows="4" placeholder='JSON 对象，如 {"days": 3, "reason": "年假"}（可选）' />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="startVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleStart">发起</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="diagramVisible" title="流程图" width="960px" destroy-on-close top="5vh">
      <BpmnDiagram :diagram="diagramData" :loading="diagramLoading" />
    </el-dialog>

    <el-drawer v-model="approvalsVisible" :title="'审批历史 - ' + (currentRow?.definitionName || '')" size="620px">
      <div style="margin-bottom: 10px; text-align: right">
        <el-button size="small" :icon="Download" @click="handleExportApprovals">导出 CSV</el-button>
        <el-button size="small" :icon="Refresh" @click="loadApprovals">刷新</el-button>
      </div>
      <el-table :data="approvals" v-loading="approvalsLoading" border size="small">
        <el-table-column prop="taskName" label="任务" width="130" />
        <el-table-column prop="assigneeName" label="办理人" width="90" />
        <el-table-column prop="action" label="操作" width="80">
          <template #default="{ row }">
            <el-tag :type="actionTagType(row.action)" size="small">{{ actionText(row.action) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="comment" label="审批意见" min-width="150" show-overflow-tooltip />
        <el-table-column prop="approvalTime" label="审批时间" width="160" />
        <el-table-column label="耗时" width="90">
          <template #default="{ row }">{{ row.duration != null ? row.duration + 'ms' : '-' }}</template>
        </el-table-column>
      </el-table>
    </el-drawer>

    <el-drawer v-model="variablesVisible" :title="'流程变量 - 实例 ' + (currentRow?.id || '')" size="620px">
      <div style="margin-bottom: 10px; display: flex; gap: 8px; justify-content: flex-end">
        <el-button v-if="authStore.hasPermission('flow:variable:set')" size="small" type="primary" :icon="Plus" @click="openVarEdit(null)">新增变量</el-button>
        <el-button size="small" :icon="Refresh" @click="loadVariables">刷新</el-button>
      </div>
      <el-table :data="variableRows" v-loading="variablesLoading" border size="small">
        <el-table-column prop="name" label="变量名" min-width="140" show-overflow-tooltip />
        <el-table-column prop="value" label="值" min-width="220" show-overflow-tooltip />
        <el-table-column label="操作" width="130">
          <template #default="{ row }">
            <el-button v-if="authStore.hasPermission('flow:variable:set')" size="small" link type="primary" @click="openVarEdit(row)">编辑</el-button>
            <el-button v-if="authStore.hasPermission('flow:variable:delete')" size="small" link type="danger" @click="handleVarDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-dialog v-model="varEditVisible" title="设置变量" width="440px" append-to-body destroy-on-close>
        <el-form label-width="80px">
          <el-form-item label="变量名"><el-input v-model="varEditForm.name" :disabled="!!varEditForm._editing" /></el-form-item>
          <el-form-item label="变量值">
            <el-input v-model="varEditForm.value" type="textarea" :rows="3" placeholder="任意值（字符串/数字/JSON 对象）" />
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="varEditVisible = false">取消</el-button>
          <el-button type="primary" :loading="varSaving" @click="handleVarSave">保存</el-button>
        </template>
      </el-dialog>
    </el-drawer>
  </el-card>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { Plus, Search, Refresh, Download } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import BpmnDiagram from '@/components/flow/BpmnDiagram.vue'
import {
  getInstPage, getDefPage, startInst, terminateInst, suspendInst, resumeInst, urgeInst, withdrawInst,
  getInstDiagram, getApprovals, exportApprovals, getVariables, setVariable, deleteVariable
} from '@/api/flow'

const authStore = useAuthStore()
const loading = ref(false)
const tableData = ref([])
const total = ref(0)
// 后端 FlowInstance.status：0-已完成，1-进行中，2-已挂起，3-已终止（Integer）
const queryForm = ref({ current: 1, size: 10, startUserId: '', status: '' })

const startVisible = ref(false)
const submitting = ref(false)
const startForm = ref({ flowDefinitionId: null, businessKey: '', title: '', variablesJson: '' })
const definitions = ref([])

const diagramVisible = ref(false)
const diagramLoading = ref(false)
const diagramData = ref({})

const approvalsVisible = ref(false)
const approvalsLoading = ref(false)
const approvals = ref([])

const variablesVisible = ref(false)
const variablesLoading = ref(false)
const variablesMap = ref({})
const varEditVisible = ref(false)
const varSaving = ref(false)
const varEditForm = ref({ name: '', value: '', _editing: false })

const currentRow = ref(null)

const STATUS = { 1: ['运行中', 'success'], 0: ['已完成', 'primary'], 2: ['已挂起', 'warning'], 3: ['已终止', 'danger'] }
const statusText = s => STATUS[s]?.[0] ?? (s ?? '-')
const statusTagType = s => STATUS[s]?.[1] || 'info'
const ACTION = { approve: ['通过', 'success'], reject: ['驳回', 'danger'], transfer: ['转办', 'warning'], delegate: ['委派', 'info'] }
const actionText = a => ACTION[a]?.[0] || a
const actionTagType = a => ACTION[a]?.[1] || 'info'

const variableRows = computed(() =>
  Object.entries(variablesMap.value).map(([name, value]) => ({
    name,
    value: typeof value === 'object' && value !== null ? JSON.stringify(value) : String(value)
  }))
)

async function loadData() {
  loading.value = true
  try {
    const res = await getInstPage({
      current: queryForm.value.current, size: queryForm.value.size,
      startUserId: queryForm.value.startUserId || undefined,
      status: queryForm.value.status === '' ? undefined : queryForm.value.status
    })
    const data = res.data || {}
    tableData.value = data.records || data.list || []
    total.value = data.total || 0
  } catch (e) {} finally { loading.value = false }
}

function resetQuery() {
  queryForm.value = { current: 1, size: 10, startUserId: '', status: '' }
  loadData()
}

async function openStartDialog() {
  startForm.value = { flowDefinitionId: null, businessKey: '', title: '', variablesJson: '' }
  startVisible.value = true
  if (!definitions.value.length) {
    try {
      const res = await getDefPage({ current: 1, size: 100 })
      definitions.value = (res.data?.records || []).filter(d => d.status === 1 || d.published)
    } catch (e) {}
  }
}

function parseVariables(text) {
  if (!text || !text.trim()) return undefined
  const v = JSON.parse(text)
  if (!v || typeof v !== 'object' || Array.isArray(v)) throw new Error('必须是 JSON 对象')
  return v
}

async function handleStart() {
  if (!startForm.value.flowDefinitionId) { ElMessage.warning('请选择流程定义'); return }
  // 后端 StartProcessRequest.title @NotBlank
  if (!startForm.value.title || !startForm.value.title.trim()) { ElMessage.warning('请填写实例标题'); return }
  let variables
  try { variables = parseVariables(startForm.value.variablesJson) }
  catch (e) { ElMessage.warning('流程变量格式错误：' + e.message); return }
  submitting.value = true
  try {
    await startInst({
      flowDefinitionId: startForm.value.flowDefinitionId,
      businessKey: startForm.value.businessKey || undefined,
      title: startForm.value.title || undefined,
      variables,
      startUserId: authStore.userInfo?.userId,
      startUserName: authStore.nickname
    })
    ElMessage.success('发起成功')
    startVisible.value = false
    loadData()
  } catch (e) {} finally { submitting.value = false }
}

async function handleDiagram(row) {
  diagramVisible.value = true
  diagramLoading.value = true
  diagramData.value = {}
  try {
    const res = await getInstDiagram(row.id)
    diagramData.value = res.data || {}
  } catch (e) {} finally { diagramLoading.value = false }
}

async function handleApprovals(row) {
  currentRow.value = row
  approvalsVisible.value = true
  await loadApprovals()
}
async function loadApprovals() {
  approvalsLoading.value = true
  try {
    const res = await getApprovals(currentRow.value.id)
    approvals.value = res.data || []
  } catch (e) {} finally { approvalsLoading.value = false }
}
async function handleExportApprovals() {
  try {
    const res = await exportApprovals(currentRow.value.id)
    const url = URL.createObjectURL(new Blob([res.data], { type: 'text/csv;charset=utf-8' }))
    const a = document.createElement('a')
    a.href = url
    a.download = 'approvals_' + currentRow.value.id + '.csv'
    a.click()
    URL.revokeObjectURL(url)
  } catch (e) {}
}

async function handleVariables(row) {
  currentRow.value = row
  variablesVisible.value = true
  await loadVariables()
}
async function loadVariables() {
  variablesLoading.value = true
  try {
    const res = await getVariables(currentRow.value.id)
    variablesMap.value = res.data || {}
  } catch (e) {} finally { variablesLoading.value = false }
}

function openVarEdit(row) {
  varEditForm.value = row ? { name: row.name, value: row.value, _editing: true } : { name: '', value: '', _editing: false }
  varEditVisible.value = true
}
async function handleVarSave() {
  const f = varEditForm.value
  if (!f.name) { ElMessage.warning('变量名必填'); return }
  let value = f.value
  try { value = JSON.parse(f.value) } catch (e) { /* 保持字符串 */ }
  varSaving.value = true
  try {
    await setVariable(currentRow.value.id, f.name, value)
    ElMessage.success('已保存')
    varEditVisible.value = false
    await loadVariables()
  } catch (e) {} finally { varSaving.value = false }
}
async function handleVarDelete(row) {
  try {
    await ElMessageBox.confirm('确定删除变量「' + row.name + '」？', '删除变量', { type: 'warning' })
    await deleteVariable(currentRow.value.id, row.name)
    ElMessage.success('已删除')
    loadVariables()
  } catch (e) {}
}

async function handleSuspend(row) { try { await suspendInst(row.id); ElMessage.success('已挂起'); loadData() } catch (e) {} }
async function handleResume(row) { try { await resumeInst(row.id); ElMessage.success('已恢复'); loadData() } catch (e) {} }

async function handleUrge(row) {
  try {
    const { value } = await ElMessageBox.prompt('输入催办消息（发送给当前办理人）', '催办', {
      inputPlaceholder: '如：请尽快处理该审批', inputValue: '请尽快处理该审批'
    })
    await urgeInst(row.id, { urgerId: authStore.userInfo?.userId, urgerName: authStore.nickname, message: value })
    ElMessage.success('已催办')
  } catch (e) {}
}
async function handleWithdraw(row) {
  try {
    const { value } = await ElMessageBox.prompt('撤回后流程回到发起节点，输入撤回原因', '撤回', {
      inputPlaceholder: '撤回原因', inputValidator: v => !!v || '撤回原因必填'
    })
    await withdrawInst(row.id, { userId: authStore.userInfo?.userId, reason: value })
    ElMessage.success('已撤回')
    loadData()
  } catch (e) {}
}
async function handleTerminate(row) {
  try {
    const { value } = await ElMessageBox.prompt('确定终止该流程实例？终止后无法恢复。', '终止', {
      type: 'error', inputPlaceholder: '终止原因（可选）'
    })
    await terminateInst(row.id, value)
    ElMessage.success('已终止')
    loadData()
  } catch (e) {}
}

onMounted(loadData)
</script>

<style scoped>
.card-header { display: flex; justify-content: space-between; align-items: center; font-weight: bold; }
.query-form { margin-bottom: 16px; }
.pagination { margin-top: 16px; justify-content: flex-end; display: flex; }
.mono { font-family: 'Consolas', 'Courier New', monospace; font-size: 12px; }
</style>
