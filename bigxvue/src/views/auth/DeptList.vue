<template>
  <el-card shadow="never">
    <template #header>
      <div class="card-header">
        <span>部门管理</span>
        <el-button v-if="authStore.hasPermission('auth:dept:create')" type="primary" :icon="Plus" @click="openDialog()">新增部门</el-button>
      </div>
    </template>

    <el-table :data="flatList" v-loading="loading" border stripe row-key="deptId" :tree-props="{ children: 'children' }">
      <el-table-column prop="deptName" label="部门名称" min-width="200" />
      <el-table-column prop="deptCode" label="部门编码" width="160" />
      <el-table-column prop="leader" label="负责人" width="100" />
      <el-table-column prop="phone" label="联系电话" width="130" />
      <el-table-column prop="email" label="邮箱" min-width="180" show-overflow-tooltip />
      <el-table-column prop="sort" label="排序" width="70" />
      <el-table-column label="状态" width="80">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
            {{ row.status === 1 ? '启用' : '禁用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createTime" label="创建时间" width="170" />
      <el-table-column label="操作" width="220" fixed="right">
        <template #default="{ row }">
          <el-button v-if="authStore.hasPermission('auth:dept:create')" size="small" type="primary" link :icon="Plus" @click="openDialog(null, row)">新增子级</el-button>
          <el-button v-if="authStore.hasPermission('auth:dept:update')" size="small" type="primary" link :icon="Edit" @click="openDialog(row)">编辑</el-button>
          <el-button v-if="authStore.hasPermission('auth:dept:delete')" size="small" type="danger" link :icon="Delete" @click="handleDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogVisible" :title="isEdit ? '编辑部门' : '新增部门'" width="520px" destroy-on-close>
      <el-form :model="formData" label-width="100px">
        <el-form-item label="上级部门">
          <el-tree-select
            v-model="formData.parentId"
            :data="parentOptions"
            :props="{ label: 'deptName', value: 'deptId', children: 'children' }"
            check-strictly
            clearable
            placeholder="无上级（顶级）"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="部门名称">
          <el-input v-model="formData.deptName" />
        </el-form-item>
        <el-form-item label="部门编码">
          <el-input v-model="formData.deptCode" :disabled="isEdit" />
        </el-form-item>
        <el-form-item label="负责人">
          <el-input v-model="formData.leader" />
        </el-form-item>
        <el-form-item label="联系电话">
          <el-input v-model="formData.phone" />
        </el-form-item>
        <el-form-item label="邮箱">
          <el-input v-model="formData.email" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="formData.sort" :min="0" style="width: 100%" />
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="formData.status" :active-value="1" :inactive-value="0" />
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
import { ref, onMounted, computed } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Edit, Delete } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import { getDeptTree, createDept, updateDept, deleteDept } from '@/api/dept'

const authStore = useAuthStore()
const loading = ref(false)
const treeData = ref([])

const dialogVisible = ref(false)
const isEdit = ref(false)
const submitting = ref(false)
const formData = ref({
  deptId: null,
  parentId: 0,
  deptName: '',
  deptCode: '',
  leader: '',
  phone: '',
  email: '',
  sort: 0,
  status: 1
})

const parentOptions = computed(() => treeData.value)

const flatList = computed(() => flatten(treeData.value))

function flatten(nodes) {
  const result = []
  function walk(list) {
    for (const n of list) {
      result.push(n)
      if (n.children && n.children.length) walk(n.children)
    }
  }
  walk(nodes)
  return result
}

async function loadData() {
  loading.value = true
  try {
    const res = await getDeptTree()
    treeData.value = res.data || []
  } catch (e) {
    treeData.value = []
  } finally {
    loading.value = false
  }
}

function openDialog(row, parentRow) {
  isEdit.value = !!row
  if (row) {
    formData.value = {
      deptId: row.deptId,
      parentId: row.parentId ?? 0,
      deptName: row.deptName,
      deptCode: row.deptCode,
      leader: row.leader || '',
      phone: row.phone || '',
      email: row.email || '',
      sort: row.sort ?? 0,
      status: row.status ?? 1
    }
  } else {
    formData.value = {
      deptId: null,
      parentId: parentRow ? parentRow.deptId : 0,
      deptName: '',
      deptCode: '',
      leader: '',
      phone: '',
      email: '',
      sort: 0,
      status: 1
    }
  }
  dialogVisible.value = true
}

async function handleSubmit() {
  if (!formData.value.deptName || !formData.value.deptCode) {
    ElMessage.warning('部门名称和编码必填')
    return
  }
  submitting.value = true
  try {
    if (isEdit.value) {
      await updateDept(formData.value)
      ElMessage.success('更新成功')
    } else {
      await createDept(formData.value)
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    loadData()
  } catch (e) {} finally { submitting.value = false }
}

async function handleDelete(row) {
  if (row.deptCode === 'ROOT') {
    ElMessage.warning('内置根部门不允许删除')
    return
  }
  try {
    await ElMessageBox.confirm('确定删除部门「' + row.deptName + '」吗？子部门和绑定用户会阻止删除。', '删除', {
      confirmButtonText: '确定', cancelButtonText: '取消', type: 'warning'
    })
    await deleteDept(row.deptId)
    ElMessage.success('删除成功')
    loadData()
  } catch (e) {}
}

onMounted(loadData)
</script>

<style scoped>
.card-header { display: flex; justify-content: space-between; align-items: center; font-weight: bold; }
</style>