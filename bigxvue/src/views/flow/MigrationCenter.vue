<template>
  <el-card shadow="never">
    <template #header><span>流程迁移与归档中心</span></template>
    <el-tabs v-model="activeTab">
      <!-- 定义导出/导入 -->
      <el-tab-pane label="定义导出/导入" name="export">
        <el-row :gutter="16">
          <el-col :span="12">
            <div class="pane-title">导出流程定义（JSON）</div>
            <el-table :data="definitions" border size="small" max-height="360" @selection-change="rows => exportSelection = rows">
              <el-table-column type="selection" width="40" />
              <el-table-column prop="name" label="流程名称" min-width="150">
                <template #default="{ row }">{{ row.name || row.flowName }}</template>
              </el-table-column>
              <el-table-column label="KEY" width="150">
                <template #default="{ row }"><span class="mono">{{ row.key || row.flowCode }}</span></template>
              </el-table-column>
            </el-table>
            <el-button type="primary" style="margin-top: 10px" :disabled="!exportSelection.length" v-if="authStore.hasPermission('flow:migration:manage')" @click="handleExport">导出选中（{{ exportSelection.length }}）</el-button>
          </el-col>
          <el-col :span="12">
            <div class="pane-title">导入流程定义</div>
            <el-input v-model="importJson" type="textarea" :rows="14" placeholder="粘贴导出的 JSON 内容" />
            <el-button type="success" style="margin-top: 10px" :loading="importing" v-if="authStore.hasPermission('flow:migration:manage')" @click="handleImport">导入</el-button>
          </el-col>
        </el-row>
      </el-tab-pane>
      <!-- 实例迁移 -->
      <el-tab-pane label="实例迁移" name="migrate">
        <el-form :inline="true">
          <el-form-item label="源流程定义">
            <el-select v-model="migrateForm.sourceDefinitionId" filterable style="width: 260px">
              <el-option v-for="d in definitions" :key="d.id" :label="d.name || d.flowName" :value="d.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="目标流程定义">
            <el-select v-model="migrateForm.targetDefinitionId" filterable style="width: 260px">
              <el-option v-for="d in definitions" :key="d.id" :label="d.name || d.flowName" :value="d.id" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button @click="handleCheckCompat" :loading="compatLoading">兼容性检查</el-button>
            <el-button type="primary" v-if="authStore.hasPermission('flow:migration:manage')" @click="handleMigrate" :loading="migrating" :disabled="compatOk !== true">执行迁移</el-button>
          </el-form-item>
        </el-form>
        <el-alert v-if="compatResult" :type="compatOk ? 'success' : 'error'" :closable="false" class="compat-alert"
          :title="compatOk ? '兼容性检查通过，可执行迁移' : '兼容性检查未通过'" :description="compatText" />
      </el-tab-pane>
      <!-- 归档管理 -->
      <el-tab-pane label="归档管理" name="archive">
        <div class="archive-bar">
          <el-input-number v-model="archiveDays" :min="1" :max="3650" />
          <span style="margin: 0 10px">天前的已完成实例</span>
          <el-button v-if="authStore.hasPermission('flow:migration:manage')" type="warning" @click="handleArchive">执行归档</el-button>
          <el-button :icon="Refresh" @click="loadArchive">刷新</el-button>
          <span v-if="archiveStats" style="margin-left: 20px; color: #64748b">
            归档实例 {{ archiveStats.archivedInstances ?? 0 }} 个，归档任务 {{ archiveStats.archivedTasks ?? 0 }} 条
          </span>
        </div>
        <el-table :data="archived" v-loading="archiveLoading" border size="small" max-height="360">
          <el-table-column prop="id" label="归档ID" width="80" />
          <el-table-column prop="instanceId" label="原实例ID" width="150">
            <template #default="{ row }"><span class="mono">{{ row.instanceId }}</span></template>
          </el-table-column>
          <el-table-column prop="definitionName" label="流程名称" min-width="140" />
          <el-table-column prop="status" label="最终状态" width="90" />
          <el-table-column prop="startTime" label="发起时间" width="170" />
          <el-table-column prop="endTime" label="结束时间" width="170" />
          <el-table-column prop="archiveTime" label="归档时间" width="170" />
          <el-table-column label="操作" width="90" fixed="right">
            <template #default="{ row }">
              <el-button v-if="authStore.hasPermission('flow:migration:restore')" size="small" link type="primary" @click="handleRestore(row)">恢复</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <!-- 批量分类 -->
      <el-tab-pane label="批量分类" name="category">
        <el-table :data="definitions" border size="small" max-height="360" @selection-change="rows => catSelection = rows">
          <el-table-column type="selection" width="40" />
          <el-table-column prop="name" label="流程名称" min-width="160">
            <template #default="{ row }">{{ row.name || row.flowName }}</template>
          </el-table-column>
          <el-table-column prop="category" label="当前分类" width="140" />
        </el-table>
        <div style="margin-top: 10px">
          <el-input v-model="newCategory" placeholder="新分类名称" style="width: 220px; margin-right: 10px" />
          <el-button type="primary" :disabled="!catSelection.length || !newCategory" v-if="authStore.hasPermission('flow:migration:manage')" @click="handleBatchCategory">更新分类（{{ catSelection.length }}）</el-button>
        </div>
      </el-tab-pane>
    </el-tabs>
  </el-card>
