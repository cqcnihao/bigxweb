<template>
  <el-card shadow="never">
    <template #header>
      <div class="card-header">
        <span>流程版本管理</span>
        <el-select v-model="selectedDef" placeholder="选择流程定义" filterable style="width: 320px" @change="loadVersions">
          <el-option v-for="d in definitions" :key="d.id" :label="(d.name || d.flowName) + '（' + (d.key || d.flowCode) + '）'" :value="d.id" />
        </el-select>
      </div>
    </template>
    <el-table :data="versions" v-loading="loading" border stripe>
      <el-table-column prop="versionNo" label="版本号" width="90">
        <template #default="{ row }">V{{ row.versionNo }}</template>
      </el-table-column>
      <el-table-column prop="description" label="版本说明" min-width="180" show-overflow-tooltip />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag v-if="row.active" type="success">当前版本</el-tag>
          <el-tag v-else type="info">历史版本</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="processDefinitionId" label="引擎定义ID" width="220">
        <template #default="{ row }"><span class="mono">{{ row.processDefinitionId }}</span></template>
      </el-table-column>
      <el-table-column prop="publishByName" label="发布人" width="100" />
      <el-table-column prop="publishTime" label="发布时间" width="170" />
      <el-table-column label="操作" width="220" fixed="right">
        <template #default="{ row }">
          <el-button v-if="authStore.hasPermission('flow:version:rollback') && !row.active" size="small" type="warning" link @click="handleRollback(row)">回滚到此版本</el-button>
          <el-button size="small" type="primary" link @click="toggleCompare(row)">差异对比</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-empty v-if="!loading && !versions.length" description="请先在上方选择流程定义" />
    <el-dialog v-model="compareVisible" title="版本差异对比" width="860px" top="5vh" destroy-on-close>
      <div style="margin-bottom: 8px; color: #64748b; font-size: 13px">对比：V{{ compareFrom?.versionNo }} 与 V{{ compareTo?.versionNo }}</div>
      <el-input v-model="diffText" type="textarea" :rows="20" readonly class="diff-view" />
    </el-dialog>
  </el-card>
</template>
<script setup>
import { ref, onMounted } from 'vue'
import { useAuthStore } from '@/stores/auth'
import { getDefPage, getVersionList, rollbackVersion, compareVersions } from '@/api/flow'

const authStore = useAuthStore()
const loading = ref(false)
const definitions = ref([])
const selectedDef = ref(null)
const versions = ref([])
const compareVisible = ref(false)
const compareFrom = ref(null)
const compareTo = ref(null)
const diffText = ref('')

async function loadDefinitions() {
  try {
    const res = await getDefPage({ current: 1, size: 200 })
    definitions.value = res.data?.records || []
    if (definitions.value.length) {
      selectedDef.value = definitions.value[0].id
      loadVersions()
    }
  } catch (e) {}
}

async function loadVersions() {
  if (!selectedDef.value) return
  loading.value = true
  try {
    const res = await getVersionList(selectedDef.value)
    versions.value = res.data || []
  } catch (e) {} finally { loading.value = false }
}

async function handleRollback(row) {
  try {
    await ElMessageBox.confirm('确定回滚到 V' + row.versionNo + '？当前版本将被替换（运行中实例建议先走迁移）。', '版本回滚', { type: 'warning' })
    await rollbackVersion(row.id, { operateBy: authStore.userInfo?.userId, operateByName: authStore.nickname })
    ElMessage.success('已回滚到 V' + row.versionNo)
    loadVersions()
  } catch (e) {}
}

async function toggleCompare(row) {
  if (!compareTo.value || compareTo.value.id === row.id) {
    compareTo.value = row
    ElMessage.info('已选择 V' + row.versionNo + '，请再点击另一版本进行对比')
    return
  }
  compareFrom.value = compareTo.value
  compareTo.value = row
  compareVisible.value = true
  diffText.value = '对比中...'
  try {
    const res = await compareVersions(compareFrom.value.id, row.id)
    diffText.value = res.data || '(无差异)'
  } catch (e) {
    diffText.value = ''
  } finally {
    compareTo.value = null
  }
}

onMounted(loadDefinitions)
</script>

<style scoped>
.card-header { display: flex; justify-content: space-between; align-items: center; font-weight: bold; }
.mono { font-family: 'Consolas', 'Courier New', monospace; font-size: 12px; }
.diff-view :deep(textarea) { font-family: 'Consolas', monospace; font-size: 12px; }
</style>

