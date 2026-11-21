<template>
  <el-card shadow="never">
    <template #header>
      <div class="card-header">
        <span>登录日志</span>
        <div class="toolbar">
          <el-input
            v-model="queryForm.username"
            placeholder="账号（模糊）"
            clearable
            style="width: 180px"
            @keyup.enter="handleSearch"
            @clear="handleSearch"
          />
          <el-select
            v-model="queryForm.loginStatus"
            placeholder="全部状态"
            clearable
            style="width: 120px"
            @change="handleSearch"
          >
            <el-option :value="1" label="成功" />
            <el-option :value="0" label="失败" />
            <el-option :value="2" label="退出登录" />
            <el-option :value="3" label="强制退出" />
            <el-option :value="4" label="其他异常" />
          </el-select>
          <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
          <el-button :icon="Refresh" @click="handleReset">重置</el-button>
        </div>
      </div>
    </template>
    <el-table :data="tableData" v-loading="loading" border stripe>
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="username" label="登录账号" width="140" />
      <el-table-column label="结果" width="100">
        <template #default="{ row }">
          <el-tag :type="statusTag(row.loginStatus).type" size="small">
            {{ statusTag(row.loginStatus).label }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="failReason" label="失败原因" min-width="160" show-overflow-tooltip>
        <template #default="{ row }">
          <span v-if="row.failReason">{{ row.failReason }}</span>
          <span v-else style="color: #c0c4cc;">-</span>
        </template>
      </el-table-column>
      <el-table-column prop="loginIp" label="登录 IP" width="140" />
      <el-table-column prop="userAgent" label="User-Agent" min-width="220" show-overflow-tooltip />
      <el-table-column prop="loginTime" label="登录时间" width="180" />
    </el-table>
    <el-pagination
      class="pagination"
      v-model:current-page="queryForm.pageNum"
      v-model:page-size="queryForm.pageSize"
      :total="total"
      layout="total, sizes, prev, pager, next, jumper"
      @size-change="loadData"
      @current-change="loadData"
    />
  </el-card>
</template>
<script setup>
import { ref, onMounted } from 'vue'
import { Search, Refresh } from '@element-plus/icons-vue'
import { getLoginLogPage } from '@/api/loginlog'

const loading = ref(false)
const tableData = ref([])
const total = ref(0)
const queryForm = ref({ pageNum: 1, pageSize: 10, username: '', loginStatus: null })

// 对齐 sys_login_log.login_status 枚举：1-成功 0-失败 2-退出登录 3-强制退出 4-其他异常
const STATUS_MAP = {
  1: { label: '成功', type: 'success' },
  0: { label: '失败', type: 'danger' },
  2: { label: '退出登录', type: 'info' },
  3: { label: '强制退出', type: 'warning' },
  4: { label: '其他异常', type: 'warning' }
}

function statusTag(status) {
  return STATUS_MAP[status] || { label: '未知(' + status + ')', type: 'info' }
}

async function loadData() {
  loading.value = true
  try {
    const params = { current: queryForm.value.pageNum, size: queryForm.value.pageSize }
    if (queryForm.value.username) params.username = queryForm.value.username
    if (queryForm.value.loginStatus !== null && queryForm.value.loginStatus !== '') {
      params.loginStatus = queryForm.value.loginStatus
    }
    const res = await getLoginLogPage(params)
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
  queryForm.value = { pageNum: 1, pageSize: 10, username: '', loginStatus: null }
  loadData()
}

onMounted(loadData)
</script>

<style scoped>
.card-header { display: flex; justify-content: space-between; align-items: center; font-weight: bold; }
.toolbar { display: flex; gap: 10px; align-items: center; }
.pagination { margin-top: 16px; justify-content: flex-end; display: flex; }
</style>