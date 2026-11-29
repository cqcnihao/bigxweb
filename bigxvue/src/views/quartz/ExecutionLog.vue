<template>
  <el-card shadow="never">
    <template #header>
      <div class="card-header">
        <span>执行日志</span>
        <div class="toolbar">
          <el-input
            v-model="queryForm.jobName"
            placeholder="任务名称（模糊）"
            clearable
            style="width: 180px"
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
            <el-option :value="1" label="成功" />
            <el-option :value="0" label="失败" />
          </el-select>
          <el-select
            v-model="queryForm.triggerType"
            placeholder="全部触发方式"
            clearable
            style="width: 140px"
            @change="handleSearch"
          >
            <el-option value="定时触发" label="定时触发" />
            <el-option value="手动触发" label="手动触发" />
          </el-select>
          <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
          <el-button :icon="Refresh" @click="handleReset">重置</el-button>
          <el-button v-if="authStore.hasPermission('quartz:log:delete')" type="danger" :icon="Delete" :disabled="!selectedIds.length" @click="handleBatchDelete">批量删除</el-button>
        </div>
      </div>
    </template>
    <el-table
      :data="tableData"
      v-loading="loading"
      border
      stripe
      @selection-change="handleSelectionChange"
    >
      <el-table-column v-if="authStore.hasPermission('quartz:log:delete')" type="selection" width="48" />
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="jobName" label="任务名称" width="160" show-overflow-tooltip />
      <el-table-column prop="jobGroup" label="分组" width="100" />
      <el-table-column prop="invokeTarget" label="调用目标" min-width="220" show-overflow-tooltip />
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'danger'" size="small">
            {{ row.status === 1 ? '成功' : '失败' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="triggerType" label="触发方式" width="100" />
      <el-table-column label="耗时(ms)" width="100">
        <template #default="{ row }">
          <span v-if="row.durationMs">{{ row.durationMs }}</span>
          <span v-else style="color: #c0c4cc;">-</span>
        </template>
      </el-table-column>
      <el-table-column prop="startTime" label="开始时间" width="180" />
      <el-table-column prop="endTime" label="结束时间" width="180">
        <template #default="{ row }">
          <span v-if="row.endTime">{{ row.endTime }}</span>
          <span v-else style="color: #c0c4cc;">-</span>
        </template>
      </el-table-column>
      <el-table-column prop="errorMessage" label="错误信息" min-width="200" show-overflow-tooltip>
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
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { Search, Refresh, Delete } from '@element-plus/icons-vue'
import { getLogPage, deleteLogs } from '@/api/quartz'
import { useAuthStore } from '@/stores/auth'

const authStore = useAuthStore()
const loading = ref(false)
const tableData = ref([])
const total = ref(0)
const selectedIds = ref([])
const queryForm = ref({ current: 1, size: 10, jobName: '', status: null, triggerType: '' })

async function loadData() {
  loading.value = true
  try {
    const params = { current: queryForm.value.current, size: queryForm.value.size }
    if (queryForm.value.jobName) params.jobName = queryForm.value.jobName
    if (queryForm.value.status !== null && queryForm.value.status !== '') {
      params.status = queryForm.value.status
    }
    if (queryForm.value.triggerType) params.triggerType = queryForm.value.triggerType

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
  queryForm.value = { current: 1, size: 10, jobName: '', status: null, triggerType: '' }
  loadData()
}

function handleSelectionChange(selection) {
  selectedIds.value = selection.map(s => s.id)
}

async function handleBatchDelete() {
  if (!selectedIds.value.length) return
  try {
    await ElMessageBox.confirm(
      '确定删除选中的 ' + selectedIds.value.length + ' 条执行日志？',
      '提示', { confirmButtonText: '确定', cancelButtonText: '取消', type: 'warning' }
    )
    await deleteLogs(selectedIds.value)
    ElMessage.success('删除成功')
    loadData()
  } catch (e) {}
}

onMounted(loadData)
</script>

<style scoped>
.card-header { display: flex; justify-content: space-between; align-items: center; font-weight: bold; }
.toolbar { display: flex; gap: 10px; align-items: center; }
.pagination { margin-top: 16px; justify-content: flex-end; display: flex; }
</style>