</template>
<script setup>
import { ref, onMounted } from 'vue'
import { Refresh } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import {
  getDefPage, exportDefinitions, importDefinitions, migrateInstances, checkCompatibility,
  batchUpdateCategory, archiveInstances, getArchivedPage, restoreInstance, getArchiveStats
} from '@/api/flow'

const authStore = useAuthStore()
const activeTab = ref('export')
const definitions = ref([])

// 导出/导入
const exportSelection = ref([])
const importJson = ref('')
const importing = ref(false)

// 迁移
const migrateForm = ref({ sourceDefinitionId: null, targetDefinitionId: null })
const compatLoading = ref(false)
const migrating = ref(false)
const compatResult = ref(null)
const compatOk = ref(false)
const compatText = ref('')

// 归档
const archiveDays = ref(30)
const archived = ref([])
const archiveLoading = ref(false)
const archiveStats = ref(null)

// 分类
const catSelection = ref([])
const newCategory = ref('')

async function loadDefinitions() {
  try {
    const res = await getDefPage({ current: 1, size: 200 })
    definitions.value = res.data?.records || []
  } catch (e) {}
}

async function handleExport() {
  try {
    const res = await exportDefinitions(exportSelection.value.map(d => d.id))
    const blob = new Blob([JSON.stringify(res.data, null, 2)], { type: 'application/json' })
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = 'flow-definitions-export.json'
    a.click()
    URL.revokeObjectURL(url)
    ElMessage.success('已导出 ' + exportSelection.value.length + ' 个定义')
  } catch (e) {}
}

async function handleImport() {
  if (!importJson.value.trim()) { ElMessage.warning('请粘贴 JSON 内容'); return }
  importing.value = true
  try {
    const res = await importDefinitions(importJson.value)
    ElMessage.success('导入完成：' + JSON.stringify(res.data))
    loadDefinitions()
  } catch (e) {} finally { importing.value = false }
}

async function handleCheckCompat() {
  const f = migrateForm.value
  if (!f.sourceDefinitionId || !f.targetDefinitionId) { ElMessage.warning('请选择源与目标流程定义'); return }
  compatLoading.value = true
  try {
    const res = await checkCompatibility({
      sourceDefinitionId: f.sourceDefinitionId, targetDefinitionId: f.targetDefinitionId
    })
    compatResult.value = res.data || {}
    compatOk.value = !!compatResult.value.compatible
    compatText.value = compatOk.value
      ? '未映射节点：' + (compatResult.value.unmappedNodes || []).join('、') || '无'
      : (compatResult.value.issues || []).map(i => i.message || i).join('\n') || '存在不兼容节点'
  } catch (e) {
    compatResult.value = null
  } finally { compatLoading.value = false }
}

async function handleMigrate() {
  const f = migrateForm.value
  try {
    await ElMessageBox.confirm('确定执行实例迁移？迁移后实例按新流程定义继续流转。', '迁移', { type: 'warning' })
    migrating.value = true
    const res = await migrateInstances({
      sourceDefinitionId: f.sourceDefinitionId, targetDefinitionId: f.targetDefinitionId,
      operateBy: authStore.userInfo?.userId
    })
    ElMessage.success('迁移完成：' + JSON.stringify(res.data))
  } catch (e) {} finally { migrating.value = false }
}

async function loadArchive() {
  archiveLoading.value = true
  try {
    const res = await getArchivedPage({ current: 1, size: 50 })
    const data = res.data || {}
    archived.value = data.records || data.list || []
    const s = await getArchiveStats()
    archiveStats.value = s.data || {}
  } catch (e) {} finally { archiveLoading.value = false }
}

async function handleArchive() {
  try {
    await ElMessageBox.confirm('确定归档 ' + archiveDays.value + ' 天前的已完成实例？', '归档', { type: 'warning' })
    const res = await archiveInstances(archiveDays.value)
    ElMessage.success('归档完成：' + JSON.stringify(res.data))
    loadArchive()
  } catch (e) {}
}
async function handleRestore(row) {
  try {
    await ElMessageBox.confirm('确定恢复该归档实例到运行库？', '恢复', { type: 'warning' })
    await restoreInstance(row.id)
    ElMessage.success('已恢复')
    loadArchive()
  } catch (e) {}
}

async function handleBatchCategory() {
  try {
    const res = await batchUpdateCategory(catSelection.value.map(d => d.id), newCategory.value)
    ElMessage.success('分类更新完成：' + (res.data?.updatedCount ?? res.data ?? catSelection.value.length) + ' 个')
    loadDefinitions()
  } catch (e) {}
}

onMounted(() => { loadDefinitions(); loadArchive() })
</script>

<style scoped>
.pane-title { font-weight: bold; margin-bottom: 10px; color: #334155; }
.archive-bar { display: flex; align-items: center; margin-bottom: 12px; }
.compat-alert { margin-top: 10px; }
.mono { font-family: 'Consolas', 'Courier New', monospace; font-size: 12px; }
</style>
  
