<template>
  <el-card shadow="never">
    <template #header>
      <div class="card-header">
        <span>候选组</span>
        <div class="toolbar">
          <el-input v-model="query.keyword" placeholder="组名/编码" clearable style="width: 180px" @keyup.enter="handleSearch" @clear="handleSearch" />
          <el-button v-if="authStore.hasPermission('flow:candidate-group:create')" type="primary" :icon="Plus" @click="openDialog()">新增</el-button>
        </div>
      </div>
    </template>
    <el-table :data="tableData" v-loading="loading" border stripe>
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="groupCode" label="组编码" width="140" show-overflow-tooltip />
      <el-table-column prop="groupName" label="组名称" width="160" show-overflow-tooltip />
      <el-table-column prop="description" label="描述" min-width="180" show-overflow-tooltip />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">{{ row.status === 1 ? '启用' : '禁用' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createByName" label="创建人" width="100" />
      <el-table-column prop="createTime" label="创建时间" width="170" />
      <el-table-column label="操作" width="240" fixed="right">
        <template #default="{ row }">
          <el-button v-if="authStore.hasPermission('flow:candidate-group:update')" link type="primary" @click="openDialog(row)">编辑</el-button>
          <el-button v-if="authStore.hasPermission('flow:candidate-group:manage-members')" link type="info" @click="openMemberDialog(row)">成员</el-button>
          <el-button v-if="authStore.hasPermission('flow:candidate-group:update')" link :type="row.status === 1 ? 'warning' : 'success'" @click="toggleStatus(row)">{{ row.status === 1 ? '禁用' : '启用' }}</el-button>
          <el-button v-if="authStore.hasPermission('flow:candidate-group:delete')" link type="danger" @click="handleDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-pagination class="pagination" v-model:current-page="query.current" v-model:page-size="query.size" :total="total" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next, jumper" @size-change="loadData" @current-change="loadData" />
  </el-card>
  <el-dialog v-model="dialogVisible" :title="form.id ? '编辑候选组' : '新增候选组'" width="500px">
    <el-form :model="form" label-width="90px">
      <el-form-item label="组编码"><el-input v-model="form.groupCode" /></el-form-item>
      <el-form-item label="组名称"><el-input v-model="form.groupName" /></el-form-item>
      <el-form-item label="描述"><el-input v-model="form.description" type="textarea" :rows="2" /></el-form-item>
      <el-form-item label="备注"><el-input v-model="form.remark" type="textarea" :rows="2" /></el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="dialogVisible = false">取消</el-button>
      <el-button type="primary" @click="handleSave">确定</el-button>
    </template>
  </el-dialog>
  <el-dialog v-model="memberVisible" :title="'成员管理 - ' + (currentGroup.groupName || '')" width="550px">
    <div style="margin-bottom: 12px; display: flex; gap: 8px;">
      <el-input v-model="newMember.userId" placeholder="用户ID" style="width: 150px" />
      <el-input v-model="newMember.userName" placeholder="用户名" style="width: 150px" />
      <el-button v-if="authStore.hasPermission('flow:candidate-group:manage-members')" type="primary" @click="handleAddMember">添加</el-button>
    </div>
    <div style="margin-bottom: 8px" v-if="members.length && authStore.hasPermission('flow:candidate-group:manage-members')">
      <el-tag v-for="m in members" :key="m" closable style="margin: 0 8px 8px 0" @close="handleRemoveMember(m)">{{ m }}</el-tag>
    </div>
    <el-empty v-else description="暂无成员" :image-size="60" />
  </el-dialog>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { Plus } from '@element-plus/icons-vue'
import { getGroupPage, createGroup, updateGroup, deleteGroup, updateGroupStatus, getGroupMembers, addGroupMember, removeGroupMember } from '@/api/flow'
import { useAuthStore } from '@/stores/auth'

const authStore = useAuthStore()

function operator() {
  return {
    userId: authStore.userInfo?.userId,
    userName: authStore.userInfo?.nickname || authStore.userInfo?.username || ''
  }
}

const loading = ref(false)
const tableData = ref([])
const total = ref(0)
const dialogVisible = ref(false)
const memberVisible = ref(false)
const form = ref({})
const query = ref({ current: 1, size: 10, keyword: '' })
const currentGroup = ref({})
const members = ref([])
const newMember = ref({ userId: '', userName: '' })

async function loadData() {
  loading.value = true
  try {
    const params = { current: query.value.current, size: query.value.size }
    if (query.value.keyword) params.keyword = query.value.keyword
    const res = await getGroupPage(params)
    const data = res.data || {}
    tableData.value = data.records || data.list || []
    total.value = data.total || 0
  } catch (e) {} finally { loading.value = false }
}

function handleSearch() { query.value.current = 1; loadData() }

function openDialog(row) {
  form.value = row ? { ...row } : { groupCode: '', groupName: '', description: '', remark: '' }
  dialogVisible.value = true
}

async function handleSave() {
  try {
    // 后端 create/update 均要求 @RequestParam userId/userName
    const op = operator()
    if (form.value.id) { await updateGroup(form.value.id, form.value, op) } else { await createGroup(form.value, op) }
    ElMessage.success('保存成功'); dialogVisible.value = false; loadData()
  } catch (e) {}
}

async function toggleStatus(row) {
  try { await updateGroupStatus(row.id, row.status === 1 ? 0 : 1); ElMessage.success('操作成功'); loadData() } catch (e) {}
}

async function handleDelete(row) {
  try { await ElMessageBox.confirm('确定删除该候选组？', '提示', { type: 'warning' }); await deleteGroup(row.id); ElMessage.success('删除成功'); loadData() } catch (e) {}
}

async function openMemberDialog(row) {
  currentGroup.value = row
  memberVisible.value = true
  try {
    const res = await getGroupMembers(row.id)
    members.value = res.data || []
  } catch (e) { members.value = [] }
}

async function handleAddMember() {
  if (!newMember.value.userId) { ElMessage.warning('请输入用户ID'); return }
  try {
    // 后端 AddGroupMembersRequest: { groupId, userIds[], userNames{userId:name} }，query 需 userId
    await addGroupMember(
      {
        groupId: currentGroup.value.id,
        userIds: [newMember.value.userId],
        userNames: newMember.value.userName ? { [newMember.value.userId]: newMember.value.userName } : {}
      },
      { userId: authStore.userInfo?.userId }
    )
    ElMessage.success('添加成功')
    const res = await getGroupMembers(currentGroup.value.id)
    members.value = res.data || []
    newMember.value = { userId: '', userName: '' }
  } catch (e) {}
}

async function handleRemoveMember(userId) {
  try {
    // 后端 @RequestParam List<String> userIds（逗号分隔）
    await removeGroupMember(currentGroup.value.id, userId)
    ElMessage.success('移除成功')
    const res = await getGroupMembers(currentGroup.value.id)
    members.value = res.data || []
  } catch (e) {}
}

onMounted(loadData)
</script>

<style scoped>
.card-header { display: flex; justify-content: space-between; align-items: center; font-weight: bold; }
.toolbar { display: flex; gap: 10px; align-items: center; }
.pagination { margin-top: 16px; justify-content: flex-end; display: flex; }
</style>