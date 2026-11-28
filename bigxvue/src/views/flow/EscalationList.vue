<template>
  <el-card shadow="never">
    <template #header>
      <div class="card-header">
        <span>任务升级规则</span>
        <div>
          <el-button v-if="authStore.hasPermission('flow:escalation:create')" type="primary" :icon="Plus" @click="openDialog()">新建规则</el-button>
          <el-button v-if="authStore.hasPermission('flow:escalation:execute')" type="warning" @click="handleCheck">手动触发检查</el-button>
          <el-button v-if="authStore.hasPermission('flow:escalation:list')" @click="openLogs()">升级日志</el-button>
        </div>
      </div>
    </template>
    <el-table :data="tableData" v-loading="loading" border stripe>
      <el-table-column prop="ruleName" label="规则名称" width="150" />
      <el-table-column prop="processDefinitionKey" label="流程KEY" width="150" />
      <el-table-column prop="taskKey" label="节点KEY" width="120" />
      <el-table-column prop="triggerType" label="触发方式" width="100">
        <template #default="{ row }">{{ row.triggerType === 'timeout' ? '超时触发' : row.triggerType }}</template>
      </el-table-column>
      <el-table-column prop="timeoutMinutes" label="超时" width="80">
        <template #default="{ row }">{{ row.timeoutMinutes }}min</template>
      </el-table-column>
      <el-table-column prop="escalationLevel" label="升级级别" width="90" />
      <el-table-column prop="targetUserId" label="升级到用户" width="100" />
      <el-table-column prop="targetRole" label="升级到角色" width="110" />
      <el-table-column label="自动转办" width="90">
        <template #default="{ row }">
          <el-tag :type="row.autoTransfer ? 'success' : 'info'" size="small">{{ row.autoTransfer ? '是' : '否' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="80">
        <template #default="{ row }">
          <el-switch :model-value="row.status === 1" @change="handleToggle(row, $event)" />
        </template>
      </el-table-column>
      <el-table-column label="操作" width="140" fixed="right">
        <template #default="{ row }">
          <el-button v-if="authStore.hasPermission('flow:escalation:update')" size="small" link type="primary" @click="openDialog(row)">编辑</el-button>
          <el-button v-if="authStore.hasPermission('flow:escalation:delete')" size="small" link type="danger" @click="handleDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-empty v-if="!loading && !tableData.length" description="暂无升级规则" />
    <el-dialog v-model="dialogVisible" :title="isEdit ? '编辑升级规则' : '新建升级规则'" width="600px" destroy-on-close>
      <el-form :model="form" label-width="110px">
        <el-form-item label="规则名称"><el-input v-model="form.ruleName" /></el-form-item>
        <el-form-item label="流程KEY"><el-input v-model="form.processDefinitionKey" /></el-form-item>
        <el-form-item label="触发方式">
          <el-select v-model="form.triggerType" style="width: 160px"><el-option label="超时触发" value="timeout" /></el-select>
        </el-form-item>
        <el-form-item label="超时(分钟)"><el-input-number v-model="form.timeoutMinutes" :min="1" :max="100000" /></el-form-item>
        <el-form-item label="升级级别"><el-input-number v-model="form.escalationLevel" :min="1" :max="10" /></el-form-item>
        <el-form-item label="升级到用户"><el-input v-model="form.targetUserId" placeholder="用户ID（与角色二选一）" /></el-form-item>
        <el-form-item label="升级到角色"><el-input v-model="form.targetRole" placeholder="角色编码（如 manager）" /></el-form-item>
        <el-form-item label="自动转办"><el-switch v-model="form.autoTransfer" /></el-form-item>
        <el-form-item label="通知渠道">
          <el-checkbox-group v-model="form.channelList">
            <el-checkbox label="站内信" value="inbox" />
            <el-checkbox label="钉钉" value="dingtalk" />
            <el-checkbox label="短信" value="sms" />
            <el-checkbox label="微信" value="wechat" />
          </el-checkbox-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleSubmit">保存</el-button>
      </template>
    </el-dialog>

    <el-drawer v-model="logsVisible" title="升级日志" size="700px">
      <el-table :data="logs" v-loading="logsLoading" border size="small">
        <el-table-column prop="ruleName" label="规则" width="140" />
        <el-table-column prop="taskId" label="任务" width="120" />
        <el-table-column prop="escalationLevel" label="级别" width="60" />
        <el-table-column prop="targetUser" label="升级目标" width="100" />
        <el-table-column prop="result" label="结果" width="80">
          <template #default="{ row }">
            <el-tag :type="row.result === 'success' ? 'success' : 'danger'" size="small">{{ row.result }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="triggerTime" label="触发时间" width="160" />
      </el-table>
    </el-drawer>
  </el-card>
</template>
<script setup>
import { ref, onMounted } from 'vue'
import { Plus } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import {
  getEscalationPage, createEscalation, updateEscalation, deleteEscalation,
  updateEscalationStatus, runEscalationCheck, getEscalationLogs
} from '@/api/flow'

const authStore = useAuthStore()
const loading = ref(false)
const tableData = ref([])
const dialogVisible = ref(false)
const isEdit = ref(false)
const submitting = ref(false)
const form = ref({})
const logsVisible = ref(false)
const logsLoading = ref(false)
const logs = ref([])

async function loadData() {
  loading.value = true
  try {
    const res = await getEscalationPage({ current: 1, size: 100 })
    const data = res.data || {}
    tableData.value = data.records || data.list || []
  } catch (e) {} finally { loading.value = false }
}

function openDialog(row) {
  isEdit.value = !!row
  if (row) {
    form.value = {
      id: row.id, ruleName: row.ruleName, processDefinitionKey: row.processDefinitionKey,
      triggerType: row.triggerType || 'timeout', timeoutMinutes: row.timeoutMinutes, escalationLevel: row.escalationLevel,
      targetUserId: row.targetUserId || '', targetRole: row.targetRole || '',
      autoTransfer: !!row.autoTransfer,
      channelList: (row.notificationMethods || row.notifyChannels || '').split(',').map(s => s.trim()).filter(Boolean)
    }
  } else {
    form.value = { ruleName: '', processDefinitionKey: '', triggerType: 'timeout', timeoutMinutes: 60, escalationLevel: 1, targetUserId: '', targetRole: '', autoTransfer: false, channelList: ['inbox'] }
  }
  dialogVisible.value = true
}

async function handleSubmit() {
  const f = form.value
  if (!f.ruleName || !f.processDefinitionKey || !f.timeoutMinutes) { ElMessage.warning('名称/流程KEY/超时必填'); return }
  if (!f.targetUserId && !f.targetRole) { ElMessage.warning('升级目标（用户或角色）至少填一个'); return }
  submitting.value = true
  try {
    const payload = {
      ruleName: f.ruleName, processDefinitionKey: f.processDefinitionKey,
      triggerType: f.triggerType, timeoutMinutes: f.timeoutMinutes, escalationLevel: f.escalationLevel,
      targetUserId: f.targetUserId || undefined, targetRole: f.targetRole || undefined,
      autoTransfer: f.autoTransfer ? 1 : 0, notificationMethods: f.channelList.join(',')
    }
    if (isEdit.value) { await updateEscalation(f.id, payload); ElMessage.success('保存成功') }
    else { await createEscalation(payload, { userId: authStore.userInfo?.userId }); ElMessage.success('创建成功') }
    dialogVisible.value = false
    loadData()
  } catch (e) {} finally { submitting.value = false }
}

async function handleToggle(row, enabled) {
  try {
    await updateEscalationStatus(row.id, enabled ? 1 : 0)
    row.status = enabled ? 1 : 0
    ElMessage.success(enabled ? '已启用' : '已停用')
  } catch (e) {}
}
async function handleDelete(row) {
  try {
    await ElMessageBox.confirm('确定删除规则「' + row.ruleName + '」？', '删除', { type: 'warning' })
    await deleteEscalation(row.id)
    ElMessage.success('已删除')
    loadData()
  } catch (e) {}
}
async function handleCheck() {
  try {
    const res = await runEscalationCheck()
    ElMessage.success('检查完成：触发升级 ' + (res.data?.escalatedCount ?? res.data ?? 0) + ' 条')
    loadData()
  } catch (e) {}
}
async function openLogs() {
  logsVisible.value = true
  logsLoading.value = true
  try {
    const res = await getEscalationLogs({ current: 1, size: 50 })
    const data = res.data || {}
    logs.value = data.records || data.list || []
  } catch (e) {} finally { logsLoading.value = false }
}

onMounted(loadData)
</script>

<style scoped>
.card-header { display: flex; justify-content: space-between; align-items: center; font-weight: bold; }
</style>

