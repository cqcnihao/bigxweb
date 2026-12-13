<template>
  <el-card shadow="never">
    <template #header>
      <div class="card-header">
        <span>任务分组</span>
        <el-button v-if="authStore.hasPermission('quartz:group:create')" type="primary" :icon="Plus" @click="openDialog()">新增分组</el-button>
      </div>
    </template>

    <el-table :data="tableData" v-loading="loading" border stripe>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="groupCode" label="分组编码" min-width="140">
        <template #default="{ row }"><span class="mono">{{ row.groupCode }}</span></template>
      </el-table-column>
      <el-table-column prop="groupName" label="分组名称" min-width="140" />
      <el-table-column prop="description" label="描述" min-width="180" show-overflow-tooltip />
      <el-table-column prop="sort" label="排序" width="80" />
      <el-table-column label="任务数" width="90">
        <template #default="{ row }"><el-tag size="small" type="info">{{ row.taskCount ?? 0 }}</el-tag></template>
      </el-table-column>
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">{{ row.status === 1 ? '启用' : '禁用' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="230" fixed="right">
        <template #default="{ row }">
          <el-button v-if="authStore.hasPermission('quartz:group:update')" size="small" type="primary" link :icon="Edit" @click="openDialog(row)">编辑</el-button>
          <el-button v-if="authStore.hasPermission('quartz:group:update')" size="small" link :type="row.status === 1 ? 'warning' : 'success'" @click="toggleStatus(row)">{{ row.status === 1 ? '禁用' : '启用' }}</el-button>
          <el-button v-if="authStore.hasPermission('quartz:group:delete')" size="small" type="danger" link :icon="Delete" :disabled="row.builtin" @click="handleDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="group-tip">提示：DEFAULT 为系统内置分组，不可删除。分组编码会被任务引用，修改编码会同步更新已有任务的分组，请谨慎操作。</div>
  </el-card>

  <el-dialog v-model="dialogVisible" :title="isEdit ? '编辑分组' : '新增分组'" width="500px" destroy-on-close>
    <el-form :model="formData" label-width="100px" ref="formRef" :rules="rules">
      <el-form-item label="分组编码" prop="groupCode">
        <el-input v-model="formData.groupCode" placeholder="如：BUSINESS、SYSTEM" :disabled="isEdit && formData.builtin" />
        <div class="form-tip">仅字母、数字、下划线、连字符；对应 Quartz JobKey.group</div>
      </el-form-item>
      <el-form-item label="分组名称" prop="groupName">
        <el-input v-model="formData.groupName" placeholder="如：业务任务" />
      </el-form-item>
      <el-form-item label="描述">
        <el-input v-model="formData.description" type="textarea" :rows="2" />
      </el-form-item>
      <el-form-item label="排序">
        <el-input-number v-model="formData.sort" :min="0" />
      </el-form-item>
      <el-form-item label="状态">
        <el-switch v-model="formData.status" :active-value="1" :inactive-value="0" active-text="启用" inactive-text="禁用" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="dialogVisible = false">取消</el-button>
      <el-button type="primary" :loading="submitting" @click="handleSubmit">确定</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { Plus, Edit, Delete } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import { getGroupList, createGroup, updateGroup, deleteGroup, toggleGroupStatus } from '@/api/quartz'

const authStore = useAuthStore()
const loading = ref(false)
const tableData = ref([])
const dialogVisible = ref(false)
const isEdit = ref(false)
const submitting = ref(false)
const formRef = ref(null)

const formData = ref({
  id: null, groupCode: '', groupName: '', description: '', sort: 0, status: 1, builtin: false
})

const rules = {
  groupCode: [
    { required: true, message: '分组编码不能为空', trigger: 'blur' },
    { pattern: /^[A-Za-z0-9_\-]+$/, message: '仅字母、数字、下划线、连字符', trigger: 'blur' }
  ],
  groupName: [{ required: true, message: '分组名称不能为空', trigger: 'blur' }]
}

async function loadData() {
  loading.value = true
  try {
    const res = await getGroupList()
    tableData.value = res.data || []
  } catch (e) {} finally { loading.value = false }
}

function openDialog(row) {
  isEdit.value = !!row
  formData.value = row
    ? { ...row }
    : { id: null, groupCode: '', groupName: '', description: '', sort: 0, status: 1, builtin: false }
  dialogVisible.value = true
}

async function handleSubmit() {
  try {
    await formRef.value.validate()
  } catch (e) { return }
  submitting.value = true
  try {
    if (isEdit.value) { await updateGroup(formData.value); ElMessage.success('更新成功') }
    else { await createGroup(formData.value); ElMessage.success('新增成功') }
    dialogVisible.value = false
    loadData()
  } catch (e) {} finally { submitting.value = false }
}

async function toggleStatus(row) {
  try {
    await toggleGroupStatus(row.id, row.status === 1 ? 0 : 1)
    ElMessage.success('操作成功')
    loadData()
  } catch (e) {}
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm('确定删除分组 "' + row.groupName + '" 吗？', '删除', { type: 'warning' })
    await deleteGroup(row.id)
    ElMessage.success('删除成功')
    loadData()
  } catch (e) {}
}

onMounted(loadData)
</script>

<style scoped>
.card-header { display: flex; justify-content: space-between; align-items: center; font-weight: bold; }
.mono { font-family: 'Consolas', 'Courier New', monospace; font-size: 12px; color: #409EFF; }
.form-tip { font-size: 12px; color: #909399; line-height: 1.4; margin-top: 2px; }
.group-tip { font-size: 12px; color: #909399; margin-top: 12px; line-height: 1.5; }
</style>
