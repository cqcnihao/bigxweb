<template>
  <el-card shadow="never">
    <div class="header-actions" style="display: flex; align-items: center; gap: 8px; margin-bottom: 12px;">
      <span style="font-size: 16px; font-weight: 600;">在线管理</span>
      <el-button type="primary" :icon="Refresh" @click="loadData">刷新</el-button>
    </div>

    <el-form inline style="margin-bottom: 12px;">
      <el-form-item>
        <el-input v-model="keyword" placeholder="用户名/昵称" clearable style="width: 220px" @keyup.enter="loadData" @clear="loadData" />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" :icon="Search" @click="loadData">查询</el-button>
      </el-form-item>
    </el-form>

    <el-table :data="rows" v-loading="loading" border stripe>
      <el-table-column prop="userId" label="用户ID" width="100" />
      <el-table-column prop="username" label="用户名" min-width="120" />
      <el-table-column prop="nickname" label="昵称" min-width="120" />
      <el-table-column prop="device" label="登录设备" width="140" />
      <el-table-column label="剩余有效期" width="140">
        <template #default="{ row }">
          <el-tag v-if="row.tokenTimeout === -1" type="warning" size="small">永不过期</el-tag>
          <span v-else>{{ formatTimeout(row.tokenTimeout) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="140" fixed="right">
        <template #default="{ row }">
          <el-button v-if="authStore.hasPermission('auth:kickout')" size="small" type="danger" link :icon="SwitchButton" @click="handleKickout(row)">踢下线</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination
      v-model:current-page="current"
      v-model:page-size="size"
      :total="total"
      :page-sizes="[10, 20, 50]"
      layout="total, sizes, prev, pager, next, jumper"
      style="margin-top: 12px; justify-content: flex-end;"
      @size-change="loadData"
      @current-change="loadData"
    />
  </el-card>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh, SwitchButton } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import { getOnlineList, kickoutOnlineUser } from '@/api/online'

const authStore = useAuthStore()
const loading = ref(false)
const rows = ref([])
const current = ref(1)
const size = ref(10)
const total = ref(0)
const keyword = ref('')

async function loadData() {
  loading.value = true
  try {
    const res = await getOnlineList({ current: current.value, size: size.value, keyword: keyword.value || undefined })
    rows.value = res.data.records || []
    total.value = res.data.total || 0
  } catch (e) {
  } finally {
    loading.value = false
  }
}

function formatTimeout(seconds) {
  if (seconds <= 0) return '已过期'
  const h = Math.floor(seconds / 3600)
  const m = Math.floor((seconds % 3600) / 60)
  return h > 0 ? `${h}小时${m}分` : `${m}分${seconds % 60}秒`
}

async function handleKickout(row) {
  try {
    await ElMessageBox.confirm(`确定将 ${row.username || row.userId} 踢下线吗？该会话将立即失效。`, '踢人下线', {
      confirmButtonText: '确定', cancelButtonText: '取消', type: 'warning'
    })
    await kickoutOnlineUser(row.userId)
    ElMessage.success('已踢下线')
    loadData()
  } catch (e) {}
}

onMounted(loadData)
</script>
