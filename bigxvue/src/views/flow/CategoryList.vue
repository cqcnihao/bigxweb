<template>
  <el-card shadow="never">
    <template #header>
      <div class="card-header">
        <span>流程分类</span>
        <div class="toolbar">
          <el-input v-model="query.keyword" placeholder="分类名称/编码" clearable style="width: 180px" @keyup.enter="loadData" @clear="loadData" />
          <el-button v-if="authStore.hasPermission('flow:category:create')" type="primary" :icon="Plus" @click="openDialog()">新增</el-button>
        </div>
      </div>
    </template>
    <el-table :data="tableData" v-loading="loading" border stripe>
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="categoryCode" label="编码" width="140" show-overflow-tooltip />
      <el-table-column prop="categoryName" label="名称" width="160" show-overflow-tooltip />
      <el-table-column prop="description" label="描述" min-width="180" show-overflow-tooltip />
      <el-table-column prop="sort" label="排序" width="80" />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">{{ row.status === 1 ? '启用' : '禁用' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="180" fixed="right">
        <template #default="{ row }">
          <el-button v-if="authStore.hasPermission('flow:category:update')" link type="primary" @click="openDialog(row)">编辑</el-button>
          <el-button v-if="authStore.hasPermission('flow:category:update')" link :type="row.status === 1 ? 'warning' : 'success'" @click="toggleStatus(row)">{{ row.status === 1 ? '禁用' : '启用' }}</el-button>
          <el-button v-if="authStore.hasPermission('flow:category:delete')" link type="danger" @click="handleDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
  </el-card>
  <el-dialog v-model="dialogVisible" :title="form.id ? '编辑分类' : '新增分类'" width="500px">
    <el-form :model="form" label-width="90px">
      <el-form-item label="分类编码"><el-input v-model="form.categoryCode" placeholder="唯一编码" /></el-form-item>
      <el-form-item label="分类名称"><el-input v-model="form.categoryName" placeholder="显示名称" /></el-form-item>
      <el-form-item label="描述"><el-input v-model="form.description" type="textarea" :rows="2" /></el-form-item>
      <el-form-item label="排序"><el-input-number v-model="form.sort" :min="0" /></el-form-item>
      <el-form-item label="状态"><el-switch v-model="form._enabled" /></el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="dialogVisible = false">取消</el-button>
      <el-button type="primary" @click="handleSave">确定</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { Plus } from '@element-plus/icons-vue'
import { getCategoryList, createCategory, updateCategory, deleteCategory, updateCategoryStatus } from '@/api/flow'
import { useAuthStore } from '@/stores/auth'
const authStore = useAuthStore()

const loading = ref(false)
const tableData = ref([])
const dialogVisible = ref(false)
const form = ref({})
const query = ref({ keyword: '' })

async function loadData() {
  loading.value = true
  try {
    const res = await getCategoryList()
    let list = res.data || []
    if (query.value.keyword) {
      const k = query.value.keyword.toLowerCase()
      list = list.filter(i => (i.categoryName + i.categoryCode).toLowerCase().includes(k))
    }
    tableData.value = list
  } catch (e) {} finally { loading.value = false }
}

function openDialog(row) {
  form.value = row ? { ...row, _enabled: row.status === 1 } : { categoryCode: '', categoryName: '', description: '', sort: 0, _enabled: true }
  dialogVisible.value = true
}

async function handleSave() {
  const data = { ...form.value, status: form.value._enabled ? 1 : 0 }
  delete data._enabled
  try {
    if (form.value.id) { await updateCategory(form.value.id, data) } else { await createCategory(data) }
    ElMessage.success('保存成功')
    dialogVisible.value = false
    loadData()
  } catch (e) {}
}

async function toggleStatus(row) {
  try { await updateCategoryStatus(row.id, row.status === 1 ? 0 : 1); ElMessage.success('操作成功'); loadData() } catch (e) {}
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm('确定删除该分类？', '提示', { type: 'warning' })
    await deleteCategory(row.id); ElMessage.success('删除成功'); loadData()
  } catch (e) {}
}

onMounted(loadData)
</script>

<style scoped>
.card-header { display: flex; justify-content: space-between; align-items: center; font-weight: bold; }
.toolbar { display: flex; gap: 10px; align-items: center; }
</style>
