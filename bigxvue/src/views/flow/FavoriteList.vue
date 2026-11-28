<template>
  <el-card shadow="never">
    <template #header>
      <div class="card-header">
        <span>我的流程收藏</span>
        <el-select v-model="addDefId" placeholder="添加收藏：选择流程定义" filterable size="small" style="width: 300px" @change="handleAdd">
          <el-option v-for="d in definitions" :key="d.id" :label="d.name || d.flowName" :value="d.id" />
        </el-select>
      </div>
    </template>
    <el-table :data="favorites" v-loading="loading" border stripe>
      <el-table-column prop="flowDefinitionId" label="ID" width="70" />
      <el-table-column prop="flowName" label="流程名称" min-width="180">
        <template #default="{ row }">{{ row.flowName || row.name }}</template>
      </el-table-column>
      <el-table-column prop="flowCode" label="KEY" width="160">
        <template #default="{ row }"><span class="mono">{{ row.flowCode || row.key }}</span></template>
      </el-table-column>
      <el-table-column prop="category" label="分类" width="120" />
      <el-table-column prop="favoriteTime" label="收藏时间" width="170" />
      <el-table-column label="操作" width="160" fixed="right">
        <template #default="{ row }">
          <el-button size="small" type="primary" link @click="goStart(row)">去发起</el-button>
          <el-button size="small" type="danger" link @click="handleRemove(row)">取消收藏</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-empty v-if="!loading && !favorites.length" description="暂无收藏，可从右上角添加" />

    <el-divider content-position="left">大家都在用（推荐）</el-divider>
    <el-table :data="recommends" border size="small">
      <el-table-column prop="flowName" label="流程" min-width="160" />
      <el-table-column prop="favoriteCount" label="收藏人数" width="100" />
      <el-table-column label="操作" width="120">
        <template #default="{ row }">
          <el-button size="small" link type="primary" @click="quickAdd(row)">收藏</el-button>
        </template>
      </el-table-column>
    </el-table>
  </el-card>
</template>
<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { getDefPage, addFavorite, removeFavorite, getMyFavorites, getRecommendFavorites } from '@/api/flow'

const router = useRouter()
const loading = ref(false)
const favorites = ref([])
const recommends = ref([])
const definitions = ref([])
const addDefId = ref(null)

async function loadData() {
  loading.value = true
  try {
    const res = await getMyFavorites()
    favorites.value = res.data || []
    const r = await getRecommendFavorites(5)
    recommends.value = r.data || []
  } catch (e) {} finally { loading.value = false }
}

async function loadDefinitions() {
  try {
    const res = await getDefPage({ current: 1, size: 200 })
    definitions.value = res.data?.records || []
  } catch (e) {}
}

async function handleAdd(defId) {
  if (!defId) return
  try {
    await addFavorite(defId)
    ElMessage.success('已收藏')
    addDefId.value = null
    loadData()
  } catch (e) {}
}
async function quickAdd(row) {
  try {
    await addFavorite(row.flowDefinitionId || row.id)
    ElMessage.success('已收藏')
    loadData()
  } catch (e) {}
}
async function handleRemove(row) {
  try {
    await removeFavorite(row.flowDefinitionId)
    ElMessage.success('已取消收藏')
    loadData()
  } catch (e) {}
}
function goStart(_row) {
  router.push({ path: '/flow/instances' })
}

onMounted(() => { loadData(); loadDefinitions() })
</script>

<style scoped>
.card-header { display: flex; justify-content: space-between; align-items: center; font-weight: bold; }
.mono { font-family: 'Consolas', 'Courier New', monospace; font-size: 12px; }
</style>
  
