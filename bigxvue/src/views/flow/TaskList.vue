<template>
  <el-card shadow="never">
    <template #header>
      <div class="card-header">
        <span>待办任务</span>
        <div>
          <el-button v-if="activeTab === 'pending' && selection.length && authStore.hasPermission('flow:task:complete')"
                     type="success" size="small" :icon="Check" @click="openBatchDialog('approve')">批量通过</el-button>
          <el-button v-if="activeTab === 'pending' && selection.length && authStore.hasPermission('flow:task:complete')"
                     type="danger" size="small" @click="openBatchDialog('reject')">批量驳回</el-button>
          <el-radio-group v-model="activeTab" size="default" @change="resetAndLoad">
            <el-radio-button label="pending">我的待办</el-radio-button>
            <el-radio-button label="claimable">可认领</el-radio-button>
            <el-radio-button label="completed">已办任务</el-radio-button>
          </el-radio-group>
        </div>
      </div>
    </template>
    <el-table :data="tableData" v-loading="loading" border stripe @selection-change="onSelectionChange">
      <el-table-column v-if="activeTab === 'pending'" type="selection" width="42" />
      <el-table-column prop="taskName" label="任务名称" min-width="160" show-overflow-tooltip />
      <el-table-column prop="taskKey" label="节点Key" width="130" show-overflow-tooltip />
      <el-table-column prop="flowInstanceId" label="流程实例" width="150">
        <template #default="{ row }"><span class="mono">{{ row.flowInstanceId }}</span></template>
      </el-table-column>
      <el-table-column label="处理人" width="110">
        <template #default="{ row }">
          <el-tag v-if="row.assigneeName || row.assignee">{{ row.assigneeName || row.assignee }}</el-tag>
          <span v-else style="color: #c0c4cc;">待认领</span>
        </template>
      </el-table-column>
      <el-table-column prop="startTime" label="开始时间" width="170" />
      <el-table-column prop="endTime" label="结束时间" width="170" />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag v-if="activeTab === 'completed'" type="primary">已完成</el-tag>
          <el-tag v-else-if="row.status === 2" type="info">已拾取</el-tag>
          <el-tag v-else type="warning">待处理</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="400" fixed="right">
        <template #default="{ row }">
          <el-button v-if="activeTab === 'claimable' && authStore.hasPermission('flow:task:claim')" size="small" type="success" link @click="handleClaim(row)">认领</el-button>
          <el-button v-if="activeTab !== 'completed' && authStore.hasPermission('flow:task:unclaim') && row.assignee" size="small" type="info" link @click="handleUnclaim(row)">释放</el-button>
          <el-button v-if="activeTab !== 'completed' && authStore.hasPermission('flow:task:complete')" size="small" type="primary" link :icon="Check" @click="handleComplete(row)">办理</el-button>
          <el-button v-if="activeTab !== 'completed' && authStore.hasPermission('flow:task:reject')" size="small" type="danger" link @click="handleReject(row)">驳回</el-button>
          <el-button v-if="activeTab !== 'completed' && authStore.hasPermission('flow:task:transfer')" size="small" type="warning" link @click="handleTransfer(row)">转办</el-button>
          <el-button v-if="activeTab !== 'completed' && authStore.hasPermission('flow:task:delegate')" size="small" type="info" link @click="handleDelegate(row)">委派</el-button>
          <el-button v-if="activeTab !== 'completed' && authStore.hasPermission('flow:task:cc')" size="small" link @click="handleCc(row)">抄送</el-button>
          <el-button v-if="activeTab !== 'completed' && authStore.hasPermission('flow:task:addSign')" size="small" link @click="handleAddSign(row)">加签</el-button>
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

    <el-dialog v-model="dialogVisible" :title="dialogTitle" :width="dialogType === 'complete' && formSchema ? '640px' : '480px'" destroy-on-close>
      <el-form :model="dialogForm" label-width="90px">
        <!-- 动态表单：定义关联了已发布表单时渲染 -->
        <template v-if="dialogType === 'complete' && formSchema">
          <el-divider content-position="left">表单填写</el-divider>
          <DynamicForm ref="dynamicFormRef" v-model="formVariables" :schema="formSchema" />
          <el-divider />
        </template>
        <el-form-item v-if="dialogType === 'complete'" label="办理意见">
          <el-input v-model="dialogForm.comment" type="textarea" :rows="3" placeholder="同意/通过（可选）" />
        </el-form-item>
        <el-form-item v-else-if="dialogType === 'reject'" label="驳回原因">
          <el-input v-model="dialogForm.reason" type="textarea" :rows="3" placeholder="必填" />
        </el-form-item>
        <el-form-item v-if="dialogType === 'reject'" label="驳回节点">
          <el-input v-model="dialogForm.targetNodeKey" placeholder="节点Key（留空驳回到发起人）" />
        </el-form-item>
        <el-form-item v-else-if="dialogType === 'transfer'" label="目标用户">
          <el-input v-model="dialogForm.targetAssignee" placeholder="目标用户ID（必填）" />
        </el-form-item>
        <el-form-item v-else-if="dialogType === 'delegate'" label="目标用户">
          <el-input v-model="dialogForm.targetUserId" placeholder="目标用户ID（委派后由其办理并退回）" />
        </el-form-item>
        <el-form-item v-else-if="dialogType === 'cc'" label="抄送用户">
          <el-input v-model="dialogForm.userIds" placeholder="用户ID，多个用逗号分隔" />
        </el-form-item>
        <template v-else-if="dialogType === 'addSign'">
          <el-form-item label="加签用户">
            <el-input v-model="dialogForm.userIds" placeholder="用户ID，多个用逗号分隔" />
          </el-form-item>
          <el-form-item label="加签方式">
            <el-select v-model="dialogForm.signType" style="width: 100%">
              <el-option label="前置加签（在当前节点前）" value="before" />
              <el-option label="后置加签（在当前节点后）" value="after" />
              <el-option label="并行加签（与当前节点并行）" value="parallel" />
            </el-select>
          </el-form-item>
        </template>
        <el-form-item v-if="['reject','transfer','addSign'].includes(dialogType)" label="原因">
          <el-input v-model="dialogForm.reason2" type="textarea" :rows="2" placeholder="可选" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="confirmDialog">确定</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="batchVisible" :title="batchAction === 'approve' ? '批量通过（' + selection.length + ' 条）' : '批量驳回（' + selection.length + ' 条）'" width="440px" destroy-on-close>
      <el-input v-model="batchComment" type="textarea" :rows="3" placeholder="统一办理意见（可选）" />
      <template #footer>
        <el-button @click="batchVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="confirmBatch">确定</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, onMounted, onUnmounted } from 'vue'
