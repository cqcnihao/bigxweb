<template>
  <el-card shadow="never">
    <template #header>
      <div class="card-header">
        <span>流程数据一致性巡检</span>
        <div>
          <el-button v-if="authStore.hasPermission('flow:consistency:check')" type="primary" :loading="checking" @click="handleCheck">执行巡检</el-button>
          <el-button v-if="authStore.hasPermission('flow:consistency:check')" type="danger" :loading="repairing" @click="handleRepair">自动修复</el-button>
        </div>
      </div>
    </template>

    <el-alert v-if="!result" title="巡检对比流程引擎与数据库中的实例/任务状态，发现引擎与业务库不一致的脏数据" type="info" :closable="false" style="margin-bottom: 16px" />

    <template v-if="result">
      <el-row :gutter="12" style="margin-bottom: 16px">
        <el-col :span="8">
          <el-card shadow="never" class="stat-card">
            <div class="stat-label">引擎实例数</div>
            <div class="stat-value">{{ result.engineInstanceCount ?? 0 }}</div>
          </el-card>
        </el-col>
        <el-col :span="8">
          <el-card shadow="never" class="stat-card">
            <div class="stat-label">数据库实例数</div>
            <div class="stat-value">{{ result.databaseInstanceCount ?? 0 }}</div>
          </el-card>
        </el-col>
        <el-col :span="8">
          <el-card shadow="never" class="stat-card">
            <div class="stat-label">不一致项</div>
            <div class="stat-value" :style="{ color: inconsistent ? '#f56c6c' : '#67c23a' }">
              {{ (result.inconsistencies || []).length }}
            </div>
          </el-card>
        </el-col>
      </el-row>

      <el-alert v-if="!inconsistent" title="数据一致性检查通过，引擎与数据库状态一致" type="success" :closable="false" />
      <el-table v-else :data="result.inconsistencies" border size="small">
        <el-table-column prop="type" label="问题类型" width="160" />
        <el-table-column prop="instanceId" label="实例ID" width="160">
          <template #default="{ row }"><span class="mono">{{ row.instanceId || row.instance }}</span></template>
        </el-table-column>
        <el-table-column prop="taskId" label="任务ID" width="160">
          <template #default="{ row }"><span class="mono">{{ row.taskId || '-' }}</span></template>
        </el-table-column>
        <el-table-column prop="description" label="问题描述" min-width="220" show-overflow-tooltip />
        <el-table-column prop="suggestion" label="修复建议" min-width="180" show-overflow-tooltip />
      </el-table>
    </template>
  </el-card>
</template>
<script setup>
import { ref, computed } from 'vue'
import { useAuthStore } from '@/stores/auth'
import { runConsistencyCheck, runConsistencyRepair } from '@/api/flow'

const authStore = useAuthStore()
const checking = ref(false)
const repairing = ref(false)
const result = ref(null)
const inconsistent = computed(() => (result.value?.inconsistencies || []).length > 0)

async function handleCheck() {
  checking.value = true
  try {
    const res = await runConsistencyCheck()
    result.value = res.data || {}
    ElMessage.success(inconsistent.value ? '发现 ' + (result.value?.inconsistencies || []).length + ' 处不一致' : '巡检通过')
  } catch (e) {} finally { checking.value = false }
}
async function handleRepair() {
  try {
    await ElMessageBox.confirm('自动修复将按引擎状态校正业务库数据，确定执行？', '自动修复', { type: 'warning' })
    repairing.value = true
    const res = await runConsistencyRepair()
    ElMessage.success('修复完成：' + JSON.stringify(res.data))
    handleCheck()
  } catch (e) {} finally { repairing.value = false }
}
</script>

<style scoped>
.card-header { display: flex; justify-content: space-between; align-items: center; font-weight: bold; }
.stat-card { text-align: center; }
.stat-label { font-size: 13px; color: #64748b; }
.stat-value { font-size: 24px; font-weight: bold; margin-top: 6px; }
.mono { font-family: 'Consolas', 'Courier New', monospace; font-size: 12px; }
</style>
 
