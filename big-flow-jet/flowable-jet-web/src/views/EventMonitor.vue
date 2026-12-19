<template>
  <div class="event-page">
    <div class="stat-grid">
      <div class="stat-card" :class="{ clickable: true, active: mode === 'all' && !status }" @click="filterByStatus('')">
        <div class="stat-label">事件总数</div>
        <div class="stat-value">{{ stats.total }}</div>
      </div>
      <div class="stat-card pending" :class="{ clickable: true, active: mode === 'all' && status === 'PENDING' }" @click="filterByStatus('PENDING')">
        <div class="stat-label">待投递 PENDING</div>
        <div class="stat-value">{{ stats.PENDING }}</div>
      </div>
      <div class="stat-card sent" :class="{ clickable: true, active: mode === 'all' && status === 'SENT' }" @click="filterByStatus('SENT')">
        <div class="stat-label">已投递 SENT</div>
        <div class="stat-value">{{ stats.SENT }}</div>
      </div>
      <div class="stat-card failed" :class="{ clickable: true, active: mode === 'all' && status === 'FAILED' }" @click="filterByStatus('FAILED')">
        <div class="stat-label">失败 FAILED</div>
        <div class="stat-value">{{ stats.FAILED }}</div>
      </div>
      <div class="stat-card dead" :class="{ clickable: true, active: mode === 'dead' }" @click="filterByStatus('DEAD')">
        <div class="stat-label">死信 DEAD</div>
        <div class="stat-value">{{ stats.DEAD }}</div>
      </div>
    </div>

    <div class="card event-card">
      <div class="event-toolbar">
        <div class="toolbar-left">
          <el-radio-group v-model="mode" size="small" @change="onModeChange">
            <el-radio-button value="all">全部事件</el-radio-button>
            <el-radio-button value="dead">死信箱</el-radio-button>
          </el-radio-group>
          <el-select v-model="status" size="small" clearable placeholder="事件状态" style="width: 130px" :disabled="mode === 'dead'">
            <el-option v-for="s in statuses" :key="s" :label="s" :value="s" />
          </el-select>
          <el-select v-model="typeFilter" size="small" clearable placeholder="事件类型" style="width: 180px">
            <el-option v-for="t in eventTypes" :key="t" :label="t" :value="t" />
          </el-select>
          <el-input v-model="keyword" size="small" clearable placeholder="搜索事件 ID / 类型 / 错误 / 载荷" style="width: 240px">
            <template #prefix><el-icon><Search /></el-icon></template>
          </el-input>
        </div>
        <div class="toolbar-right">
          <span class="muted">刷新于 {{ lastUpdated || '-' }}</span>
          <el-select v-model="limit" size="small" style="width: 110px" @change="() => load()">
            <el-option v-for="n in [50, 100, 200, 500]" :key="n" :label="`最近 ${n} 条`" :value="n" />
          </el-select>
          <el-switch v-model="autoRefresh" size="small" active-text="自动刷新" />
          <el-button size="small" :icon="Download" @click="exportEvents">导出</el-button>
          <el-button size="small" :icon="Refresh" :loading="loading" @click="load()">刷新</el-button>
        </div>
      </div>

      <div v-loading="loading" class="table-wrap">
        <el-table
          v-if="displayRows.length"
          :data="displayRows"
          size="small"
          stripe
          :row-class-name="rowClassName"
        >
          <el-table-column prop="id" label="ID" width="70" />
          <el-table-column prop="event_id" label="事件 ID" min-width="230" show-overflow-tooltip />
          <el-table-column prop="event_type" label="事件类型" min-width="150">
            <template #default="{ row }">
              <el-tag size="small" effect="plain">{{ row.event_type }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="110">
            <template #default="{ row }">
              <el-tag size="small" :type="statusType(row.status)" effect="dark">{{ row.status }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="attempts" label="重试次数" width="90" align="center" />
          <el-table-column prop="last_error" label="最近错误" min-width="180" show-overflow-tooltip>
            <template #default="{ row }">
              <span :class="{ error: row.last_error }">{{ row.last_error || '-' }}</span>
            </template>
          </el-table-column>
          <el-table-column label="创建时间" width="165">
            <template #default="{ row }">{{ formatTime(row.created_at) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="160" fixed="right">
            <template #default="{ row }">
              <el-button size="small" :icon="View" @click="openDetail(row)">详情</el-button>
              <el-button
                v-if="row.status === 'FAILED' || row.status === 'DEAD'"
                size="small"
                type="primary"
                plain
                :icon="RefreshRight"
                :loading="retryingId === row.id"
                @click="retry(row)"
              >重投</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-empty v-else-if="!loading" description="暂无事件记录" :image-size="70" />
      </div>
    </div>

    <el-drawer v-model="detailVisible" title="事件详情" size="600px" destroy-on-close>
      <template v-if="selectedRow">
        <el-descriptions :column="1" border size="small">
          <el-descriptions-item label="自增 ID">{{ selectedRow.id }}</el-descriptions-item>
          <el-descriptions-item label="事件 ID">{{ selectedRow.event_id }}</el-descriptions-item>
          <el-descriptions-item label="事件类型">{{ selectedRow.event_type }}</el-descriptions-item>
          <el-descriptions-item label="投递状态">
            <el-tag size="small" :type="statusType(selectedRow.status)" effect="dark">{{ selectedRow.status }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="重试次数">{{ selectedRow.attempts }}</el-descriptions-item>
          <el-descriptions-item label="目标地址">{{ selectedRow.target_url || '-' }}</el-descriptions-item>
          <el-descriptions-item label="创建时间">{{ formatTime(selectedRow.created_at) }}</el-descriptions-item>
          <el-descriptions-item label="更新时间">{{ formatTime(selectedRow.updated_at) }}</el-descriptions-item>
          <el-descriptions-item label="最近错误">
            <span :class="{ error: selectedRow.last_error }">{{ selectedRow.last_error || '-' }}</span>
          </el-descriptions-item>
        </el-descriptions>

        <div class="payload-head">
          <span class="section-title">事件载荷 payload</span>
          <el-button size="small" :icon="CopyDocument" @click="copyPayload">复制 JSON</el-button>
        </div>
        <pre class="payload-code">{{ payloadPretty }}</pre>
      </template>
    </el-drawer>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  Refresh, Search, View, RefreshRight, CopyDocument, Download
} from '@element-plus/icons-vue'
import { jetApi } from '../api/jet'

const statuses = ['PENDING', 'FAILED', 'SENT', 'DEAD']
const mode = ref('all')
const status = ref('')
const typeFilter = ref('')
const keyword = ref('')
const limit = ref(100)
const autoRefresh = ref(false)
const loading = ref(false)
const retryingId = ref(null)
const lastUpdated = ref('')
const allEvents = ref([])
const deadRows = ref([])
const detailVisible = ref(false)
const selectedRow = ref(null)
let timer = null

const eventTypes = computed(() => {
  const set = new Set()
  for (const row of allEvents.value) {
    if (row.event_type) set.add(row.event_type)
  }
  for (const row of deadRows.value) {
    if (row.event_type) set.add(row.event_type)
  }
  return [...set].sort()
})

const displayRows = computed(() => {
  const source = mode.value === 'dead' ? deadRows.value : allEvents.value
  const k = keyword.value.trim().toLowerCase()
  return source.filter(row => {
    if (mode.value !== 'dead' && status.value && row.status !== status.value) return false
    if (typeFilter.value && row.event_type !== typeFilter.value) return false
    if (!k) return true
    return [row.event_id, row.event_type, row.status, row.last_error, row.payload]
      .some(value => String(value || '').toLowerCase().includes(k))
  })
})

const stats = computed(() => {
  const result = { total: allEvents.value.length, PENDING: 0, SENT: 0, FAILED: 0, DEAD: 0 }
  for (const row of allEvents.value) {
    if (row.status in result) result[row.status]++
  }
  return result
})

const payloadPretty = computed(() => {
  const raw = selectedRow.value?.payload
  if (!raw) return '无 payload'
  try {
    return JSON.stringify(typeof raw === 'string' ? JSON.parse(raw) : raw, null, 2)
  } catch {
    return String(raw)
  }
})

onMounted(async () => {
  await load()
})

onBeforeUnmount(stopPolling)

watch(autoRefresh, value => {
  if (value) startPolling()
  else stopPolling()
})

function startPolling () {
  stopPolling()
  timer = setInterval(() => {
    if (!loading.value) load(true)
  }, 5000)
}

function stopPolling () {
  if (timer) {
    clearInterval(timer)
    timer = null
  }
}

function statusType (value) {
  if (value === 'SENT') return 'success'
  if (value === 'PENDING') return 'info'
  if (value === 'FAILED') return 'warning'
  if (value === 'DEAD') return 'danger'
  return 'info'
}

function rowClassName ({ row }) {
  return row.status === 'DEAD' ? 'dead-row' : ''
}

function formatTime (value) {
  if (!value) return '-'
  const text = String(value)
  if (/^\d{4}-\d{2}-\d{2}/.test(text)) return text.replace('T', ' ').slice(0, 19)
  return text
}

function onModeChange () {
  if (mode.value === 'dead') status.value = ''
  load()
}

function filterByStatus (value) {
  if (value === 'DEAD') {
    mode.value = 'dead'
    status.value = ''
  } else {
    mode.value = 'all'
    status.value = value
  }
  load()
}

async function load (silent = false) {
  if (!silent) loading.value = true
  try {
    if (mode.value === 'dead') {
      deadRows.value = await jetApi.deadLetters({ limit: limit.value }) || []
      // 死信视图同时刷新顶部统计
      const all = await jetApi.events({ limit: limit.value }) || []
      allEvents.value = all
    } else {
      allEvents.value = await jetApi.events({ limit: limit.value }) || []
      deadRows.value = allEvents.value.filter(row => row.status === 'DEAD')
    }
    lastUpdated.value = new Date().toLocaleTimeString('zh-CN', { hour12: false })
  } catch {
    // 保留上一次成功数据，避免网络抖动时列表被清空
  } finally {
    if (!silent) loading.value = false
  }
}

function openDetail (row) {
  selectedRow.value = row
  detailVisible.value = true
}

async function retry (row) {
  try {
    await ElMessageBox.confirm(`确认重投事件 ${row.event_id}？状态将重置为 PENDING。`, '重投确认', { type: 'warning' })
  } catch {
    return
  }
  retryingId.value = row.id
  try {
    const res = await jetApi.retryEvent(row.id)
    if (!res || Number(res.affected) < 1) {
      ElMessage.warning('事件状态已变化，仅失败或死信事件可重投')
      await load()
      return
    }
    ElMessage.success('已重置为待投递')
    await load()
  } catch (e) {
    ElMessage.error(e?.message || '重投失败')
  } finally {
    retryingId.value = null
  }
}

function exportEvents () {
  if (!displayRows.value.length) {
    ElMessage.warning('当前没有可导出的事件')
    return
  }
  const blob = new Blob([JSON.stringify(displayRows.value, null, 2)], { type: 'application/json;charset=utf-8' })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = `flow-jet-events-${Date.now()}.json`
  document.body.appendChild(a)
  a.click()
  document.body.removeChild(a)
  URL.revokeObjectURL(url)
  ElMessage.success(`已导出 ${displayRows.value.length} 条事件`)
}

async function copyPayload () {
  const text = payloadPretty.value
  try {
    if (navigator.clipboard?.writeText) {
      await navigator.clipboard.writeText(text)
      ElMessage.success('已复制到剪贴板')
      return
    }
  } catch {
    // 降级到 textarea + execCommand
  }
  try {
    const ta = document.createElement('textarea')
    ta.value = text
    ta.style.position = 'fixed'
    ta.style.opacity = '0'
    document.body.appendChild(ta)
    ta.select()
    const ok = document.execCommand('copy')
    document.body.removeChild(ta)
    if (ok) {
      ElMessage.success('已复制到剪贴板')
      return
    }
  } catch {
    // ignore
  }
  ElMessage.warning('当前浏览器不支持自动复制，请手动选择复制')
}
</script>

<style scoped>
.event-page {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.stat-grid {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 12px;
}
.stat-card {
  background: #fff;
  border-radius: 10px;
  padding: 14px 16px;
  box-shadow: 0 2px 10px rgba(15, 23, 42, 0.06);
  border-left: 4px solid #3b82f6;
}
.stat-card.pending { border-left-color: #6b7280; }
.stat-card.sent { border-left-color: #22c55e; }
.stat-card.failed { border-left-color: #f59e0b; }
.stat-card.dead { border-left-color: #ef4444; }
.stat-card.clickable {
  cursor: pointer;
  transition: box-shadow 0.15s ease, transform 0.15s ease;
}
.stat-card.clickable:hover {
  box-shadow: 0 4px 16px rgba(15, 23, 42, 0.12);
  transform: translateY(-1px);
}
.stat-card.active {
  box-shadow: 0 0 0 2px rgba(59, 130, 246, 0.25), 0 4px 16px rgba(15, 23, 42, 0.1);
}
.muted {
  font-size: 12px;
  color: #9ca3af;
}
.table-wrap {
  min-height: 160px;
}
.stat-label {
  font-size: 12px;
  color: #8a96ab;
}
.stat-value {
  margin-top: 6px;
  font-size: 24px;
  font-weight: 700;
  color: #111827;
  line-height: 1;
}
.card {
  background: #fff;
  border-radius: 10px;
  box-shadow: 0 2px 10px rgba(15, 23, 42, 0.06);
}
.event-card {
  padding: 12px 14px 14px;
}
.event-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 10px;
}
.toolbar-left,
.toolbar-right {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.error {
  color: #ef4444;
}
:deep(.dead-row) {
  --el-table-tr-bg-color: #fff5f5;
}
.payload-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin: 16px 0 8px;
}
.section-title {
  font-size: 13px;
  font-weight: 600;
  color: #1f2937;
}
.payload-code {
  margin: 0;
  padding: 12px;
  background: #0f172a;
  color: #e2e8f0;
  border-radius: 8px;
  font-size: 12px;
  line-height: 1.6;
  overflow: auto;
  max-height: 420px;
  white-space: pre-wrap;
  word-break: break-all;
}
</style>
