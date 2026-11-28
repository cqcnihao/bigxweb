<template>
  <div class="page-container">
    <!-- 统计卡片 -->
    <el-row :gutter="16" class="stat-row">
      <el-col :span="6">
        <div class="stat-card">
          <div class="stat-value">{{ stats.totalCount ?? 0 }}</div>
          <div class="stat-label">操作总数</div>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="stat-card stat-success">
          <div class="stat-value">{{ stats.successCount ?? 0 }}</div>
          <div class="stat-label">成功次数</div>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="stat-card stat-fail">
          <div class="stat-value">{{ stats.failCount ?? 0 }}</div>
          <div class="stat-label">失败次数</div>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="stat-card stat-rate">
          <div class="stat-value">{{ stats.successRate || '0%' }}</div>
          <div class="stat-label">成功率</div>
        </div>
      </el-col>
    </el-row>

    <!-- 最近 7 天趋势（纯 CSS 柱状，避免引入图表库依赖） -->
    <div class="chart-box" v-if="dailyBars.length">
      <div class="chart-title">最近 7 天操作量</div>
      <div class="chart-bars">
        <div v-for="b in dailyBars" :key="b.label" class="bar-col">
          <div class="bar-track">
            <div class="bar-fill" :style="{ height: b.pct + '%' }" :title="`${b.label}：${b.value} 次`"></div>
          </div>
          <div class="bar-value">{{ b.value }}</div>
          <div class="bar-label">{{ b.label }}</div>
        </div>
      </div>
    </div>

    <!-- 查询栏 -->
    <div class="toolbar">
      <el-input v-model="queryForm.module" placeholder="模块" clearable style="width: 160px" @keyup.enter="handleSearch" @clear="handleSearch" />
      <el-input v-model="queryForm.type" placeholder="操作类型" clearable style="width: 160px" @keyup.enter="handleSearch" @clear="handleSearch" />
      <el-select v-model="queryForm.status" placeholder="状态" clearable style="width: 120px" @change="handleSearch">
        <el-option label="成功" value="success" />
        <el-option label="失败" value="fail" />
      </el-select>
      <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
      <el-button :icon="Refresh" @click="handleReset">重置</el-button>
      <div class="toolbar-right">
        <el-button v-if="authStore.hasPermission('flow:log:export')" :icon="Download" :loading="exporting" @click="handleExport">导出 CSV</el-button>
      </div>
    </div>

    <!-- 明细表 -->
    <el-table v-loading="loading" :data="records" border stripe>
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="operatorName" label="操作人" width="110" show-overflow-tooltip>
        <template #default="{ row }">{{ row.operatorName || row.operatorId || '-' }}</template>
      </el-table-column>
      <el-table-column prop="module" label="模块" width="110" show-overflow-tooltip />
      <el-table-column prop="type" label="操作类型" width="110" show-overflow-tooltip />
      <el-table-column prop="description" label="描述" min-width="180" show-overflow-tooltip />
      <el-table-column prop="requestUri" label="请求URI" min-width="180" show-overflow-tooltip />
      <el-table-column label="状态" width="80">
        <template #default="{ row }">
          <el-tag :type="row.status === 'success' ? 'success' : 'danger'" size="small">
            {{ row.status === 'success' ? '成功' : '失败' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="耗时(ms)" width="95">
        <template #default="{ row }">
          <span v-if="row.duration">{{ row.duration }}</span>
          <span v-else style="color: #c0c4cc;">-</span>
        </template>
      </el-table-column>
      <el-table-column label="操作时间" width="170">
        <template #default="{ row }">{{ fmtTime(row.operateTime || row.createTime) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="70" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" size="small" @click="showDetail(row)">详情</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-pagination
      v-model:current-page="queryForm.current"
      v-model:page-size="queryForm.size"
      :total="total"
      :page-sizes="[10, 20, 50]"
      layout="total, sizes, prev, pager, next, jumper"
      class="pagination"
      @size-change="loadData"
      @current-change="loadData"
    />

    <!-- 详情弹窗 -->
    <el-dialog v-model="detailVisible" title="操作详情" width="640px">
      <el-descriptions :column="2" border size="small">
        <el-descriptions-item label="ID">{{ detail.id }}</el-descriptions-item>
        <el-descriptions-item label="操作人">{{ detail.operatorName || detail.operatorId || '-' }}</el-descriptions-item>
        <el-descriptions-item label="模块">{{ detail.module || '-' }}</el-descriptions-item>
        <el-descriptions-item label="操作类型">{{ detail.type || '-' }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag :type="detail.status === 'success' ? 'success' : 'danger'" size="small">
            {{ detail.status === 'success' ? '成功' : '失败' }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="耗时">{{ detail.duration || 0 }} ms</el-descriptions-item>
        <el-descriptions-item label="请求方法">{{ detail.requestMethod || '-' }}</el-descriptions-item>
        <el-descriptions-item label="客户端IP">{{ detail.clientIp || '-' }}</el-descriptions-item>
        <el-descriptions-item label="请求URI" :span="2">{{ detail.requestUri || '-' }}</el-descriptions-item>
        <el-descriptions-item label="描述" :span="2">{{ detail.description || '-' }}</el-descriptions-item>
        <el-descriptions-item label="操作时间" :span="2">{{ fmtTime(detail.operateTime || detail.createTime) }}</el-descriptions-item>
        <el-descriptions-item v-if="detail.errorMsg" label="错误信息" :span="2">
          <span style="color: #f56c6c;">{{ detail.errorMsg }}</span>
        </el-descriptions-item>
        <el-descriptions-item v-if="detail.requestParams" label="请求参数" :span="2">
          <pre class="param-block">{{ fmtParams(detail.requestParams) }}</pre>
        </el-descriptions-item>
      </el-descriptions>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { Search, Refresh, Download } from '@element-plus/icons-vue'
import { getBizLogPage, getBizLogStats, getBizLogChart, exportBizLogs } from '@/api/flow'
import { useAuthStore } from '@/stores/auth'

const authStore = useAuthStore()

const loading = ref(false)
const exporting = ref(false)
const records = ref([])
const total = ref(0)
const stats = ref({})
const dailyBars = ref([])
const queryForm = reactive({ current: 1, size: 10, module: '', type: '', status: '' })

const detailVisible = ref(false)
const detail = ref({})

function fmtTime(t) {
  if (!t) return '-'
  return String(t).replace('T', ' ').slice(0, 19)
}

function fmtParams(p) {
  try {
    return JSON.stringify(JSON.parse(p), null, 2)
  } catch (e) {
    return p
  }
}

async function loadStats() {
  try {
    const res = await getBizLogStats()
    stats.value = res.data || {}
  } catch (e) { /* 统计失败不阻塞明细 */ }
}

async function loadChart() {
  try {
    const res = await getBizLogChart({ type: 'daily' })
    const data = res.data || {}
    // 兼容 labels/data 数组与 {label: value} 对象两种返回形态
    let items = []
    if (Array.isArray(data.labels) && Array.isArray(data.data)) {
      items = data.labels.map((label, i) => ({ label, value: data.data[i] || 0 }))
    } else if (data.list) {
      items = data.list
    }
    const max = Math.max(...items.map(i => i.value), 1)
    dailyBars.value = items.map(i => ({ ...i, pct: Math.round((i.value / max) * 100) }))
  } catch (e) { /* 图表失败不阻塞明细 */ }
}

async function loadData() {
  loading.value = true
  try {
    const params = { current: queryForm.current, size: queryForm.size }
    if (queryForm.module) params.module = queryForm.module
    if (queryForm.type) params.type = queryForm.type
    if (queryForm.status) params.status = queryForm.status
    const res = await getBizLogPage(params)
    records.value = res.data?.records || []
    total.value = res.data?.total || 0
  } catch (e) {} finally {
    loading.value = false
  }
}

function handleSearch() {
  queryForm.current = 1
  loadData()
}

function handleReset() {
  queryForm.module = ''
  queryForm.type = ''
  queryForm.status = ''
  handleSearch()
}

function showDetail(row) {
  detail.value = row
  detailVisible.value = true
}

async function handleExport() {
  exporting.value = true
  try {
    const params = {}
    if (queryForm.module) params.module = queryForm.module
    const res = await exportBizLogs(params)
    ElMessage.success('导出成功，文件已保存到服务端：' + (res.data || ''))
  } catch (e) {} finally {
    exporting.value = false
  }
}

onMounted(() => {
  loadData()
  loadStats()
  loadChart()
})
</script>

<style scoped>
.stat-row { margin-bottom: 16px; }
.stat-card {
  background: #fff;
  border-radius: 8px;
  padding: 18px 20px;
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.08);
}
.stat-value { font-size: 26px; font-weight: 600; color: #303133; }
.stat-success .stat-value { color: #67c23a; }
.stat-fail .stat-value { color: #f56c6c; }
.stat-rate .stat-value { color: #409eff; }
.stat-label { margin-top: 6px; font-size: 13px; color: #909399; }

.chart-box {
  background: #fff;
  border-radius: 8px;
  padding: 16px 20px 10px;
  margin-bottom: 16px;
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.08);
}
.chart-title { font-size: 14px; color: #606266; margin-bottom: 12px; }
.chart-bars { display: flex; align-items: flex-end; gap: 14px; height: 130px; }
.bar-col { flex: 1; display: flex; flex-direction: column; align-items: center; height: 100%; }
.bar-track { flex: 1; width: 36px; display: flex; align-items: flex-end; background: #f5f7fa; border-radius: 4px; overflow: hidden; }
.bar-fill { width: 100%; background: linear-gradient(180deg, #409eff, #79bbff); border-radius: 4px 4px 0 0; min-height: 2px; transition: height 0.4s; }
.bar-value { font-size: 12px; color: #606266; margin-top: 4px; }
.bar-label { font-size: 12px; color: #909399; }

.toolbar { display: flex; gap: 10px; align-items: center; margin-bottom: 14px; flex-wrap: wrap; }
.toolbar-right { margin-left: auto; display: flex; gap: 10px; }
.pagination { margin-top: 14px; justify-content: flex-end; }
.param-block {
  margin: 0;
  max-height: 240px;
  overflow: auto;
  background: #f5f7fa;
  padding: 8px;
  border-radius: 4px;
  font-size: 12px;
  white-space: pre-wrap;
  word-break: break-all;
}
</style>
