<template>
  <el-card shadow="never">
    <template #header>
      <div class="card-header">
        <span>菜单管理</span>
        <el-button v-if="authStore.hasPermission('auth:menu:create')" type="primary" :icon="Plus" @click="openDialog()">新增菜单</el-button>
      </div>
    </template>
    <el-table :data="treeData" v-loading="loading" border stripe row-key="id" default-expand-all>
      <el-table-column prop="title" label="菜单名称" min-width="180" />
      <el-table-column prop="path" label="路由路径" width="200">
        <template #default="{ row }">
          <span class="path-text">{{ row.path }}</span>
        </template>
      </el-table-column>
      <el-table-column prop="icon" label="图标" width="80">
        <template #default="{ row }">
          <el-icon><component :is="iconMap[row.icon] || iconMap.Menu" /></el-icon>
        </template>
      </el-table-column>
      <el-table-column prop="permission" label="绑定权限码" width="220">
        <template #default="{ row }">
          <el-tag v-if="row.permission" size="small" type="warning" effect="plain">{{ row.permission }}</el-tag>
          <span v-else style="color: #c0c4cc;">-</span>
        </template>
      </el-table-column>
      <el-table-column prop="sort" label="排序" width="80" />
      <el-table-column prop="visible" label="可见" width="80">
        <template #default="{ row }">
          <el-tag :type="row.visible === 1 ? 'success' : 'info'" size="small">
            {{ row.visible === 1 ? '显示' : '隐藏' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="220" fixed="right">
        <template #default="{ row }">
          <el-button v-if="authStore.hasPermission('auth:menu:update')" size="small" type="primary" link :icon="Edit" @click="openDialog(row)">编辑</el-button>
          <el-button v-if="authStore.hasPermission('auth:menu:create') && row.type !== 2" size="small" type="success" link :icon="Plus" @click="openDialog(null, row.id)">新增子项</el-button>
          <el-button v-if="authStore.hasPermission('auth:menu:delete')" size="small" type="danger" link :icon="Delete" @click="handleDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogVisible" :title="isEdit ? '编辑菜单' : '新增菜单'" width="480px" destroy-on-close>
      <el-form :model="formData" label-width="100px">
        <el-form-item label="上级菜单">
          <el-input v-model="formData.parentId" placeholder="0 为顶级" />
        </el-form-item>
        <el-form-item label="菜单名称">
          <el-input v-model="formData.title" />
        </el-form-item>
        <el-form-item label="路由路径">
          <el-input v-model="formData.path" placeholder="如 /auth/user" />
        </el-form-item>
        <el-form-item label="组件">
          <el-input v-model="formData.component" placeholder="如 auth/UserList" />
        </el-form-item>
        <el-form-item label="图标">
          <el-input v-model="formData.icon" placeholder="Element Plus 图标名" />
        </el-form-item>
        <el-form-item label="绑定权限码">
          <el-input v-model="formData.permission" placeholder="如 auth:user:list" />
        </el-form-item>
        <el-form-item label="类型">
          <el-select v-model="formData.type" style="width: 100%">
            <el-option :value="1" label="目录" />
            <el-option :value="2" label="菜单页面" />
          </el-select>
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="formData.sort" :min="0" style="width: 100%" />
        </el-form-item>
        <el-form-item label="可见">
          <el-switch v-model="formData.visible" :active-value="1" :inactive-value="0" />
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
import { Plus, Edit, Delete } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import { getMenuTree, createMenu, updateMenu, deleteMenu } from '@/api/menu'
// F1：菜单行图标为字符串名（来自菜单数据），经按需 iconMap 解析（替代 main.js 全量注册）
import { iconMap } from '@/utils/icons'

const authStore = useAuthStore()
const loading = ref(false)
const treeData = ref([])

const dialogVisible = ref(false)
const isEdit = ref(false)
const submitting = ref(false)
const formData = ref({
  id: null, parentId: 0, title: '', path: '', component: '',
  icon: '', permission: '', type: 2, sort: 0, visible: 1
})

async function loadData() {
  loading.value = true
  try {
    const res = await getMenuTree()
    treeData.value = res.data || []
  } catch (e) {} finally { loading.value = false }
}

function openDialog(row, parentId) {
  isEdit.value = !!row
  if (row) {
    formData.value = {
      id: row.id, parentId: row.parentId ?? 0, title: row.title, path: row.path,
      component: row.component || '', icon: row.icon || '', permission: row.permission || '',
      type: row.type ?? 2, sort: row.sort ?? 0, visible: row.visible ?? 1
    }
  } else {
    formData.value = {
      id: null, parentId: parentId ?? 0, title: '', path: '', component: '',
      icon: '', permission: '', type: 2, sort: 0, visible: 1
    }
  }
  dialogVisible.value = true
}

async function handleSubmit() {
  if (!formData.value.title) {
    ElMessage.warning('菜单名称必填')
    return
  }
  submitting.value = true
  try {
    if (isEdit.value) {
      await updateMenu(formData.value)
      ElMessage.success('更新成功')
    } else {
      await createMenu(formData.value)
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    loadData()
  } catch (e) {} finally { submitting.value = false }
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm('确定删除菜单 "' + row.title + '" 吗？子项一并删除。', '删除', {
      confirmButtonText: '确定', cancelButtonText: '取消', type: 'warning'
    })
    await deleteMenu(row.id)
    ElMessage.success('删除成功')
    loadData()
  } catch (e) {}
}

onMounted(loadData)
</script>

<style scoped>
.card-header { display: flex; justify-content: space-between; align-items: center; font-weight: bold; }
.path-text { font-family: 'Consolas', 'Courier New', monospace; font-size: 12px; color: #606266; }
</style>