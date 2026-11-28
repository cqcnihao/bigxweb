<template>
  <el-card shadow="never">
    <template #header>
      <div class="card-header">
        <span>审批模板</span>
        <div class="toolbar">
          <el-input v-model="query.templateName" placeholder="模板名称" clearable style="width: 180px" @keyup.enter="handleSearch" @clear="handleSearch" />
          <el-input v-model="query.category" placeholder="分类" clearable style="width: 140px" @keyup.enter="handleSearch" @clear="handleSearch" />
          <el-button v-if="authStore.hasPermission('flow:template:create')" type="primary" :icon="Plus" @click="openDialog()">新增</el-button>
        </div>
      </div>
    </template>
    <el-table :data="tableData" v-loading="loading" border stripe>
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="templateName" label="模板名称" width="160" show-overflow-tooltip />
      <el-table-column prop="category" label="分类" width="120" show-overflow-tooltip />
      <el-table-column prop="taskKey" label="任务节点Key" width="140" show-overflow-tooltip />
      <el-table-column prop="content" label="模板内容" min-width="200" show-overflow-tooltip />
      <el-table-column prop="sortOrder" label="排序" width="80" />
      <el-table-column prop="createByName" label="创建人" width="100" />
      <el-table-column prop="createTime" label="创建时间" width="170" />
      <el-table-column label="操作" width="160" fixed="right">
        <template #default="{ row }">
          <el-button v-if="authStore.hasPermission('flow:template:update')" link type="primary" @click="openDialog(row)">编辑</el-button>
          <el-button v-if="authStore.hasPermission('flow:template:delete')" link type="danger" @click="handleDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-pagination class="pagination" v-model:current-page="query.current" v-model:page-size="query.size" :total="total" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next, jumper" @size-change="loadData" @current-change="loadData" />
  </el-card>
  <el-dialog v-model="dialogVisible" :title="form.id ? '编辑模板' : '新增模板'" width="600px">
    <el-form :model="form" label-width="100px">
      <el-form-item label="模板名称"><el-input v-model="form.templateName" /></el-form-item>
      <el-form-item label="分类"><el-input v-model="form.category" placeholder="如：通用/财务/人事" /></el-form-item>
      <el-form-item label="任务节点Key"><el-input v-model="form.taskKey" placeholder="关联流程节点key" /></el-form-item>
      <el-form-item label="排序"><el-input-number v-model="form.sortOrder" :min="0" /></el-form-item>
      <el-form-item label="模板内容"><el-input v-model="form.content" type="textarea" :rows="4" placeholder="审批意见模板，支持变量如： " /></el-form-item>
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
import { getTplPage, createTpl, updateTpl, deleteTpl } from '@/api/flow'
import { useAuthStore } from '@/stores/auth'
const authStore = useAuthStore()

const loading = ref(false)
const tableData = ref([])
const total = ref(0)
const dialogVisible = ref(false)
const form = ref({})
const query = ref({ current: 1, size: 10, templateName: '', category: '' })

async function loadData() {
  loading.value = true
  try {
    const params = { current: query.value.current, size: query.value.size }
    if (query.value.templateName) params.templateName = query.value.templateName
    if (query.value.category) params.category = query.value.category
    const res = await getTplPage(params)
    const data = res.data || {}
    tableData.value = data.records || data.list || []
    total.value = data.total || 0
  } catch (e) {} finally { loading.value = false }
}

function handleSearch() { query.value.current = 1; loadData() }

function openDialog(row) {
  form.value = row ? { ...row } : { templateName: '', category: '', taskKey: '', content: '', sortOrder: 0 }
  dialogVisible.value = true
}

async function handleSave() {
  try {
    if (form.value.id) { await updateTpl(form.value.id, form.value) } else { await createTpl(form.value) }
    ElMessage.success('保存成功'); dialogVisible.value = false; loadData()
  } catch (e) {}
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm('确定删除该模板？', '提示', { type: 'warning' })
    await deleteTpl(row.id); ElMessage.success('删除成功'); loadData()
  } catch (e) {}
}

onMounted(loadData)
</script>

<style scoped>
.card-header { display: flex; justify-content: space-between; align-items: center; font-weight: bold; }
.toolbar { display: flex; gap: 10px; align-items: center; }
.pagination { margin-top: 16px; justify-content: flex-end; display: flex; }
</style>