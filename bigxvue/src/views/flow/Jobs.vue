<template>
  <el-card shadow="never">
    <template #header>
      <div class="card-header">
        <el-radio-group v-model="type" size="default" @change="loadData">
          <el-radio-button label="waiting">等待作业 ({{ counts.waiting ?? '-' }})</el-radio-button>
          <el-radio-button label="deadletter">死信作业 ({{ counts.deadletter ?? '-' }})</el-radio-button>
          <el-radio-button label="suspended">挂起作业 ({{ counts.suspended ?? '-' }})</el-radio-button>
        </el-radio-group>
        <el-button size="small" :icon="Refresh" @click="loadData">刷新</el-button>
      </div>
    </template>
    <el-alert
      v-if="type === 'deadletter' && tableData.length"
      type="warning" :closable="false" show-icon style="margin-bottom: 12px"
      title="死信作业为重试耗尽后进入的作业，需人工排查后重试或删除" />
    <el-table :data="tableData" v-loading="loading" border stripe>
      <el-table-column prop="id" label="作业ID" width="180" show-overflow-tooltip />
      <el-table-column prop="name" label="名称" min-width="140" show-overflow-tooltip />
      <el-table-column prop="jobType" label="类型" width="110" />
      <el-table-column prop="elementId" label="节点Key" width="130" show-overflow-tooltip />
      <el-table-column prop="retries" label="重试次数" width="90">
        <template #default="{ row }">
          <el-tag :type="row.retries != null && row.retries <= 0 ? 'danger' : 'info'" size="small">{{ row.retries ?? '-' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="processInstanceId" label="流程实例" width="150" show-overflow-tooltip />
      <el-table-column prop="createTime" label="创建时间" width="170" />
      <el-table-column prop="exceptionMessage" label="异常信息" min-width="200" show-overflow-tooltip />
      <el-table-column label="操作" width="160" fixed="right">
        <template #default="{ row }">
          <el-button v-if="type === 'deadletter'" size="small" type="primary" link @click="handleRetry(row)">重试</el-button>
          <el-button v-if="type !== 'waiting'" size="small" type="danger" link @click="handleDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
  </el-card>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { Refresh } from '@element-plus/icons-vue'
import { getJobList, getJobCount, retryJob, deleteJob } from '@/api/flow'

const type = ref('waiting')
const loading = ref(false)
const tableData = ref([])
const counts = ref({})

async function loadData() {
  loading.value = true
  try {
    const [listRes, countRes] = await Promise.all([
      getJobList(type.value),
      getJobCount().catch(() => null)
    ])
    tableData.value = listRes.data || []
    if (countRes) counts.value = countRes.data || {}
  } catch (e) {} finally { loading.value = false }
}

async function handleRetry(row) {
  try {
    await ElMessageBox.confirm('将死信作业移回可执行队列（重试次数重置为 3）？', '重试作业', { type: 'warning' })
    await retryJob(row.id)
    ElMessage.success('已移回可执行队列')
    loadData()
  } catch (e) {}
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm('确定删除该作业？此操作不可恢复。', '删除作业', { type: 'warning' })
    await deleteJob(row.id)
    ElMessage.success('已删除')
    loadData()
  } catch (e) {}
}

onMounted(loadData)
</script>

<style scoped>
.card-header { display: flex; justify-content: space-between; align-items: center; }
</style>
  
