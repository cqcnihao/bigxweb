<template>
  <el-card shadow="never">
    <template #header>
      <div class="card-header">
        <span>操作日志</span>
        <div class="toolbar">
          <el-input
            v-model="queryForm.operatorName"
            placeholder="操作人(模糊)"
            clearable
            style="width: 160px"
            @keyup.enter="handleSearch"
            @clear="handleSearch"
          />
          <el-input
            v-model="queryForm.module"
            placeholder="模块(模糊)"
            clearable
            style="width: 140px"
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
          <el-button type="danger" :icon="Delete" @click="handleClean">清理旧日志</el-button>
        </div>
      </div>
    </template>
    <el-table :data="tableData" v-loading="loading" border stripe>
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="operatorName" label="操作人" width="120" show-overflow-tooltip />
      <el-table-column prop="module" label="模块" width="120" show-overflow-tooltip />
      <el-table-column prop="type" label="类型" width="100" show-overflow-tooltip />
      <el-table-column prop="description" label="描述" min-width="180" show-overflow-tooltip />
      <el-table-column prop="requestUri" label="请求URI" min-width="200" show-overflow-tooltip />
      <el-table-column prop="requestMethod" label="方法" width="90" />
      <el-table-column prop="clientIp" label="IP" width="130" />
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="row.status === 'SUCCESS' ? 'success' : 'danger'" size="small">
            {{ row.status === 'SUCCESS' ? '成功' : '失败' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="耗时(ms)" width="100">
        <template #default="{ row }">
          <span v-if="row.duration">{{ row.duration }}</span>
          <span v-else style="color: #c0c4cc;">-</span>
        </template>
      </el-table-column>
      <el-table-column prop="operateTime" label="操作时间" width="180" />
      <el-table-column prop="errorMsg" label="错误信息" min-width="200" show-overflow-tooltip>
        <template #default="{ row }">
          <span v-if="row.errorMsg" style="color: #f56c6c;">{{ row.errorMsg }}</span>
          <span v-else style="color: #c0c4cc;">-</span>
        </template>
      </el-table-column>
    </el-table>
    <el-pagination
      class="pagination"
      v-model:current-page="queryForm.pageNum"
      v-model:page-size="queryForm.pageSize"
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
import { ElMessage, ElMessageBox } from 'element-plus'
import { getLogPage, cleanLogs } from '@/api/flow'

const loading = ref(false)
const tableData = ref([])
const total = ref(0)
const queryForm = ref({ pageNum: 1, pageSize: 10, operatorName: '', module: '', status: '' })

async function loadData() {
  loading.value = true
  try {
    const params = { pageNum: queryForm.value.pageNum, pageSize: queryForm.value.pageSize }
    if (queryForm.value.operatorName) params.operatorName = queryForm.value.operatorName
    if (queryForm.value.module) params.module = queryForm.value.module
    if (queryForm.value.status) params.status = queryForm.value.status

    const res = await getLogPage(params)
    const data = res.data || {}
    tableData.value = data.records || data.list || []
    total.value = data.total || 0
  } catch (e) {} finally { loading.value = false }
}

function handleSearch() {
  queryForm.value.pageNum = 1
  loadData()
}

function handleReset() {
  queryForm.value = { pageNum: 1, pageSize: 10, operatorName: '', module: '', status: '' }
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
  } catch (e) {}
}

onMounted(loadData)
</script>

<style scoped>
.card-header { display: flex; justify-content: space-between; align-items: center; font-weight: bold; }
.toolbar { display: flex; gap: 10px; align-items: center; }
.pagination { margin-top: 16px; justify-content: flex-end; display: flex; }
</style>