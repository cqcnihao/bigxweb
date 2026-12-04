<template>
  <el-card shadow="never">
    <template #header>
      <div class="card-header">
        <span>SLA 时限配置</span>
        <div>
          <el-button type="warning" plain v-if="authStore.hasPermission('flow:sla:check')" :loading="checking" @click="onCheck">手动执行 SLA 检查</el-button>
          <el-button type="primary" v-if="authStore.hasPermission('flow:sla:create')" @click="openCreate">新增配置</el-button>
        </div>
      </div>
    </template>

    <div class="query-bar">
      <el-input v-model="query.flowDefinitionId" placeholder="流程定义 ID" clearable style="width: 180px" @keyup.enter="load" />
      <el-select v-model="query.enabled" placeholder="启用状态" clearable style="width: 140px">
        <el-option label="启用" :value="1" />
        <el-option label="禁用" :value="0" />
      </el-select>
      <el-button type="primary" @click="load">查询</el-button>
    </div>

    <el-table :data="rows" border stripe v-loading="loading">
      <el-table-column prop="id" label="ID" width="70" align="center" />
      <el-table-column prop="slaName" label="SLA 名称" min-width="160" show-overflow-tooltip />
      <el-table-column prop="flowDefinitionId" label="流程定义 ID" width="120" align="center" />
      <el-table-column prop="taskKey" label="节点 Key" width="130" show-overflow-tooltip>
        <template #default="{ row }">{{ row.taskKey || '全流程' }}</template>
      </el-table-column>
      <el-table-column prop="maxHours" label="最大时长(h)" width="110" align="center" />
      <el-table-column prop="warnBeforeHours" label="提前预警(h)" width="110" align="center" />
      <el-table-column prop="notifyChannels" label="通知方式" width="150" show-overflow-tooltip />
      <el-table-column label="启用" width="90" align="center">
        <template #default="{ row }">
          <el-switch :model-value="row.enabled === 1" :disabled="!authStore.hasPermission('flow:sla:update')"
                     @change="onToggle(row)" />
        </template>
      </el-table-column>
      <el-table-column label="操作" width="140" align="center">
        <template #default="{ row }">
          <el-button link type="primary" v-if="authStore.hasPermission('flow:sla:update')" @click="openEdit(row)">编辑</el-button>
          <el-button link type="danger" v-if="authStore.hasPermission('flow:sla:delete')" @click="onDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination class="pager" v-model:current-page="pager.current" v-model:page-size="pager.size"
                   :total="pager.total" layout="total, sizes, prev, pager, next, jumper"
                   @change="load" />

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑 SLA 配置' : '新增 SLA 配置'" width="560px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="110px">
        <el-form-item label="SLA 名称" prop="slaName">
          <el-input v-model="form.slaName" maxlength="64" placeholder="如：请假审批 24h 时限" />
        </el-form-item>
        <el-form-item label="流程定义 ID" prop="flowDefinitionId">
          <el-input-number v-model="form.flowDefinitionId" :min="1" style="width: 100%" placeholder="关联流程定义" />
        </el-form-item>
        <el-form-item label="节点 Key">
          <el-input v-model="form.taskKey" maxlength="64" placeholder="留空表示全流程 SLA" />
        </el-form-item>
        <el-form-item label="最大时长(h)" prop="maxHours">
          <el-input-number v-model="form.maxHours" :min="1" style="width: 100%" />
        </el-form-item>
        <el-form-item label="提前预警(h)" prop="warnBeforeHours">
          <el-input-number v-model="form.warnBeforeHours" :min="1" style="width: 100%" />
        </el-form-item>
        <el-form-item label="通知方式">
          <el-checkbox-group v-model="form.notifyChannelArr">
            <el-checkbox value="email">邮件</el-checkbox>
            <el-checkbox value="sms">短信</el-checkbox>
            <el-checkbox value="wechat">微信</el-checkbox>
          </el-checkbox-group>
        </el-form-item>
        <el-form-item label="通知接收人">
          <el-input v-model="form.notifyUsers" placeholder="用户 ID 列表，逗号分隔，如 1001,1002" />
        </el-form-item>
        <el-form-item label="启用">
          <el-switch v-model="form.enabledBool" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onSave">保存</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { reactive, ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useAuthStore } from '@/stores/auth'
import { getSlaPage, createSla, updateSla, deleteSla, toggleSla, checkSla } from '@/api/flow'

const authStore = useAuthStore()
const loading = ref(false)
const saving = ref(false)
const checking = ref(false)
const dialogVisible = ref(false)
const rows = ref([])
const query = reactive({ flowDefinitionId: '', enabled: null })
const pager = reactive({ current: 1, size: 10, total: 0 })

const form = reactive({
  id: null, slaName: '', flowDefinitionId: null, taskKey: '',
  maxHours: 24, warnBeforeHours: 2, notifyChannelArr: ['email'], notifyUsers: '', enabledBool: true
})
const rules = {
  slaName: [{ required: true, message: '请输入 SLA 名称', trigger: 'blur' }],
  flowDefinitionId: [{ required: true, message: '请输入流程定义 ID', trigger: 'change' }],
  maxHours: [{ required: true, message: '请输入最大时长', trigger: 'change' }]
}

async function load() {
  loading.value = true
  try {
    const params = {
      current: pager.current, size: pager.size,
      flowDefinitionId: query.flowDefinitionId || undefined,
      enabled: query.enabled ?? undefined
    }
    const res = await getSlaPage(params)
    rows.value = res.data?.records || []
    pager.total = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

function openCreate() {
  Object.assign(form, {
    id: null, slaName: '', flowDefinitionId: null, taskKey: '',
    maxHours: 24, warnBeforeHours: 2, notifyChannelArr: ['email'], notifyUsers: '', enabledBool: true
  })
  dialogVisible.value = true
}

function openEdit(row) {
  Object.assign(form, {
    id: row.id, slaName: row.slaName, flowDefinitionId: row.flowDefinitionId, taskKey: row.taskKey || '',
    maxHours: row.maxHours, warnBeforeHours: row.warnBeforeHours,
    notifyChannelArr: row.notifyChannels ? row.notifyChannels.split(',') : [],
    notifyUsers: row.notifyUsers || '', enabledBool: row.enabled === 1
  })
  dialogVisible.value = true
}

async function onSave() {
  saving.value = true
  try {
    const data = {
      slaName: form.slaName, flowDefinitionId: form.flowDefinitionId, taskKey: form.taskKey || null,
      maxHours: form.maxHours, warnBeforeHours: form.warnBeforeHours,
      notifyChannels: form.notifyChannelArr.join(','), notifyUsers: form.notifyUsers || null,
      enabled: form.enabledBool ? 1 : 0
    }
    if (form.id) {
      await updateSla(form.id, data)
    } else {
      await createSla(data)
    }
    ElMessage.success('保存成功')
    dialogVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function onToggle(row) {
  await toggleSla(row.id, row.enabled === 1 ? 0 : 1)
  ElMessage.success(row.enabled === 1 ? '已禁用' : '已启用')
  load()
}

async function onDelete(row) {
  await ElMessageBox.confirm(`删除 SLA 配置「${row.slaName}」？`, '提示', { type: 'warning' })
  await deleteSla(row.id)
  ElMessage.success('已删除')
  load()
}

async function onCheck() {
  checking.value = true
  try {
    const res = await checkSla()
    ElMessage.success(`SLA 检查完成，触发告警 ${res.data?.alertCount ?? 0} 条`)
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
