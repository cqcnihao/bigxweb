<template>
  <div class="page-container">
  <el-row :gutter="16" class="stat-row">
    <el-col :span="6">
      <div class="stat-card"><div class="stat-value">{{ stats.totalCount ?? 0 }}</div><div class="stat-label">操作总数</div></div>
    </el-col>
    <el-col :span="6">
      <div class="stat-card stat-success"><div class="stat-value">{{ stats.successCount ?? 0 }}</div><div class="stat-label">成功次数</div></div>
    </el-col>
    <el-col :span="6">
      <div class="stat-card stat-fail"><div class="stat-value">{{ stats.failCount ?? 0 }}</div><div class="stat-label">失败次数</div></div>
    </el-col>
    <el-col :span="6">
      <div class="stat-card stat-rate"><div class="stat-value">{{ stats.successRate || '0%' }}</div><div class="stat-label">成功率</div></div>
    </el-col>
  </el-row>
  <el-card shadow="never">
    <template #header>
      <div class="card-header">
        <span>操作日志</span>
        <div class="toolbar">
          <el-input
            v-model="queryForm.module"
            placeholder="模块(模糊)"
            clearable
            style="width: 160px"
            @keyup.enter="handleSearch"
            @clear="handleSearch"
          />
          <el-select
            v-model="queryForm.status"
            placeholder="全部状态"
            clearable
            style="width: 120px"
            @change="handleSearch"
          >
            <el-option value="SUCCESS" label="成功" />
            <el-option value="FAIL" label="失败" />
          </el-select>
          <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
          <el-button :icon="Refresh" @click="handleReset">重置</el-button>
          <el-button v-if="authStore.hasPermission('flow:log:clean')" type="danger" :icon="Delete" @click="handleClean">清理旧日志</el-button>
        </div>
      </div>
    </template>
    <el-table :data="tableData" v-loading="loading" border stripe>
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="userId" label="操作人ID" width="100" show-overflow-tooltip />
      <el-table-column prop="module" label="模块" width="120" show-overflow-tooltip />
      <el-table-column prop="operationType" label="类型" width="110" show-overflow-tooltip />
      <el-table-column prop="description" label="描述" min-width="180" show-overflow-tooltip />
      <el-table-column prop="requestUri" label="请求URI" min-width="200" show-overflow-tooltip />
      <el-table-column prop="requestMethod" label="方法" width="90" />
      <el-table-column prop="clientIp" label="IP" width="130" />
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="row.responseStatus === 'SUCCESS' ? 'success' : 'danger'" size="small">
            {{ row.responseStatus === 'SUCCESS' ? '成功' : '失败' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="耗时(ms)" width="100">
        <template #default="{ row }">
          <span v-if="row.executionTime">{{ row.executionTime }}</span>
          <span v-else style="color: #c0c4cc;">-</span>
        </template>
      </el-table-column>
      <el-table-column prop="createTime" label="操作时间" width="180" />
      <el-table-column label="错误信息" min-width="200" show-overflow-tooltip>
        <template #default="{ row }">
          <span v-if="row.errorMessage" style="color: #f56c6c;">{{ row.errorMessage }}</span>
          <span v-else style="color: #c0c4cc;">-</span>
        </template>
      </el-table-column>
    </el-table>
    <el-pagination
      class="pagination"
      v-model:current-page="queryForm.current"
      v-model:page-size="queryForm.size"
      :total="total"
      :page-sizes="[10, 20, 50, 100]"
      layout="total, sizes, prev, pager, next, jumper"
      @size-change="loadData"
      @current-change="loadData"
    />
  </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { Search, Refresh, Delete } from '@element-plus/icons-vue'
import { getLogPage, cleanLogs, getOpLogStats } from '@/api/flow'
import { useAuthStore } from '@/stores/auth'

const authStore = useAuthStore()

const loading = ref(false)
const tableData = ref([])
const total = ref(0)
const stats = ref({})
const queryForm = ref({ current: 1, size: 10, module: '', status: '' })

async function loadStats() {
  try {
    const res = await getOpLogStats()
    stats.value = res.data || {}
  } catch (e) { /* 统计失败不阻塞明细 */ }
}

async function loadData() {
  loading.value = true
  try {
    const params = { current: queryForm.value.current, size: queryForm.value.size }
    if (queryForm.value.module) params.module = queryForm.value.module
    if (queryForm.value.status) params.status = queryForm.value.status

    const res = await getLogPage(params)
    const data = res.data || {}
    tableData.value = data.records || data.list || []
    total.value = data.total || 0
  } catch (e) {} finally { loading.value = false }
}

function handleSearch() {
  queryForm.value.current = 1
  loadData()
}

function handleReset() {
  queryForm.value = { current: 1, size: 10, module: '', status: '' }
  loadData()
}

async function handleClean() {
  try {
    const { value } = await ElMessageBox.prompt(
      '输入要清理多少天前的日志',
      '清理旧日志',
      { confirmButtonText: '确定', cancelButtonText: '取消', inputPattern: /^\d+$/, inputErrorMessage: '请输入正整数', inputDefaultValue: '30' }
    )
    await cleanLogs(parseInt(value))
    ElMessage.success('清理完成')
    loadData()
    loadStats()
  } catch (e) {}
}

onMounted(() => {
  loadData()
  loadStats()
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
.card-header { display: flex; justify-content: space-between; align-items: center; font-weight: bold; }
.toolbar { display: flex; gap: 10px; align-items: center; }
.pagination { margin-top: 16px; justify-content: flex-end; display: flex; }
</style>