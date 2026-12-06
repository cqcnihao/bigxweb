<template>
  <el-card shadow="never">
    <template #header>
      <div class="card-header">
        <span>用户管理</span>
        <el-button v-if="authStore.hasPermission('auth:user:create')" type="primary" :icon="Plus" @click="openDialog()">新增用户</el-button>
      </div>
    </template>
    <el-form :inline="true" :model="queryForm" class="query-form">
      <el-form-item label="关键字">
        <el-input v-model="queryForm.name" placeholder="用户名 / 昵称" clearable />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" :icon="Search" @click="loadData">查询</el-button>
        <el-button :icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>
    <el-table :data="tableData" v-loading="loading" border stripe>
      <el-table-column prop="userId" label="ID" width="70" />
      <el-table-column prop="username" label="用户名" width="140" />
      <el-table-column prop="nickname" label="昵称" width="140" />
      <el-table-column prop="deptName" label="部门" width="140">
        <template #default="{ row }">{{ row.deptName || '-' }}</template>
      </el-table-column>
      <el-table-column prop="status" label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
            {{ row.status === 1 ? '正常' : '禁用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createTime" label="创建时间" width="170" />
      <el-table-column label="操作" width="320" fixed="right">
        <template #default="{ row }">
          <el-button v-if="authStore.hasPermission('auth:user:update')" size="small" type="primary" link :icon="Edit" @click="openDialog(row)">编辑</el-button>
          <el-button v-if="authStore.hasPermission('auth:user:assignRole')" size="small" type="warning" link :icon="UserFilled" @click="openAssignDialog(row)">分配角色</el-button>
          <el-button v-if="authStore.hasPermission('auth:user:update')" size="small" type="info" link @click="handleResetPwd(row)">重置密码</el-button>
          <el-button v-if="authStore.hasPermission('auth:user:delete')" size="small" type="danger" link :icon="Delete" @click="handleDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-pagination
      class="pagination"
      v-model:current-page="queryForm.current"
      v-model:page-size="queryForm.size"
      :total="total"
      :page-sizes="[10, 20, 50, 100]"
      layout="total, sizes, prev, pager, next, jumper"
      @size-change="loadData"
      @current-change="loadData"
    />

    <el-dialog v-model="dialogVisible" :title="isEdit ? '编辑用户' : '新增用户'" width="480px" destroy-on-close>
      <el-form :model="formData" label-width="90px">
        <el-form-item label="用户名">
          <el-input v-model="formData.username" :disabled="isEdit" />
        </el-form-item>
        <el-form-item label="昵称">
          <el-input v-model="formData.nickname" />
        </el-form-item>
        <el-form-item v-if="!isEdit" label="密码">
          <el-input v-model="formData.password" type="password" show-password />
        </el-form-item>
        <el-form-item label="部门">
          <el-tree-select
            v-model="formData.deptId"
            :data="deptTree"
            :props="{ value: 'deptId', label: 'deptName', children: 'children' }"
            placeholder="选择部门（可空）"
            clearable
            check-strictly
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="岗位">
          <el-select
            v-model="formData.postIds"
            multiple
            collapse-tags
            collapse-tags-tooltip
            placeholder="选择岗位（可多选）"
            style="width: 100%"
          >
            <el-option v-for="p in allPosts" :key="p.postId" :label="p.postName" :value="p.postId" />
          </el-select>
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

    <el-dialog v-model="assignVisible" title="分配角色" width="480px" destroy-on-close>
      <el-transfer
        v-model="selectedRoles"
        :data="allRoles"
        :titles="['可选角色', '已分配角色']"
        filterable
        filter-placeholder="搜索角色"
      />
      <template #footer>
        <el-button @click="assignVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleAssignRoles">保存</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { Plus, Search, Refresh, Edit, Delete, UserFilled } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import { getUserPage, createUser, updateUser, deleteUser, assignRoles, resetPassword } from '@/api/user'
import { getRoleList } from '@/api/role'
import { getDeptTree } from '@/api/dept'
import { listPosts } from '@/api/post'

const authStore = useAuthStore()
const loading = ref(false)
const tableData = ref([])
const total = ref(0)

const queryForm = ref({ current: 1, size: 10, name: '' })
const dialogVisible = ref(false)
const isEdit = ref(false)
const submitting = ref(false)
const formData = ref({ userId: null, username: '', nickname: '', password: '', deptId: null, status: 1, postIds: [] })
const deptTree = ref([])
let deptTreeLoaded = false

const allPosts = ref([])
let postsLoaded = false
async function loadPosts() {
  if (postsLoaded) return
  try {
    const res = await listPosts()
    // 仅启用岗位可选（后端 assignPosts 同样拒绝禁用岗位）
    allPosts.value = (res.data || []).filter(p => p.status === 1)
    postsLoaded = true
  } catch (e) {}
}

async function loadDeptTree() {
  if (deptTreeLoaded) return
  try {
    const res = await getDeptTree()
    deptTree.value = res.data || []
    deptTreeLoaded = true
  } catch (e) {}
}

const assignVisible = ref(false)
const currentUser = ref(null)
const allRoles = ref([])
const selectedRoles = ref([])

async function loadData() {
  loading.value = true
  try {
    const res = await getUserPage({
      current: queryForm.value.current,
      size: queryForm.value.size,
      keyword: queryForm.value.name || undefined
    })
    const data = res.data || {}
    tableData.value = data.records || data.list || []
    total.value = data.total || 0
  } catch (e) {} finally { loading.value = false }
}

function resetQuery() {
  queryForm.value = { current: 1, size: 10, name: '' }
  loadData()
}

function openDialog(row) {
  loadDeptTree()
  loadPosts()
  isEdit.value = !!row
  if (row) {
    formData.value = {
      userId: row.userId, username: row.username, nickname: row.nickname,
      password: null, deptId: row.deptId ?? null, status: row.status ?? 1,
      postIds: (row.postIds || []).slice()
    }
  } else {
    formData.value = { userId: null, username: '', nickname: '', password: '', deptId: null, status: 1, postIds: [] }
  }
  dialogVisible.value = true
}

async function handleSubmit() {
  if (!formData.value.username || (!isEdit.value && !formData.value.password)) {
    ElMessage.warning('用户名和密码必填')
    return
  }
  submitting.value = true
  try {
    const payload = { ...formData.value }
    if (isEdit.value && (payload.password === null || payload.password === '')) {
      delete payload.password
    }
    if (isEdit.value) {
      await updateUser(payload)
      ElMessage.success('更新成功')
    } else {
      await createUser(payload)
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    loadData()
  } catch (e) {} finally { submitting.value = false }
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm('确定删除用户 ' + row.username + ' 吗？', '删除', {
      confirmButtonText: '确定', cancelButtonText: '取消', type: 'warning'
    })
    await deleteUser(row.userId)
    ElMessage.success('删除成功')
    loadData()
  } catch (e) {}
}

async function handleResetPwd(row) {
  try {
    await ElMessageBox.confirm('确定重置 ' + row.username + ' 的密码吗？', '重置密码', {
      confirmButtonText: '确定', cancelButtonText: '取消', type: 'warning'
    })
    await resetPassword(row.userId)
    ElMessage.success('密码已重置')
  } catch (e) {}
}

async function openAssignDialog(row) {
  currentUser.value = row
  selectedRoles.value = (row.roleIds || []).slice()
  try {
    const res = await getRoleList()
    allRoles.value = (res.data || []).map(r => ({ key: r.roleId, label: r.roleName }))
  } catch (e) {
    allRoles.value = []
  }
  assignVisible.value = true
}

async function handleAssignRoles() {
  if (!currentUser.value) return
  submitting.value = true
  try {
    await assignRoles(currentUser.value.userId, selectedRoles.value)
    ElMessage.success('分配成功')
    assignVisible.value = false
    loadData()
  } catch (e) {} finally { submitting.value = false }
}

onMounted(() => {
  loadData()
  loadDeptTree()
})
</script>

<style scoped>
.card-header { display: flex; justify-content: space-between; align-items: center; font-weight: bold; }
.query-form { margin-bottom: 16px; }
.pagination { margin-top: 16px; justify-content: flex-end; display: flex; }
</style>