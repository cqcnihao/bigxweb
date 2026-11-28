<template>
  <div v-loading="loading">
    <el-row :gutter="12">
      <el-col :span="4" v-for="card in cards" :key="card.label">
        <el-card shadow="never" class="stat-card">
          <div class="stat-label">{{ card.label }}</div>
          <div class="stat-value" :style="{ color: card.color }">{{ card.value }}</div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="12" style="margin-top: 12px">
      <el-col :span="14">
        <el-card shadow="never">
          <template #header>
            <div class="card-header">
              <span>近 {{ days }} 天流程/任务趋势（蓝=发起实例，绿=完成任务）</span>
              <el-select v-model="days" style="width: 120px" @change="loadData">
                <el-option v-for="d in [7, 14, 30]" :key="d" :label="'近 ' + d + ' 天'" :value="d" />
              </el-select>
            </div>
          </template>
          <svg viewBox="0 0 660 232" style="width: 100%" v-if="days7.length">
            <line v-for="r in [0.5, 1]" :key="r" x1="40" :x2="630" :y1="210 - r * 170" :y2="210 - r * 170" stroke="#e2e8f0" />
            <g v-for="(d, i) in days7" :key="i">
              <rect :x="barX(i)" :y="210 - (d.count / maxCount) * 170" :width="barW / 2" :height="(d.count / maxCount) * 170" fill="#409eff" />
              <rect v-if="taskAt(i)" :x="barX(i) + barW / 2 + 2" :y="210 - (taskAt(i).count / maxCount) * 170" :width="barW / 2" :height="(taskAt(i).count / maxCount) * 170" fill="#67c23a" />
              <text :x="barX(i) + barW / 2" y="226" text-anchor="middle" font-size="9" fill="#64748b">{{ d.date?.slice(5) }}</text>
            </g>
          </svg>
          <el-empty v-else description="暂无趋势数据" :image-size="60" />
        </el-card>
      </el-col>
      <el-col :span="10">
        <el-card shadow="never">
          <template #header><span>分类分布</span></template>
          <div class="cat-list">
            <div v-for="c in stats.categoryStats || []" :key="c.category" class="cat-row">
              <span class="cat-name">{{ c.categoryName || c.category }}</span>
              <el-progress :percentage="catPercent(c.count)" :stroke-width="14" style="flex: 1" />
              <b style="min-width: 46px; text-align: right">{{ c.count }}</b>
            </div>
            <el-empty v-if="!(stats.categoryStats || []).length" description="暂无数据" :image-size="60" />
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="12" style="margin-top: 12px">
      <el-col :span="12">
        <el-card shadow="never">
          <template #header><span>热门流程 TOP</span></template>
          <el-table :data="stats.hotProcesses || []" size="small" border max-height="280">
            <el-table-column type="index" label="#" width="50" />
            <el-table-column prop="flowName" label="流程" min-width="150" />
            <el-table-column prop="category" label="分类" width="100" />
            <el-table-column prop="instanceCount" label="实例数" width="90" />
          </el-table>
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card shadow="never">
          <template #header><span>人员工作量</span></template>
          <el-table :data="stats.assigneeWorkloads || []" size="small" border max-height="280">
            <el-table-column prop="assigneeName" label="人员" width="110" />
            <el-table-column prop="pendingCount" label="待办" width="80" />
            <el-table-column prop="completedCount" label="已办" width="80" />
            <el-table-column label="平均耗时" width="110">
              <template #default="{ row }">{{ fmtDuration(row.avgDuration) }}</template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>
    </el-row>

    <el-card shadow="never" style="margin-top: 12px">
      <template #header>
        <div class="card-header">
          <span>超时任务（{{ timeoutTasks.length }}）</span>
          <el-button size="small" :icon="Refresh" @click="loadTimeout">刷新</el-button>
        </div>
      </template>
      <el-table :data="timeoutTasks" size="small" border max-height="320">
        <el-table-column prop="taskName" label="任务" min-width="140" />
        <el-table-column prop="assigneeName" label="办理人" width="110" />
        <el-table-column prop="flowInstanceId" label="流程实例" width="150" />
        <el-table-column prop="startTime" label="开始时间" width="170" />
      </el-table>
    </el-card>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { Refresh } from '@element-plus/icons-vue'
import { getStatisticsFull, getTimeoutTasks } from '@/api/flow'

const loading = ref(false)
const days = ref(7)
const stats = ref({})
const timeoutTasks = ref([])

const cards = computed(() => [
  { label: '累计实例', value: stats.value.totalInstances ?? 0, color: '#409eff' },
  { label: '运行中', value: stats.value.runningInstances ?? 0, color: '#67c23a' },
  { label: '待办任务', value: stats.value.pendingTasks ?? 0, color: '#e6a23c' },
  { label: '超时任务', value: stats.value.timeoutTasks ?? 0, color: '#f56c6c' },
  { label: '已完成实例', value: stats.value.completedInstances ?? 0, color: '#909399' },
  { label: '已发布定义', value: stats.value.publishedDefinitions ?? 0, color: '#409eff' }
])

const days7 = computed(() => stats.value.dailyInstanceStats || [])
const taskMap = computed(() => {
  const m = {}
  for (const d of stats.value.dailyTaskStats || []) m[d.date] = d.count
  return m
})
const taskAt = i => {
  const d = days7.value[i]
  return d && taskMap.value[d.date] != null ? { count: taskMap.value[d.date] } : null
}
const maxCount = computed(() => Math.max(...days7.value.map(d => d.count), 1))
const barW = computed(() => Math.min(34, 590 / Math.max(days7.value.length, 1) - 4))
const barX = i => 40 + i * (590 / Math.max(days7.value.length, 1))

function catPercent(count) {
  const total = (stats.value.categoryStats || []).reduce((s, c) => s + (c.count || 0), 0)
  return total ? Math.round((count / total) * 100) : 0
}
function fmtDuration(ms) {
  if (ms == null) return '-'
  if (ms < 1000) return ms + 'ms'
  if (ms < 60000) return (ms / 1000).toFixed(1) + 's'
  return (ms / 3600000).toFixed(1) + 'h'
}

async function loadData() {
  loading.value = true
  try {
    const res = await getStatisticsFull({ days: days.value })
    stats.value = res.data || {}
  } catch (e) {} finally { loading.value = false }
}
async function loadTimeout() {
  try {
    const res = await getTimeoutTasks()
    timeoutTasks.value = res.data || []
  } catch (e) {}
}

onMounted(() => { loadData(); loadTimeout() })
</script>

<style scoped>
.stat-card { text-align: center; }
.stat-label { font-size: 13px; color: #64748b; }
.stat-value { font-size: 26px; font-weight: bold; margin-top: 6px; }
.card-header { display: flex; justify-content: space-between; align-items: center; font-weight: bold; }
.cat-list { display: flex; flex-direction: column; gap: 10px; }
.cat-row { display: flex; align-items: center; gap: 10px; }
.cat-name { min-width: 90px; font-size: 13px; }
</style>
