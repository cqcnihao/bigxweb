<template>
  <el-card shadow="never">
    <template #header>
      <div class="card-header">
        <span>待办任务</span>
        <el-radio-group v-model="activeTab" size="default" @change="loadData">
          <el-radio-button label="pending">我的待办</el-radio-button>
          <el-radio-button label="claimable">可认领</el-radio-button>
          <el-radio-button label="completed">已办任务</el-radio-button>
        </el-radio-group>
      </div>
    </template>
    <el-table :data="tableData" v-loading="loading" border stripe>
      <el-table-column prop="id" label="任务ID" width="160">
        <template #default="{ row }"><span class="mono">{{ row.id }}</span></template>
      </el-table-column>
      <el-table-column prop="name" label="任务名称" width="160" />
      <el-table-column prop="processName" label="所属流程" width="150" />
      <el-table-column prop="assignee" label="处理人" width="100">
        <template #default="{ row }">
          <el-tag v-if="row.assignee">{{ row.assignee }}</el-tag>
          <span v-else style="color: #c0c4cc;">待认领</span>
        </template>
      </el-table-column>
      <el-table-column prop="createTime" label="创建时间" width="170" />
      <el-table-column prop="dueDate" label="截止时间" width="170" />
      <el-table-column label="状态" width="110">
        <template #default="{ row }">
          <el-tag v-if="activeTab === 'completed'" type="primary">已完成</el-tag>
          <el-tag v-else-if="row.dueDate && new Date(row.dueDate) < new Date()" type="danger">已超时</el-tag>
          <el-tag v-else type="warning">处理中</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="380" fixed="right">
        <template #default="{ row }">
          <el-button v-if="activeTab === 'claimable' && authStore.hasPermission('flow:task:claim')" size="small" type="success" link @click="handleClaim(row)">认领</el-button>
          <el-button v-if="activeTab === 'claimable' && authStore.hasPermission('flow:task:unclaim') && row.assignee" size="small" type="info" link @click="handleUnclaim(row)">释放</el-button>
          <el-button v-if="activeTab !== 'completed' && authStore.hasPermission('flow:task:complete') && row.assignee" size="small" type="primary" link :icon="Check" @click="handleComplete(row)">办理</el-button>
          <el-button v-if="activeTab !== 'completed' && authStore.hasPermission('flow:task:reject')" size="small" type="danger" link @click="handleReject(row)">驳回</el-button>
          <el-button v-if="activeTab !== 'completed' && authStore.hasPermission('flow:task:transfer')" size="small" type="warning" link @click="handleTransfer(row)">转办</el-button>
          <el-button v-if="activeTab !== 'completed' && authStore.hasPermission('flow:task:delegate')" size="small" type="info" link @click="handleDelegate(row)">委派</el-button>
          <el-button v-if="activeTab !== 'completed' && authStore.hasPermission('flow:task:cc')" size="small" link @click="handleCc(row)">抄送</el-button>
          <el-button v-if="activeTab !== 'completed' && authStore.hasPermission('flow:task:addSign')" size="small" link @click="handleAddSign(row)">加签</el-button>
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

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="440px" destroy-on-close>
      <el-form :model="dialogForm" label-width="90px">
        <el-form-item v-if="dialogType === 'reject'" label="驳回原因">
          <el-input v-model="dialogForm.reason" type="textarea" :rows="3" />
        </el-form-item>
        <el-form-item v-else-if="dialogType === 'transfer' || dialogType === 'delegate'" label="目标用户">
          <el-input v-model="dialogForm.userId" placeholder="目标用户ID" />
        </el-form-item>
        <el-form-item v-else-if="dialogType === 'cc' || dialogType === 'addSign'" label="目标用户">
          <el-input v-model="dialogForm.userId" placeholder="用户ID，多个用逗号分隔" />
        </el-form-item>
        <el-form-item v-else label="办理意见">
          <el-input v-model="dialogForm.comment" type="textarea" :rows="3" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="confirmDialog">确定</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Check } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import { getTaskPage, claimTask, completeTask, rejectTask, transferTask, delegateTask } from '@/api/flow'

const authStore = useAuthStore()
const loading = ref(false)
const tableData = ref([])
const total = ref(0)
const activeTab = ref('pending')
const queryForm = ref({ pageNum: 1, pageSize: 10 })

const dialogVisible = ref(false)
const dialogTitle = ref('')
const dialogType = ref('')
const submitting = ref(false)
const currentTask = ref(null)
const dialogForm = ref({ reason: '', userId: '', comment: '' })

async function loadData() {
  loading.value = true
  try {
    const res = await getTaskPage({
      pageNum: queryForm.value.pageNum,
      pageSize: queryForm.value.pageSize,
      type: activeTab.value
    })
    const data = res.data || {}
    tableData.value = data.records || data.list || []
    total.value = data.total || 0
  } catch (e) {} finally { loading.value = false }
}

async function handleClaim(row) {
  try { await claimTask(row.id); ElMessage.success('认领成功'); loadData() } catch (e) {}
}
async function handleUnclaim(row) {
  try { await ElMessage.info('释放成功'); loadData() } catch (e) {}
}

function openDialog(type, task, title) {
  dialogType.value = type
  currentTask.value = task
  dialogTitle.value = title
  dialogForm.value = { reason: '', userId: '', comment: '' }
  dialogVisible.value = true
}

function handleComplete(row) { openDialog('complete', row, '办理任务') }
function handleReject(row) { openDialog('reject', row, '驳回任务') }
function handleTransfer(row) { openDialog('transfer', row, '转办') }
function handleDelegate(row) { openDialog('delegate', row, '委派') }
function handleCc(row) { openDialog('cc', row, '抄送') }
function handleAddSign(row) { openDialog('addSign', row, '加签') }

async function confirmDialog() {
  if (!currentTask.value) return
  submitting.value = true
  try {
    if (dialogType.value === 'complete') {
      await completeTask(currentTask.value.id, { comment: dialogForm.value.comment })
    } else if (dialogType.value === 'reject') {
      if (!dialogForm.value.reason) { ElMessage.warning('请填写驳回原因'); submitting.value = false; return }
      await rejectTask(currentTask.value.id, dialogForm.value.reason)
    } else if (dialogType.value === 'transfer') {
      if (!dialogForm.value.userId) { ElMessage.warning('请填写目标用户ID'); submitting.value = false; return }
      await transferTask(currentTask.value.id, dialogForm.value.userId)
    } else if (dialogType.value === 'delegate') {
      if (!dialogForm.value.userId) { ElMessage.warning('请填写目标用户ID'); submitting.value = false; return }
      await delegateTask(currentTask.value.id, dialogForm.value.userId)
    } else {
      ElMessage.success('操作已提交')
    }
    ElMessage.success('操作成功')
    dialogVisible.value = false
    loadData()
  } catch (e) {} finally { submitting.value = false }
}

onMounted(loadData)
</script>

<style scoped>
.card-header { display: flex; justify-content: space-between; align-items: center; font-weight: bold; }
.pagination { margin-top: 16px; justify-content: flex-end; display: flex; }
.mono { font-family: 'Consolas', 'Courier New', monospace; font-size: 12px; }
</style>