<template>
  <el-card shadow="never">
    <template #header>
      <div class="card-header">
        <span>升级规则配置</span>
        <div>
          <el-button type="warning" plain v-if="authStore.hasPermission('flow:escalation:execute')" :loading="checking" @click="onCheck">手动执行升级检查</el-button>
          <el-button type="primary" v-if="authStore.hasPermission('flow:escalation:create')" @click="openCreate">新增规则</el-button>
        </div>
      </div>
    </template>

    <div class="query-bar">
      <el-input v-model="query.keyword" placeholder="规则名称关键词" clearable style="width: 200px" @keyup.enter="load" />
      <el-select v-model="query.status" placeholder="状态" clearable style="width: 140px">
        <el-option label="启用" :value="1" />
        <el-option label="禁用" :value="0" />
      </el-select>
      <el-button type="primary" @click="load">查询</el-button>
    </div>

    <el-table :data="rows" border stripe v-loading="loading">
      <el-table-column prop="id" label="ID" width="70" align="center" />
      <el-table-column prop="ruleName" label="规则名称" min-width="170" show-overflow-tooltip />
      <el-table-column prop="processDefinitionKey" label="流程 Key" width="150" show-overflow-tooltip>
        <template #default="{ row }">{{ row.processDefinitionKey || '全部流程' }}</template>
      </el-table-column>
      <el-table-column prop="triggerType" label="触发条件" width="110" align="center">
        <template #default="{ row }">{{ row.triggerType === 'timeout' ? '超时' : '次数' }}</template>
      </el-table-column>
      <el-table-column prop="timeoutMinutes" label="超时(min)" width="100" align="center" />
      <el-table-column prop="escalationLevel" label="升级级别" width="100" align="center">
        <template #default="{ row }">
          <el-tag size="small" :type="['', 'info', 'warning', 'danger'][row.escalationLevel] || 'info'">
            {{ ['', '主管', '经理', '总监'][row.escalationLevel] || row.escalationLevel }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="targetUserId" label="目标用户" width="100" align="center" />
      <el-table-column prop="targetRole" label="目标角色" width="110" align="center" />
      <el-table-column label="自动转办" width="90" align="center">
        <template #default="{ row }">{{ row.autoTransfer === 1 ? '是' : '否' }}</template>
      </el-table-column>
      <el-table-column label="状态" width="90" align="center">
        <template #default="{ row }">
          <el-switch :model-value="row.status === 1" :disabled="!authStore.hasPermission('flow:escalation:update')"
                     @change="onToggle(row)" />
        </template>
      </el-table-column>
      <el-table-column label="操作" width="170" align="center">
        <template #default="{ row }">
          <el-button link type="primary" v-if="authStore.hasPermission('flow:escalation:list')" @click="showLogs(row)">日志</el-button>
          <el-button link type="primary" v-if="authStore.hasPermission('flow:escalation:update')" @click="openEdit(row)">编辑</el-button>
          <el-button link type="danger" v-if="authStore.hasPermission('flow:escalation:delete')" @click="onDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination class="pager" v-model:current-page="pager.current" v-model:page-size="pager.size"
                   :total="pager.total" layout="total, sizes, prev, pager, next, jumper" @change="load" />

    <!-- 规则表单 -->
    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑升级规则' : '新增升级规则'" width="560px" destroy-on-close>
      <el-form :model="form" :rules="rules" label-width="110px">
        <el-form-item label="规则名称" prop="ruleName">
          <el-input v-model="form.ruleName" maxlength="64" placeholder="如：超时未审批自动升级" />
        </el-form-item>
        <el-form-item label="流程 Key">
          <el-input v-model="form.processDefinitionKey" maxlength="64" placeholder="留空应用于所有流程" />
        </el-form-item>
        <el-form-item label="触发条件" prop="triggerType">
          <el-radio-group v-model="form.triggerType">
            <el-radio value="timeout">超时</el-radio>
            <el-radio value="count">次数</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="超时(min)" prop="timeoutMinutes">
          <el-input-number v-model="form.timeoutMinutes" :min="1" style="width: 100%" />
        </el-form-item>
        <el-form-item label="升级级别" prop="escalationLevel">
          <el-select v-model="form.escalationLevel" style="width: 100%">
            <el-option label="主管" :value="1" />
            <el-option label="经理" :value="2" />
            <el-option label="总监" :value="3" />
          </el-select>
        </el-form-item>
        <el-form-item label="目标用户 ID">
          <el-input v-model="form.targetUserId" placeholder="升级目标用户 ID（与角色二选一）" />
        </el-form-item>
        <el-form-item label="目标角色">
          <el-input v-model="form.targetRole" placeholder="升级目标角色编码（与用户二选一）" />
        </el-form-item>
        <el-form-item label="通知方式">
          <el-checkbox-group v-model="form.notifyArr">
            <el-checkbox value="email">邮件</el-checkbox>
            <el-checkbox value="sms">短信</el-checkbox>
            <el-checkbox value="in_app">站内信</el-checkbox>
          </el-checkbox-group>
        </el-form-item>
        <el-form-item label="自动转办">
          <el-switch v-model="form.autoTransferBool" />
        </el-form-item>
        <el-form-item label="启用">
          <el-switch v-model="form.statusBool" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onSave">保存</el-button>
      </template>
    </el-dialog>

    <!-- 升级日志 -->
    <el-dialog v-model="logsVisible" :title="`升级日志 - ${logRule.ruleName || ''}`" width="760px">
      <el-table :data="logs" border stripe size="small" v-loading="logsLoading" max-height="420">
        <el-table-column prop="id" label="ID" width="70" align="center" />
        <el-table-column prop="instanceId" label="实例 ID" width="100" align="center" />
        <el-table-column prop="triggerTime" label="触发时间" width="160" align="center" />
        <el-table-column label="结果" width="90" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status === 'success' ? 'success' : 'danger'">
              {{ row.status === 'success' ? '成功' : '失败' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="message" label="详情" min-width="200" show-overflow-tooltip />
      </el-table>
      <el-pagination class="pager" v-model:current-page="logPager.current" v-model:page-size="logPager.size"
                     :total="logPager.total" layout="total, prev, pager, next" @change="loadLogs" />
    </el-dialog>
  </el-card>
</template>

<script setup>
import { reactive, ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useAuthStore } from '@/stores/auth'
import { getEscalationPage, createEscalation, updateEscalation, deleteEscalation, updateEscalationStatus, runEscalationCheck, getEscalationLogs } from '@/api/flow'

const authStore = useAuthStore()
const loading = ref(false)
const saving = ref(false)
const checking = ref(false)
const dialogVisible = ref(false)
const logsVisible = ref(false)
const logsLoading = ref(false)
const rows = ref([])
const logs = ref([])
const logRule = reactive({ id: null, ruleName: '' })

const query = reactive({ keyword: '', status: null })
const pager = reactive({ current: 1, size: 10, total: 0 })
const logPager = reactive({ current: 1, size: 10, total: 0 })

const form = reactive({
  id: null, ruleName: '', processDefinitionKey: '', triggerType: 'timeout', timeoutMinutes: 60,
  escalationLevel: 1, targetUserId: '', targetRole: '', notifyArr: ['in_app'], autoTransferBool: false, statusBool: true
})
const rules = {
  ruleName: [{ required: true, message: '请输入规则名称', trigger: 'blur' }],
  triggerType: [{ required: true, message: '请选择触发条件', trigger: 'change' }],
  timeoutMinutes: [{ required: true, message: '请输入超时时间', trigger: 'change' }],
  escalationLevel: [{ required: true, message: '请选择升级级别', trigger: 'change' }]
}

async function load() {
  loading.value = true
  try {
    const params = {
      current: pager.current, size: pager.size,
      keyword: query.keyword || undefined,
      status: query.status ?? undefined
    }
    const res = await getEscalationPage(params)
    rows.value = res.data?.records || []
    pager.total = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

function openCreate() {
  Object.assign(form, {
    id: null, ruleName: '', processDefinitionKey: '', triggerType: 'timeout', timeoutMinutes: 60,
    escalationLevel: 1, targetUserId: '', targetRole: '', notifyArr: ['in_app'], autoTransferBool: false, statusBool: true
  })
  dialogVisible.value = true
}

function openEdit(row) {
  Object.assign(form, {
    id: row.id, ruleName: row.ruleName, processDefinitionKey: row.processDefinitionKey || '',
    triggerType: row.triggerType || 'timeout', timeoutMinutes: row.timeoutMinutes,
    escalationLevel: row.escalationLevel, targetUserId: row.targetUserId || '', targetRole: row.targetRole || '',
    notifyArr: row.notificationMethods ? row.notificationMethods.split(',') : [],
    autoTransferBool: row.autoTransfer === 1, statusBool: row.status === 1
  })
  dialogVisible.value = true
}

async function onSave() {
  saving.value = true
  try {
    const data = {
      ruleName: form.ruleName, processDefinitionKey: form.processDefinitionKey || null,
      triggerType: form.triggerType, timeoutMinutes: form.timeoutMinutes,
      escalationLevel: form.escalationLevel, targetUserId: form.targetUserId || null,
      targetRole: form.targetRole || null, notificationMethods: form.notifyArr.join(','),
      autoTransfer: form.autoTransferBool ? 1 : 0, status: form.statusBool ? 1 : 0
    }
    if (form.id) {
      await updateEscalation(form.id, data)
    } else {
      // 创建端点要求 userId（操作者），由 authStore 提供当前登录人
      await createEscalation(data, { userId: authStore.userInfo?.userId || authStore.userInfo?.id, userName: authStore.userInfo?.username })
    }
    ElMessage.success('保存成功')
    dialogVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function onToggle(row) {
  await updateEscalationStatus(row.id, row.status === 1 ? 0 : 1)
  ElMessage.success(row.status === 1 ? '已禁用' : '已启用')
  load()
}

async function onDelete(row) {
  await ElMessageBox.confirm(`删除升级规则「${row.ruleName}」？`, '提示', { type: 'warning' })
  await deleteEscalation(row.id)
  ElMessage.success('已删除')
  load()
}

async function showLogs(row) {
  logRule.id = row.id
  logRule.ruleName = row.ruleName
  logPager.current = 1
  logsVisible.value = true
  loadLogs()
}

async function loadLogs() {
  logsLoading.value = true
  try {
    const res = await getEscalationLogs({ current: logPager.current, size: logPager.size, escalationId: logRule.id })
    logs.value = res.data?.records || []
    logPager.total = res.data?.total || 0
  } finally {
    logsLoading.value = false
  }
}

async function onCheck() {
  checking.value = true
  try {
    await runEscalationCheck()
    ElMessage.success('升级检查已执行')
    load()
  } finally {
    checking.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.query-bar {
  display: flex;
  gap: 10px;
  margin-bottom: 14px;
}
.pager {
  margin-top: 14px;
  justify-content: flex-end;
}
</style>
