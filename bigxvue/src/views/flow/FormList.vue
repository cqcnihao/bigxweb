<template>
  <el-card shadow="never">
    <template #header>
      <div class="card-header">
        <span>表单定义</span>
        <div class="toolbar">
          <el-input v-model="query.formName" placeholder="表单名称" clearable style="width: 180px" @keyup.enter="handleSearch" @clear="handleSearch" />
          <el-button v-if="authStore.hasPermission('flow:form:create')" type="primary" :icon="Plus" @click="openDialog()">新增</el-button>
        </div>
      </div>
    </template>
    <el-table :data="tableData" v-loading="loading" border stripe>
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="formCode" label="表单编码" width="140" show-overflow-tooltip />
      <el-table-column prop="formName" label="表单名称" width="160" show-overflow-tooltip />
      <el-table-column prop="description" label="描述" min-width="180" show-overflow-tooltip />
      <el-table-column prop="version" label="版本" width="80" />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">{{ row.status === 1 ? '已发布' : '草稿' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createByName" label="创建人" width="100" />
      <el-table-column prop="createTime" label="创建时间" width="170" />
      <el-table-column label="操作" width="220" fixed="right">
        <template #default="{ row }">
          <el-button v-if="authStore.hasPermission('flow:form:update')" link type="primary" @click="openDialog(row)">编辑</el-button>
          <el-button v-if="authStore.hasPermission('flow:form:publish')" link type="success" :disabled="row.status === 1" @click="handlePublish(row)">发布</el-button>
          <el-button v-if="authStore.hasPermission('flow:form:delete')" link type="danger" @click="handleDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-pagination class="pagination" v-model:current-page="query.current" v-model:page-size="query.size" :total="total" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next, jumper" @size-change="loadData" @current-change="loadData" />
  </el-card>
  <el-dialog v-model="dialogVisible" :title="form.id ? '编辑表单' : '新增表单'" width="650px">
    <el-form :model="form" label-width="100px">
      <el-form-item label="表单编码"><el-input v-model="form.formCode" placeholder="唯一编码" /></el-form-item>
      <el-form-item label="表单名称"><el-input v-model="form.formName" /></el-form-item>
      <el-form-item label="描述"><el-input v-model="form.description" type="textarea" :rows="2" /></el-form-item>
      <el-form-item label="表单Schema"><el-input v-model="form.formSchema" type="textarea" :rows="8" placeholder="JSON Schema 定义" /></el-form-item>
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
import { getFormPage, createForm, updateForm, publishForm, deleteForm } from '@/api/flow'
import { useAuthStore } from '@/stores/auth'
const authStore = useAuthStore()

const loading = ref(false)
const tableData = ref([])
const total = ref(0)
const dialogVisible = ref(false)
const form = ref({})
const query = ref({ current: 1, size: 10, formName: '' })

async function loadData() {
  loading.value = true
  try {
    const params = { current: query.value.current, size: query.value.size }
    if (query.value.formName) params.formName = query.value.formName
    const res = await getFormPage(params)
    const data = res.data || {}
    tableData.value = data.records || data.list || []
    total.value = data.total || 0
  } catch (e) {} finally { loading.value = false }
}

function handleSearch() { query.value.current = 1; loadData() }

function openDialog(row) {
  form.value = row ? { ...row } : { formCode: '', formName: '', description: '', formSchema: '' }
  dialogVisible.value = true
}

async function handleSave() {
  try {
    if (form.value.id) { await updateForm(form.value.id, form.value) } else { await createForm(form.value) }
    ElMessage.success('保存成功'); dialogVisible.value = false; loadData()
  } catch (e) {}
}

async function handlePublish(row) {
  try { await ElMessageBox.confirm('确定发布该表单？', '提示', { type: 'warning' }); await publishForm(row.id); ElMessage.success('发布成功'); loadData() } catch (e) {}
}

async function handleDelete(row) {
  try { await ElMessageBox.confirm('确定删除该表单？', '提示', { type: 'warning' }); await deleteForm(row.id); ElMessage.success('删除成功'); loadData() } catch (e) {}
}

onMounted(loadData)
</script>

<style scoped>
.card-header { display: flex; justify-content: space-between; align-items: center; font-weight: bold; }
.toolbar { display: flex; gap: 10px; align-items: center; }
.pagination { margin-top: 16px; justify-content: flex-end; display: flex; }
</style>