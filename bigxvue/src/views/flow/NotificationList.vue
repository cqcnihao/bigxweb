<template>
  <el-card shadow="never">
    <template #header>
      <div class="card-header">
        <span>通知中心（未读 {{ unread }}）</span>
        <div>
          <el-button size="small" type="primary" :icon="Refresh" @click="loadAll">刷新</el-button>
          <el-button size="small" :icon="Checked" v-if="authStore.hasPermission('flow:notification:manage')" @click="handleReadAll">全部已读</el-button>
        </div>
      </div>
    </template>
    <el-form :inline="true">
      <el-form-item label="类型">
        <el-select v-model="queryForm.type" placeholder="全部" clearable style="width: 160px" @change="resetAndLoad">
          <el-option label="超时提醒" value="timeout" />
          <el-option label="催办" value="urge" />
          <el-option label="抄送" value="cc" />
          <el-option label="审批" value="approval" />
          <el-option label="SLA" value="sla" />
          <el-option label="系统" value="system" />
        </el-select>
      </el-form-item>
    </el-form>
    <el-table :data="tableData" v-loading="loading" border stripe>
      <el-table-column label="状态" width="80">
        <template #default="{ row }">
          <el-tag v-if="row.readStatus === 0" type="danger" size="small">未读</el-tag>
          <el-tag v-else type="info" size="small">已读</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="title" label="标题" min-width="150" show-overflow-tooltip />
      <el-table-column prop="content" label="内容" min-width="220" show-overflow-tooltip />
      <el-table-column prop="type" label="类型" width="90" />
      <el-table-column prop="sendTime" label="发送时间" width="170" />
      <el-table-column label="操作" width="150" fixed="right">
        <template #default="{ row }">
          <el-button v-if="row.readStatus === 0 && authStore.hasPermission('flow:notification:manage')" size="small" link type="primary" @click="handleRead(row)">标记已读</el-button>
          <el-button size="small" link type="danger" v-if="authStore.hasPermission('flow:notification:manage')" @click="handleDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-pagination
      class="pagination"
      v-model:current-page="queryForm.current"
      v-model:page-size="queryForm.size"
      :total="total"
      layout="total, sizes, prev, pager, next, jumper"
      @size-change="loadData"
      @current-change="loadData"
    />
  </el-card>
</template>
<script setup>
import { ref, onMounted, onUnmounted } from 'vue'
import { Refresh, Checked } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import { connectFlowSse } from '@/utils/flowSse'
import {
  getNotificationPage, getUnreadCount, readNotification, readAllNotifications, deleteNotification
} from '@/api/flow'

const authStore = useAuthStore()
const loading = ref(false)
const tableData = ref([])
const total = ref(0)
const unread = ref(0)
const queryForm = ref({ current: 1, size: 10, type: '' })
let sse = null

const uid = () => authStore.userInfo?.userId

async function loadData() {
  loading.value = true
  try {
    const res = await getNotificationPage({
      userId: uid(), current: queryForm.value.current, size: queryForm.value.size, type: queryForm.value.type || undefined
    })
    const data = res.data || {}
    tableData.value = data.records || data.list || []
    total.value = data.total || 0
  } catch (e) {} finally { loading.value = false }
}
async function loadUnread() {
  try {
    const res = await getUnreadCount(uid())
    unread.value = res.data?.unread ?? 0
  } catch (e) {}
}
function loadAll() { loadData(); loadUnread() }
function resetAndLoad() { queryForm.value.current = 1; loadData() }

async function handleRead(row) {
  try { await readNotification(row.id, uid()); row.readStatus = 1; loadUnread() } catch (e) {}
}
async function handleReadAll() {
  try { await readAllNotifications(uid()); ElMessage.success('已全部标记为已读'); loadAll() } catch (e) {}
}
async function handleDelete(row) {
  try { await deleteNotification(row.id, uid()); ElMessage.success('已删除'); loadAll() } catch (e) {}
}

onMounted(() => {
  loadAll()
  // SSE 实时推送：新通知立即刷新
  sse = connectFlowSse(uid(), { onNotification: () => loadAll() })
})
onUnmounted(() => { sse?.close() })
</script>

<style scoped>
.card-header { display: flex; justify-content: space-between; align-items: center; font-weight: bold; }
.pagination { margin-top: 16px; justify-content: flex-end; display: flex; }
</style>

