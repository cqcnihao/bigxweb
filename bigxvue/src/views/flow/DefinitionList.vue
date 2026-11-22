<template>
  <el-card shadow="never">
    <template #header>
      <div class="card-header">
        <span>流程定义</span>
        <el-button v-if="authStore.hasPermission('flow:definition:create')" type="primary" :icon="Plus" @click="openDialog()">新建定义</el-button>
      </div>
    </template>
    <el-form :inline="true" :model="queryForm" class="query-form">
      <el-form-item label="名称">
        <el-input v-model="queryForm.name" clearable />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" :icon="Search" @click="loadData">查询</el-button>
        <el-button :icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>
    <el-table :data="tableData" v-loading="loading" border stripe>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="name" label="流程名称" width="180" />
      <el-table-column prop="key" label="流程KEY" width="160">
        <template #default="{ row }"><span class="mono">{{ row.key }}</span></template>
      </el-table-column>
      <el-table-column prop="version" label="版本" width="80" />
      <el-table-column prop="category" label="分类" width="120" />
      <el-table-column label="状态" width="110">
        <template #default="{ row }">
          <el-tag v-if="row.status === 'published'" type="success">已发布</el-tag>
          <el-tag v-else-if="row.status === 'draft'" type="info">草稿</el-tag>
          <el-tag v-else-if="row.status === 'suspended'" type="warning">已挂起</el-tag>
          <el-tag v-else type="info">{{ row.status }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="deployTime" label="发布时间" width="170" />
      <el-table-column label="操作" width="320" fixed="right">
        <template #default="{ row }">
          <el-button v-if="authStore.hasPermission('flow:definition:update')" size="small" type="primary" link :icon="Edit" @click="openDialog(row)">编辑</el-button>
          <el-button v-if="authStore.hasPermission('flow:definition:publish') && row.status !== 'published'" size="small" type="success" link :icon="Check" @click="handlePublish(row)">发布</el-button>
          <el-button v-if="authStore.hasPermission('flow:definition:suspend') && row.status === 'published'" size="small" type="warning" link @click="handleSuspend(row)">挂起</el-button>
          <el-button v-if="authStore.hasPermission('flow:definition:resume') && row.status === 'suspended'" size="small" type="success" link @click="handleResume(row)">恢复</el-button>
          <el-button v-if="authStore.hasPermission('flow:definition:delete')" size="small" type="danger" link :icon="Delete" @click="handleDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-pagination
      class="pagination"
      v-model:current-page="queryForm.pageNum"
      v-model:page-size="queryForm.pageSize"
      :total="total"
      layout="total, sizes, prev, pager, next, jumper"
      @size-change="loadData"
      @current-change="loadData"
    />

    <el-dialog v-model="dialogVisible" :title="isEdit ? '编辑流程' : '新建流程'" width="520px" destroy-on-close>
      <el-form :model="formData" label-width="90px">
        <el-form-item label="流程名称">
          <el-input v-model="formData.name" />
        </el-form-item>
        <el-form-item label="流程KEY">
          <el-input v-model="formData.key" placeholder="如 leave-flow" />
        </el-form-item>
        <el-form-item label="分类">
          <el-input v-model="formData.category" placeholder="如 OA / 审批" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="formData.description" type="textarea" :rows="3" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleSubmit">保存</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search, Refresh, Edit, Delete, Check } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import {
  getDefPage, createDef, updateDef, deleteDef,
  publishDef, suspendDef, resumeDef
} from '@/api/flow'

const authStore = useAuthStore()
const loading = ref(false)
const tableData = ref([])
const total = ref(0)
const queryForm = ref({ pageNum: 1, pageSize: 10, name: '' })

const dialogVisible = ref(false)
const isEdit = ref(false)
const submitting = ref(false)
const formData = ref({ id: null, name: '', key: '', category: '', description: '' })

async function loadData() {
  loading.value = true
  try {
    const res = await getDefPage({ pageNum: queryForm.value.pageNum, pageSize: queryForm.value.pageSize, name: queryForm.value.name })
    const data = res.data || {}
    tableData.value = data.records || data.list || []
    total.value = data.total || 0
  } catch (e) {} finally { loading.value = false }
}

function resetQuery() {
  queryForm.value = { pageNum: 1, pageSize: 10, name: '' }
  loadData()
}

function openDialog(row) {
  isEdit.value = !!row
  if (row) {
    formData.value = {
      id: row.id, name: row.name, key: row.key,
      category: row.category || '', description: row.description || ''
    }
  } else {
    formData.value = { id: null, name: '', key: '', category: '', description: '' }
  }
  dialogVisible.value = true
}

async function handleSubmit() {
  if (!formData.value.name || !formData.value.key) {
    ElMessage.warning('名称和KEY必填')
    return
  }
  submitting.value = true
  try {
    if (isEdit.value) {
      await updateDef(formData.value)
      ElMessage.success('保存成功')
    } else {
      await createDef(formData.value)
      ElMessage.success('创建成功')
    }
    dialogVisible.value = false
    loadData()
  } catch (e) {} finally { submitting.value = false }
}

async function handlePublish(row) {
  try {
    await ElMessageBox.confirm('发布后流程定义将生效，确定发布吗？', '发布流程', { type: 'warning' })
    await publishDef(row.id)
    ElMessage.success('发布成功')
    loadData()
  } catch (e) {}
}

async function handleSuspend(row) {
  try {
    await suspendDef(row.id)
    ElMessage.success('已挂起')
    loadData()
  } catch (e) {}
}

async function handleResume(row) {
  try {
    await resumeDef(row.id)
    ElMessage.success('已恢复')
    loadData()
  } catch (e) {}
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm('确定删除该流程定义？正在运行的实例不受影响。', '删除', { type: 'warning' })
    await deleteDef(row.id)
    ElMessage.success('删除成功')
    loadData()
  } catch (e) {}
}

onMounted(loadData)
</script>

<style scoped>
.card-header { display: flex; justify-content: space-between; align-items: center; font-weight: bold; }
.query-form { margin-bottom: 16px; }
.pagination { margin-top: 16px; justify-content: flex-end; display: flex; }
.mono { font-family: 'Consolas', 'Courier New', monospace; color: #409EFF; }
</style>