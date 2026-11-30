<template>
  <el-card shadow="never">
    <template #header>
      <div class="card-header">
        <span>角色管理</span>
        <el-button v-if="authStore.hasPermission('auth:role:create')" type="primary" :icon="Plus" @click="openDialog()">新增角色</el-button>
      </div>
    </template>
    <el-table :data="tableData" v-loading="loading" border stripe>
      <el-table-column prop="roleId" label="ID" width="70" />
      <el-table-column prop="roleName" label="角色名称" width="180" />
      <el-table-column prop="roleCode" label="角色编码" width="180" />
      <el-table-column prop="sort" label="排序" width="80" />
      <el-table-column label="数据权限" width="130">
        <template #default="{ row }">
          <el-tag :type="{ 1: 'success', 2: 'warning', 3: 'warning', 4: 'info' }[row.dataScope] || 'info'" size="small">
            {{ { 1: '全部', 2: '本部门及以下', 3: '仅本部门', 4: '仅本人' }[row.dataScope] || '全部' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="remark" label="备注" min-width="200" show-overflow-tooltip />
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
            {{ row.status === 1 ? '启用' : '禁用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createTime" label="创建时间" width="170" />
      <el-table-column label="操作" width="300" fixed="right">
        <template #default="{ row }">
          <el-button v-if="authStore.hasPermission('auth:role:update')" size="small" type="primary" link :icon="Edit" @click="openDialog(row)">编辑</el-button>
          <el-button v-if="authStore.hasPermission('auth:role:assignPerm')" size="small" type="warning" link :icon="Lock" @click="openPermDialog(row)">分配权限</el-button>
          <el-button v-if="authStore.hasPermission('auth:role:delete')" size="small" type="danger" link :icon="Delete" @click="handleDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-pagination
      class="pagination"
      v-model:current-page="queryForm.current"
      v-model:page-size="queryForm.size"
      :total="total"
      layout="total, sizes, prev, pager, next, jumper"
      @size-change="loadData"
      @current-change="loadData"
    />

    <el-dialog v-model="dialogVisible" :title="isEdit ? '编辑角色' : '新增角色'" width="480px" destroy-on-close>
      <el-form :model="formData" label-width="90px">
        <el-form-item label="角色名称">
          <el-input v-model="formData.roleName" />
        </el-form-item>
        <el-form-item label="角色编码">
          <el-input v-model="formData.roleCode" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="formData.sort" :min="0" style="width: 100%" />
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="formData.status" :active-value="1" :inactive-value="0" />
        </el-form-item>
        <el-form-item label="数据权限">
          <el-radio-group v-model="formData.dataScope" style="display: flex; flex-direction: column; gap: 8px;">
            <el-radio :value="1">全部（可见系统全部业务数据）</el-radio>
            <el-radio :value="2">本部门及以下</el-radio>
            <el-radio :value="3">仅本部门</el-radio>
            <el-radio :value="4">仅本人（只可见自己的数据）</el-radio>
          </el-radio-group>
          <div style="color: #909399; font-size: 12px; margin-top: 4px;">变更后数据范围最多延迟 60 秒生效</div>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="formData.remark" type="textarea" :rows="3" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleSubmit">提交</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="permVisible" title="分配权限码" width="520px" destroy-on-close>
      <div style="margin-bottom: 10px; color: #909399; font-size: 12px">勾选要分配给该角色的权限码：</div>
      <el-tree
        ref="permTreeRef"
        :data="permTree"
        show-checkbox
        node-key="id"
        :default-checked-keys="checkedPermIds"
        :props="{ label: 'name', children: 'children' }"
      />
      <template #footer>
        <el-button @click="permVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleAssignPerms">保存</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { Plus, Edit, Delete, Lock } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import { getRolePage, createRole, updateRole, deleteRole, assignPerms } from '@/api/role'
import { getPermTree } from '@/api/perm'

const authStore = useAuthStore()
const loading = ref(false)
const tableData = ref([])
const total = ref(0)

const queryForm = ref({ current: 1, size: 10 })
const dialogVisible = ref(false)
const isEdit = ref(false)
const submitting = ref(false)
const formData = ref({ roleId: null, roleName: '', roleCode: '', sort: 0, status: 1, remark: '' })

const permVisible = ref(false)
const permTreeRef = ref(null)
const currentRole = ref(null)
const permTree = ref([])
const checkedPermIds = ref([])

async function loadData() {
  loading.value = true
  try {
    const res = await getRolePage({ current: queryForm.value.current, size: queryForm.value.size })
    const data = res.data || {}
    tableData.value = data.records || data.list || []
    total.value = data.total || 0
  } catch (e) {} finally { loading.value = false }
}

function openDialog(row) {
  isEdit.value = !!row
  if (row) {
    formData.value = {
      roleId: row.roleId, roleName: row.roleName, roleCode: row.roleCode,
      sort: row.sort ?? 0, status: row.status ?? 1, dataScope: row.dataScope ?? 1, remark: row.remark || ''
    }
  } else {
    formData.value = { roleId: null, roleName: '', roleCode: '', sort: 0, status: 1, dataScope: 1, remark: '' }
  }
  dialogVisible.value = true
}

async function handleSubmit() {
  if (!formData.value.roleName || !formData.value.roleCode) {
    ElMessage.warning('角色名称和编码必填')
    return
  }
  submitting.value = true
  try {
    if (isEdit.value) {
      await updateRole(formData.value)
      ElMessage.success('更新成功')
    } else {
      await createRole(formData.value)
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    loadData()
  } catch (e) {} finally { submitting.value = false }
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm('确定删除角色 ' + row.roleName + ' 吗？', '删除', {
      confirmButtonText: '确定', cancelButtonText: '取消', type: 'warning'
    })
    await deleteRole(row.roleId)
    ElMessage.success('删除成功')
    loadData()
  } catch (e) {}
}

async function openPermDialog(row) {
  currentRole.value = row
  checkedPermIds.value = (row.permIds || []).slice()
  try {
    const res = await getPermTree()
    permTree.value = res.data || []
  } catch (e) {
    permTree.value = []
  }
  permVisible.value = true
}

async function handleAssignPerms() {
  if (!permTreeRef.value || !currentRole.value) return
  submitting.value = true
  try {
    const keys = permTreeRef.value.getCheckedKeys(false)
    await assignPerms(currentRole.value.roleId, keys)
    ElMessage.success('权限分配成功')
    permVisible.value = false
  } catch (e) {} finally { submitting.value = false }
}

onMounted(loadData)
</script>

<style scoped>
.card-header { display: flex; justify-content: space-between; align-items: center; font-weight: bold; }
.pagination { margin-top: 16px; justify-content: flex-end; display: flex; }
</style>