<template>
  <el-card shadow="never">
    <template #header>
      <div class="card-header">
        <span>部门管理</span>
        <el-button v-if="authStore.hasPermission('auth:dept:create')" type="primary" :icon="Plus" @click="openDialog()">新增部门</el-button>
      </div>
    </template>

    <el-form inline style="margin-bottom: 12px;">
      <el-form-item label="关键字">
        <el-input v-model="keyword" placeholder="部门名称/编码" clearable style="width: 220px" @keyup.enter="handleSearch" @clear="handleSearch" />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
        <el-button :icon="Refresh" @click="handleReset">重置</el-button>
      </el-form-item>
    </el-form>

    <el-table :data="filteredTree" v-loading="loading" border stripe row-key="deptId" default-expand-all :tree-props="{ children: 'children' }">
      <el-table-column prop="deptName" label="部门名称" min-width="200" />
      <el-table-column prop="deptCode" label="部门编码" width="110" />
      <el-table-column prop="leader" label="负责人" width="100" />
      <el-table-column prop="phone" label="联系电话" width="130" />
      <el-table-column prop="email" label="邮箱" min-width="120" show-overflow-tooltip />
      <el-table-column prop="sort" label="排序" width="70" />
      <el-table-column label="状态" width="80">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
            {{ row.status === 1 ? '启用' : '禁用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="数据权限" width="110">
        <template #default="{ row }">
          <el-tag :type="{ 1: 'success', 2: 'warning', 3: 'info' }[row.dataScope] || 'info'" size="small">
            {{ { 1: '全部', 2: '本部门', 3: '仅本人' }[row.dataScope] || '全部' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createTime" label="创建时间" width="170" />
      <el-table-column label="操作" width="400" fixed="right">
        <template #default="{ row }">
          <el-button v-if="authStore.hasPermission('auth:dept:create')" size="small" type="primary" link :icon="Plus" @click="openDialog(null, row)">新增子级</el-button>
          <el-button v-if="authStore.hasPermission('auth:dept:update')" size="small" type="primary" link :icon="Edit" @click="openDialog(row)">编辑</el-button>
          <el-button v-if="authStore.hasPermission('auth:dept:update')" size="small" type="warning" link :icon="Key" @click="openAssignDialog(row)">分配权限</el-button>
          <el-button v-if="authStore.hasPermission('auth:dept:update')" size="small" type="warning" link :icon="Lock" @click="openDataScopeDialog(row)">数据权限</el-button>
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

    <el-dialog v-model="assignVisible" :title="'部门分配权限 - ' + (currentDept ? currentDept.deptName : '')" width="480px" destroy-on-close>
      <div style="margin-bottom: 10px; color: #909399; font-size: 12px">勾选该部门绑定的角色（部门下用户将继承这些角色），全量覆盖保存：</div>
      <el-checkbox-group v-model="selectedRoleCodes" v-loading="assignLoading">
        <el-checkbox v-for="r in allRoles" :key="r.roleCode" :value="r.roleCode" style="display: block; margin: 0 0 8px;">
          {{ r.roleName || r.roleCode }}
          <span style="color: #c0c4cc; font-size: 12px; margin-left: 4px;">{{ r.roleCode }}</span>
        </el-checkbox>
      </el-checkbox-group>
      <template #footer>
        <el-button @click="assignVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleAssignRoles">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="scopeVisible" :title="'数据权限 - ' + (currentDept ? currentDept.deptName : '')" width="440px" destroy-on-close>
      <el-radio-group v-model="formData.dataScope" style="display: flex; flex-direction: column; gap: 12px;">
        <el-radio :value="1">全部数据（可见系统全部业务数据）</el-radio>
        <el-radio :value="2">仅本部门（可见本部门及成员数据）</el-radio>
        <el-radio :value="3">仅本人（只可见自己的数据）</el-radio>
      </el-radio-group>
      <template #footer>
        <el-button @click="scopeVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleSaveDataScope">保存</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, onMounted, computed } from 'vue'
import { Plus, Edit, Delete, Search, Refresh, Key, Lock } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import { getDeptTree, createDept, updateDept, deleteDept, getDeptRoles, assignDeptRoles } from '@/api/dept'

const authStore = useAuthStore()
const loading = ref(false)
const treeData = ref([])

// 分配权限（部门绑定角色）+ 数据权限
const assignVisible = ref(false)
const assignLoading = ref(false)
const allRoles = ref([])
const selectedRoleCodes = ref([])
const currentDept = ref(null)

const scopeVisible = ref(false)
const scopeForm = ref({})

// 查询过滤（树表内存过滤：保留命中节点及其祖先链）
const keyword = ref('')

const filteredTree = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  if (!kw) return treeData.value
  function walk(nodes) {
    const result = []
    for (const n of nodes) {
      const children = walk(n.children || [])
      const selfHit = (n.deptName || '').toLowerCase().includes(kw)
        || (n.deptCode || '').toLowerCase().includes(kw)
      if (selfHit || children.length) result.push({ ...n, children })
    }
    return result
  }
  return walk(treeData.value)
})

function handleSearch() {}

function handleReset() {
  keyword.value = ''
  handleSearch()
}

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
  status: 1,
  dataScope: 1
})

const parentOptions = computed(() => treeData.value)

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
      status: row.status ?? 1,
      dataScope: row.dataScope ?? 1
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
      status: 1,
      dataScope: 1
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

async function openAssignDialog(row) {
  currentDept.value = row
  selectedRoleCodes.value = []
  assignVisible.value = true
  assignLoading.value = true
  try {
    const res = await getDeptRoles(row.deptId)
    allRoles.value = (res.data.allRoles) || []
    selectedRoleCodes.value = (res.data.assignedRoleCodes) || []
  } catch (e) {} finally { assignLoading.value = false }
}

async function handleAssignRoles() {
  submitting.value = true
  try {
    await assignDeptRoles(currentDept.value.deptId, selectedRoleCodes.value)
    ElMessage.success('分配权限已保存')
    assignVisible.value = false
  } catch (e) {} finally { submitting.value = false }
}

function openDataScopeDialog(row) {
  currentDept.value = row
  scopeForm.value = {
    deptId: row.deptId,
    parentId: row.parentId ?? 0,
    deptName: row.deptName,
    deptCode: row.deptCode,
    leader: row.leader || '',
    phone: row.phone || '',
    email: row.email || '',
    sort: row.sort ?? 0,
    status: row.status ?? 1,
    dataScope: row.dataScope ?? 1
  }
  scopeVisible.value = true
}

async function handleSaveDataScope() {
  submitting.value = true
  try {
    await updateDept(scopeForm.value)
    ElMessage.success('数据权限已保存')
    scopeVisible.value = false
    loadData()
  } catch (e) {} finally { submitting.value = false }
}

async function handleDelete(row) {  if (row.deptCode === 'ROOT') {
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