import { Check } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import { connectFlowSse } from '@/utils/flowSse'
import DynamicForm from '@/components/flow/DynamicForm.vue'
import {
  getTaskPage, claimTask, unclaimTask, completeTask, rejectTask, transferTask,
  delegateTask, ccTask, addSignTask, batchCompleteTask, getInstById, getFormByDef
} from '@/api/flow'

const authStore = useAuthStore()
const loading = ref(false)
const tableData = ref([])
const total = ref(0)
const activeTab = ref('pending')
const queryForm = ref({ current: 1, size: 10 })
const selection = ref([])

const dialogVisible = ref(false)
const dialogTitle = ref('')
const dialogType = ref('')
const submitting = ref(false)
const currentTask = ref(null)
const dialogForm = ref({})
/** 动态表单：办理弹窗打开时按定义加载 */
const formSchema = ref('')
const formVariables = ref({})
const dynamicFormRef = ref(null)

const batchVisible = ref(false)
const batchAction = ref('approve')
const batchComment = ref('')

let sse = null

function resetAndLoad() {
  queryForm.value.current = 1
  selection.value = []
  loadData()
}

function onSelectionChange(rows) { selection.value = rows }

async function loadData() {
  loading.value = true
  try {
    const res = await getTaskPage({
      current: queryForm.value.current,
      size: queryForm.value.size,
      type: activeTab.value
    })
    const data = res.data || {}
    tableData.value = data.records || data.list || []
    total.value = data.total || 0
  } catch (e) {} finally { loading.value = false }
}

const me = () => authStore.userInfo?.userId
const myName = () => authStore.nickname
const tid = row => row.taskId || row.id

async function handleClaim(row) {
  try {
    await claimTask(tid(row), me(), myName())
    ElMessage.success('认领成功'); loadData()
  } catch (e) {}
}
async function handleUnclaim(row) {
  try {
    await ElMessageBox.confirm('确定释放该任务（回到候选池）？', '释放', { type: 'warning' })
    await unclaimTask(tid(row), me())
    ElMessage.success('已释放'); loadData()
  } catch (e) {}
}

function openDialog(type, task, title) {
  dialogType.value = type
  currentTask.value = task
  dialogTitle.value = title
  dialogForm.value = { comment: '', reason: '', targetNodeKey: '', targetAssignee: '', targetUserId: '', userIds: '', signType: 'after', reason2: '' }
  dialogVisible.value = true
}

