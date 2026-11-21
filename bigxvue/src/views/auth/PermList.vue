<template>
  <el-card shadow="never">
    <template #header>
      <div class="card-header">
        <span>权限码管理</span>
        <el-button v-if="authStore.hasPermission('auth:perm:create')" type="primary" :icon="Plus" @click="openDialog()">新增权限</el-button>
      </div>
    </template>
    <el-table :data="treeData" v-loading="loading" border stripe row-key="id" default-expand-all>
      <el-table-column prop="name" label="名称" min-width="180" />
      <el-table-column prop="code" label="权限码" width="220">
        <template #default="{ row }">
          <el-tag v-if="row.code === '*'" type="danger" effect="dark">{{ row.code }}</el-tag>
          <span v-else class="perm-code">{{ row.code }}</span>
        </template>
      </el-table-column>
      <el-table-column prop="type" label="类型" width="100">
        <template #default="{ row }">
          <el-tag v-if="row.type === 1" type="info">目录</el-tag>
          <el-tag v-else-if="row.type === 2" type="primary">菜单</el-tag>
          <el-tag v-else type="warning">按钮</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="sort" label="排序" width="80" />
      <el-table-column label="操作" width="220" fixed="right">
        <template #default="{ row }">
          <el-button v-if="authStore.hasPermission('auth:perm:update')" size="small" type="primary" link :icon="Edit" @click="openDialog(row)">编辑</el-button>
          <el-button v-if="authStore.hasPermission('auth:perm:create') && row.type !== 3" size="small" type="success" link :icon="Plus" @click="openDialog(null, row.id)">新增子项</el-button>
          <el-button v-if="authStore.hasPermission('auth:perm:delete')" size="small" type="danger" link :icon="Delete" @click="handleDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogVisible" :title="isEdit ? '编辑权限' : '新增权限'" width="480px" destroy-on-close>
      <el-form :model="formData" label-width="90px">
        <el-form-item label="上级权限">
          <el-input v-model="formData.parentId" placeholder="0 为顶级" />
        </el-form-item>
        <el-form-item label="名称">
          <el-input v-model="formData.name" />
        </el-form-item>
        <el-form-item label="权限码">
          <el-input v-model="formData.code" placeholder="如 auth:user:list" />
        </el-form-item>
        <el-form-item label="类型">
          <el-select v-model="formData.type" style="width: 100%">
            <el-option :value="1" label="目录" />
            <el-option :value="2" label="菜单" />
            <el-option :value="3" label="按钮" />
          </el-select>
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="formData.sort" :min="0" style="width: 100%" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleSubmit">提交</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Edit, Delete } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import { getPermTree, createPerm, updatePerm, deletePerm } from '@/api/perm'

const authStore = useAuthStore()
const loading = ref(false)
const treeData = ref([])

const dialogVisible = ref(false)
const isEdit = ref(false)
const submitting = ref(false)
const formData = ref({ id: null, parentId: 0, name: '', code: '', type: 3, sort: 0 })

async function loadData() {
  loading.value = true
  try {
    const res = await getPermTree()
    treeData.value = res.data || []
  } catch (e) {} finally { loading.value = false }
}

function openDialog(row, parentId) {
  isEdit.value = !!row
  if (row) {
    formData.value = { id: row.id, parentId: row.parentId ?? 0, name: row.name, code: row.code, type: row.type, sort: row.sort ?? 0 }
  } else {
    formData.value = { id: null, parentId: parentId ?? 0, name: '', code: '', type: 3, sort: 0 }
  }
  dialogVisible.value = true
}

async function handleSubmit() {
  if (!formData.value.name || !formData.value.code) {
    ElMessage.warning('名称和权限码必填')
    return
  }
  submitting.value = true
  try {
    if (isEdit.value) {
      await updatePerm(formData.value)
      ElMessage.success('更新成功')
    } else {
      await createPerm(formData.value)
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    loadData()
  } catch (e) {} finally { submitting.value = false }
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm('确定删除 "' + row.name + '" 吗？子项也会一起被删除。', '删除', {
      confirmButtonText: '确定', cancelButtonText: '取消', type: 'warning'
    })
    await deletePerm(row.id)
    ElMessage.success('删除成功')
    loadData()
  } catch (e) {}
}

onMounted(loadData)
</script>

<style scoped>
.card-header { display: flex; justify-content: space-between; align-items: center; font-weight: bold; }
.perm-code { font-family: 'Consolas', 'Courier New', monospace; font-size: 12px; color: #409EFF; }
</style>