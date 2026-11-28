<template>
  <el-card shadow="never">
    <template #header>
      <div class="card-header">
        <span>Webhook 管理</span>
        <el-button v-if="authStore.hasPermission('flow:webhook:create')" type="primary" :icon="Plus" @click="openDialog()">新建 Webhook</el-button>
      </div>
    </template>
    <el-form :inline="true" :model="queryForm">
      <el-form-item label="关键字"><el-input v-model="queryForm.keyword" clearable /></el-form-item>
      <el-form-item label="状态">
        <el-select v-model="queryForm.status" placeholder="全部" clearable style="width: 120px">
          <el-option label="启用" :value="1" /><el-option label="禁用" :value="0" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" :icon="Search" @click="resetAndLoad">查询</el-button>
      </el-form-item>
    </el-form>
    <el-table :data="tableData" v-loading="loading" border stripe>
      <el-table-column prop="name" label="名称" width="140" />
      <el-table-column prop="url" label="URL" min-width="220" show-overflow-tooltip />
      <el-table-column prop="method" label="方法" width="70" />
      <el-table-column prop="events" label="订阅事件" min-width="180" show-overflow-tooltip />
      <el-table-column prop="authType" label="鉴权" width="80" />
      <el-table-column label="状态" width="80">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">{{ row.status === 1 ? '启用' : '禁用' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="260" fixed="right">
        <template #default="{ row }">
          <el-button v-if="authStore.hasPermission('flow:webhook:update')" size="small" link type="primary" @click="openDialog(row)">编辑</el-button>
          <el-button v-if="authStore.hasPermission('flow:webhook:update')" size="small" link :type="row.status === 1 ? 'warning' : 'success'" @click="handleToggle(row)">{{ row.status === 1 ? '禁用' : '启用' }}</el-button>
          <el-button v-if="authStore.hasPermission('flow:webhook:test')" size="small" link type="success" @click="handleTest(row)">测试</el-button>
          <el-button size="small" link type="info" @click="handleLogs(row)">日志</el-button>
          <el-button v-if="authStore.hasPermission('flow:webhook:delete')" size="small" link type="danger" @click="handleDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-pagination class="pagination" v-model:current-page="queryForm.current" v-model:page-size="queryForm.size"
      :total="total" layout="total, sizes, prev, pager, next, jumper" @size-change="loadData" @current-change="loadData" />

    <el-dialog v-model="dialogVisible" :title="isEdit ? '编辑 Webhook' : '新建 Webhook'" width="640px" destroy-on-close>
      <el-form :model="form" label-width="100px">
        <el-form-item label="名称"><el-input v-model="form.name" /></el-form-item>
        <el-form-item label="URL"><el-input v-model="form.url" placeholder="接收回调的地址" /></el-form-item>
        <el-form-item label="请求方法">
          <el-select v-model="form.method" style="width: 120px">
            <el-option v-for="m in ['POST','GET','PUT']" :key="m" :label="m" :value="m" />
          </el-select>
        </el-form-item>
        <el-form-item label="订阅事件">
          <el-checkbox-group v-model="form.eventList">
            <el-checkbox v-for="e in EVENT_OPTIONS" :key="e" :label="e" :value="e">{{ e }}</el-checkbox>
          </el-checkbox-group>
        </el-form-item>
        <el-form-item label="鉴权方式">
          <el-select v-model="form.authType" style="width: 140px">
            <el-option v-for="a in ['none','basic','bearer','custom']" :key="a" :label="a" :value="a" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="form.authType !== 'none'" label="鉴权凭据"><el-input v-model="form.authCredentials" placeholder="basic: user:pass / bearer: token" /></el-form-item>
        <el-form-item label="自定义头"><el-input v-model="form.headers" type="textarea" :rows="2" placeholder='JSON 对象，如 {"X-Token": "abc"}（可选）' /></el-form-item>
        <el-form-item label="超时(秒)"><el-input-number v-model="form.timeout" :min="1" :max="120" /></el-form-item>
        <el-form-item label="重试次数"><el-input-number v-model="form.retryCount" :min="0" :max="10" /></el-form-item>
        <el-form-item label="描述"><el-input v-model="form.description" type="textarea" :rows="2" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleSubmit">保存</el-button>
      </template>
    </el-dialog>
    <el-drawer v-model="logsVisible" :title="'触发日志 - ' + (logsRow?.name || '')" size="720px">
      <el-table :data="logs" v-loading="logsLoading" border size="small">
        <el-table-column prop="eventType" label="事件" width="120" />
        <el-table-column prop="status" label="状态" width="80">
          <template #default="{ row }">
            <el-tag :type="row.status === 'success' ? 'success' : 'danger'" size="small">{{ row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="responseCode" label="响应码" width="80" />
        <el-table-column label="耗时" width="80">
          <template #default="{ row }">{{ row.duration != null ? row.duration + 'ms' : '-' }}</template>
        </el-table-column>
        <el-table-column prop="errorMessage" label="错误" min-width="150" show-overflow-tooltip />
        <el-table-column prop="triggerTime" label="触发时间" width="160" />
      </el-table>
    </el-drawer>
  </el-card>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { Plus, Search } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import {
  getWebhookPage, createWebhook, updateWebhook, deleteWebhook, updateWebhookStatus,
  testWebhook, getWebhookLogs
} from '@/api/flow'

const EVENT_OPTIONS = ['process.start', 'process.complete', 'process.terminated', 'task.create', 'task.complete', 'task.timeout', 'task.escalated']
const authStore = useAuthStore()
const loading = ref(false)
const tableData = ref([])
const total = ref(0)
const queryForm = ref({ current: 1, size: 10, keyword: '', status: '' })

const dialogVisible = ref(false)
const isEdit = ref(false)
const submitting = ref(false)
const form = ref({})

const logsVisible = ref(false)
const logsLoading = ref(false)
const logs = ref([])
const logsRow = ref(null)

function resetAndLoad() { queryForm.value.current = 1; loadData() }

async function loadData() {
  loading.value = true
  try {
    const res = await getWebhookPage({
      current: queryForm.value.current, size: queryForm.value.size,
      keyword: queryForm.value.keyword || undefined, status: queryForm.value.status ?? undefined
    })
    const data = res.data || {}
    tableData.value = data.records || data.list || []
    total.value = data.total || 0
  } catch (e) {} finally { loading.value = false }
}

function blankForm() {
  return { name: '', url: '', method: 'POST', eventList: [], authType: 'none', authCredentials: '', headers: '', timeout: 10, retryCount: 3, description: '' }
}

function openDialog(row) {
  isEdit.value = !!row
  if (row) {
    form.value = {
      id: row.id, name: row.name, url: row.url, method: row.method || 'POST',
      eventList: (row.events || '').split(',').map(s => s.trim()).filter(Boolean),
      authType: row.authType || 'none', authCredentials: row.authCredentials || '',
      headers: row.headers || '', timeout: row.timeout || 10, retryCount: row.retryCount ?? 3,
      description: row.description || ''
    }
  } else {
    form.value = blankForm()
  }
  dialogVisible.value = true
}

async function handleSubmit() {
  const f = form.value
  if (!f.name || !f.url) { ElMessage.warning('名称和 URL 必填'); return }
  if (!f.eventList.length) { ElMessage.warning('至少订阅一个事件'); return }
  submitting.value = true
  try {
    const payload = {
      name: f.name, url: f.url, method: f.method, events: f.eventList.join(','),
      authType: f.authType, authCredentials: f.authCredentials || undefined,
      headers: f.headers || undefined, timeout: f.timeout, retryCount: f.retryCount,
      description: f.description || undefined
    }
    if (isEdit.value) {
      await updateWebhook(f.id, payload)
      ElMessage.success('保存成功')
    } else {
      await createWebhook(payload, { userId: authStore.userInfo?.userId })
      ElMessage.success('创建成功')
    }
    dialogVisible.value = false
    loadData()
  } catch (e) {} finally { submitting.value = false }
}

async function handleToggle(row) {
  try {
    await updateWebhookStatus(row.id, row.status === 1 ? 0 : 1)
    ElMessage.success(row.status === 1 ? '已禁用' : '已启用')
    loadData()
  } catch (e) {}
}
async function handleTest(row) {
  try {
    const res = await testWebhook(row.id)
    if (res.data === true || res.data?.success) ElMessage.success('测试通过，回调可达')
    else ElMessage.error('测试失败：' + (res.data?.message || '回调无响应'))
  } catch (e) {}
}
async function handleLogs(row) {
  logsRow.value = row
  logsVisible.value = true
  logsLoading.value = true
  try {
    const res = await getWebhookLogs({ webhookId: row.id, current: 1, size: 50 })
    const data = res.data || {}
    logs.value = data.records || data.list || []
  } catch (e) {} finally { logsLoading.value = false }
}
async function handleDelete(row) {
  try {
    await ElMessageBox.confirm('确定删除 Webhook「' + row.name + '」？', '删除', { type: 'warning' })
    await deleteWebhook(row.id)
    ElMessage.success('已删除')
    loadData()
  } catch (e) {}
}

onMounted(loadData)
</script>

<style scoped>
.card-header { display: flex; justify-content: space-between; align-items: center; font-weight: bold; }
.pagination { margin-top: 16px; justify-content: flex-end; display: flex; }
</style>