async function handleComplete(row) {
  openDialog('complete', row, '办理任务 - ' + (row.taskName || ''))
  // 加载定义关联的已发布表单（无表单则静默跳过）
  formSchema.value = ''
  formVariables.value = {}
  try {
    const inst = await getInstById(row.flowInstanceId || row.flow_instance_id)
    const defId = inst.data?.flowDefinitionId || inst.data?.definitionId
    if (!defId) return
    const formRes = await getFormByDef(defId)
    const f = formRes.data
    if (f && f.status === 1 && f.formSchema) formSchema.value = f.formSchema
  } catch (e) { /* 表单加载失败不影响办理 */ }
}
function handleReject(row) { openDialog('reject', row, '驳回任务 - ' + (row.taskName || '')) }
function handleTransfer(row) { openDialog('transfer', row, '转办 - ' + (row.taskName || '')) }
function handleDelegate(row) { openDialog('delegate', row, '委派 - ' + (row.taskName || '')) }
function handleCc(row) { openDialog('cc', row, '抄送 - ' + (row.taskName || '')) }
function handleAddSign(row) { openDialog('addSign', row, '加签 - ' + (row.taskName || '')) }

function parseIds(text) {
  return (text || '').split(',').map(s => s.trim()).filter(Boolean)
}

/** 校验动态表单必填项 */
function formRefExpose() {
  return dynamicFormRef.value?.validate()
}

/** 剔除空值，空表单返回 undefined */
function cleanVariables(vars) {
  const out = {}
  for (const [k, v] of Object.entries(vars || {})) {
    if (v !== '' && v !== undefined && v !== null) out[k] = v
  }
  return Object.keys(out).length ? out : undefined
}

async function confirmDialog() {
  if (!currentTask.value) return
  const f = dialogForm.value
  const taskId = tid(currentTask.value)
  submitting.value = true
  try {
    if (dialogType.value === 'complete') {
      if (formSchema.value) {
        try { await formRefExpose() } catch (e) { submitting.value = false; return }
      }
      const vars = formSchema.value ? cleanVariables(formVariables.value) : undefined
      await completeTask({ taskId, action: 'approve', comment: f.comment || undefined, variables: vars }, me(), myName())
    } else if (dialogType.value === 'reject') {
      if (!f.reason) { ElMessage.warning('请填写驳回原因'); submitting.value = false; return }
      await rejectTask({ taskId, reason: f.reason, targetNodeKey: f.targetNodeKey || undefined }, me(), myName())
    } else if (dialogType.value === 'transfer') {
      if (!f.targetAssignee) { ElMessage.warning('请填写目标用户ID'); submitting.value = false; return }
      await transferTask({ taskId, targetAssignee: f.targetAssignee, reason: f.reason2 || undefined }, me(), myName())
    } else if (dialogType.value === 'delegate') {
      if (!f.targetUserId) { ElMessage.warning('请填写目标用户ID'); submitting.value = false; return }
      await delegateTask(taskId, f.targetUserId, me(), myName())
    } else if (dialogType.value === 'cc') {
      const ids = parseIds(f.userIds)
      if (!ids.length) { ElMessage.warning('请填写抄送用户ID'); submitting.value = false; return }
      await ccTask(taskId, ids, myName())
    } else if (dialogType.value === 'addSign') {
      const ids = parseIds(f.userIds)
      if (!ids.length) { ElMessage.warning('请填写加签用户ID'); submitting.value = false; return }
      await addSignTask({ taskId, userIds: ids, signType: f.signType, reason: f.reason2 || undefined }, me(), myName())
    }
    ElMessage.success('操作成功')
    dialogVisible.value = false
    loadData()
  } catch (e) {} finally { submitting.value = false }
}

function openBatchDialog(action) {
  batchAction.value = action
  batchComment.value = ''
  batchVisible.value = true
}

async function confirmBatch() {
  if (!selection.value.length) return
  if (batchAction.value === 'reject' && !batchComment.value) {
    ElMessage.warning('批量驳回请填写统一意见'); return
  }
  submitting.value = true
  try {
    const res = await batchCompleteTask({
      taskIds: selection.value.map(r => tid(r)),
      action: batchAction.value,
      comment: batchComment.value || undefined
    }, me(), myName())
    const r = res.data || {}
    ElMessage.success('批量操作完成：成功 ' + (r.successCount ?? '-') + '，失败 ' + (r.failCount ?? '-'))
    if (r.failList?.length) {
      console.warn('批量审批失败明细:', r.failList)
    }
    batchVisible.value = false
    loadData()
  } catch (e) {} finally { submitting.value = false }
}

onMounted(() => {
  loadData()
  // SSE 实时通知：收到新任务提醒时自动刷新列表
  sse = connectFlowSse(me(), {
    onNotification: n => {
      if (n?.title) ElMessage.info('【' + n.title + '】' + (n.content || ''))
      if (activeTab.value === 'pending') loadData()
    }
  })
})
onUnmounted(() => { sse?.close() })
</script>

<style scoped>
.card-header { display: flex; justify-content: space-between; align-items: center; font-weight: bold; }
.pagination { margin-top: 16px; justify-content: flex-end; display: flex; }
.mono { font-family: 'Consolas', 'Courier New', monospace; font-size: 12px; }
</style>
