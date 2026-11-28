<template>
  <el-card shadow="never">
    <template #header>
      <div class="card-header">
        <span>流程角色授权</span>
        <div>
          <el-input v-model="newUserId" placeholder="用户ID" style="width: 130px" size="small" />
          <el-select v-model="newRole" placeholder="选择角色" size="small" style="width: 160px">
            <el-option v-for="r in roles" :key="r.code" :label="r.roleName + '（' + r.code + '）'" :value="r.code" />
          </el-select>
          <el-button v-if="authStore.hasPermission('flow:role:assign')" size="small" type="primary" :icon="Plus" @click="handleAssign">授权</el-button>
        </div>
      </div>
    </template>
    <el-table :data="roles" v-loading="loading" border stripe>
      <el-table-column prop="roleName" label="角色" width="180" />
      <el-table-column prop="code" label="编码" width="160">
        <template #default="{ row }"><span class="mono">{{ row.code }}</span></template>
      </el-table-column>
      <el-table-column prop="description" label="说明" min-width="200" />
      <el-table-column label="成员数" width="90">
        <template #default="{ row }">{{ memberCountOf(row.code) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="160" fixed="right">
        <template #default="{ row }">
          <el-button size="small" type="primary" link @click="viewUsers(row)">查看成员</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-drawer v-model="usersVisible" :title="'角色成员 - ' + (currentRole?.roleName || '')" size="520px">
      <div style="margin-bottom: 10px; display: flex; gap: 8px; justify-content: flex-end">
        <el-input v-model="revokeUserId" placeholder="用户ID" size="small" style="width: 130px" />
        <el-button v-if="authStore.hasPermission('flow:role:assign')" size="small" type="primary" @click="handleAddUser">加入</el-button>
        <el-button v-if="authStore.hasPermission('flow:role:assign')" size="small" type="danger" @click="handleRevoke">移出</el-button>
      </div>
      <div v-loading="usersLoading">
        <!-- 后端 /roles/{userId} 返回 List<String>（纯用户ID） -->
        <div v-if="roleUsers.length" style="margin-bottom: 8px">
          <el-tag v-for="u in roleUsers" :key="u" closable style="margin: 0 8px 8px 0" @close="handleRevokeUser(u)">{{ u }}</el-tag>
        </div>
        <el-empty v-else-if="!usersLoading" description="该角色暂无成员" :image-size="60" />
      </div>
    </el-drawer>
  </el-card>
</template>
<script setup>
import { ref, onMounted } from 'vue'
import { Plus } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import { getAvailableRoles, getUsersOfRole, assignRole, revokeRole } from '@/api/flow'

const authStore = useAuthStore()
const loading = ref(false)
const roles = ref([])
const memberCount = ref({})  // code -> List<String>（用户ID）

const usersVisible = ref(false)
const usersLoading = ref(false)
const currentRole = ref(null)
const roleUsers = ref([])
const newUserId = ref('')
const newRole = ref('')
const revokeUserId = ref('')

async function loadData() {
  loading.value = true
  try {
    const res = await getAvailableRoles()
    roles.value = res.data || []
    // 并发拉取各角色成员以显示数量
    for (const r of roles.value) {
      try {
        const u = await getUsersOfRole(r.code)
        memberCount.value[r.code] = u.data || []
      } catch (e) { memberCount.value[r.code] = [] }
    }
  } catch (e) {} finally { loading.value = false }
}

function memberCountOf(code) {
  return (memberCount.value[code] || []).length
}

async function viewUsers(row) {
  currentRole.value = row
  usersVisible.value = true
  usersLoading.value = true
  try {
    const res = await getUsersOfRole(row.code)
    roleUsers.value = res.data || []
  } catch (e) {} finally { usersLoading.value = false }
}

async function handleAssign() {
  if (!newUserId.value || !newRole.value) { ElMessage.warning('请填写用户ID并选择角色'); return }
  try {
    await assignRole(newUserId.value, newRole.value)
    ElMessage.success('授权成功')
    loadData()
  } catch (e) {}
}
async function handleAddUser() {
  if (!revokeUserId.value || !currentRole.value) { ElMessage.warning('请填写用户ID'); return }
  try {
    await assignRole(revokeUserId.value, currentRole.value.code)
    ElMessage.success('已加入')
    viewUsers(currentRole.value)
    loadData()
  } catch (e) {}
}
async function handleRevoke() {
  if (!revokeUserId.value || !currentRole.value) { ElMessage.warning('请填写用户ID'); return }
  await handleRevokeUser(revokeUserId.value)
}

async function handleRevokeUser(userId) {
  try {
    await ElMessageBox.confirm('确定将用户 ' + userId + ' 移出角色「' + currentRole.value.roleName + '」？', '移出', { type: 'warning' })
    await revokeRole(userId, currentRole.value.code)
    ElMessage.success('已移出')
    revokeUserId.value = ''
    viewUsers(currentRole.value)
    loadData()
  } catch (e) {}
}

onMounted(loadData)
</script>

<style scoped>
.card-header { display: flex; justify-content: space-between; align-items: center; font-weight: bold; gap: 8px; }
.mono { font-family: 'Consolas', 'Courier New', monospace; font-size: 12px; }
</style>

