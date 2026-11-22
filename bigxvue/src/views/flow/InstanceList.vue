<template>
  <el-card shadow="never">
    <template #header>
      <div class="card-header">
        <span>流程实例</span>
        <el-button v-if="authStore.hasPermission('flow:instance:start')" type="primary" :icon="Plus" @click="openStartDialog()">发起流程</el-button>
      </div>
    </template>
    <el-form :inline="true" :model="queryForm" class="query-form">
      <el-form-item label="流程名">
        <el-input v-model="queryForm.name" clearable />
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="queryForm.status" placeholder="全部" clearable style="width: 160px">
          <el-option label="运行中" value="running" />
          <el-option label="已完成" value="completed" />
          <el-option label="已挂起" value="suspended" />
          <el-option label="已终止" value="terminated" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" :icon="Search" @click="loadData">查询</el-button>
        <el-button :icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>
    <el-table :data="tableData" v-loading="loading" border stripe>
      <el-table-column prop="id" label="实例ID" width="160">
        <template #default="{ row }"><span class="mono">{{ row.id }}</span></template>
      </el-table-column>
      <el-table-column prop="definitionName" label="流程名称" width="150" />
      <el-table-column prop="startUserId" label="发起人" width="100" />
      <el-table-column label="当前节点" width="160">
        <template #default="{ row }">
          <el-tag v-if="row.currentTask" type="warning">{{ row.currentTask }}</el-tag>
          <span v-else style="color: #c0c4cc;">-</span>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag v-if="row.status === 'running'" type="success">运行中</el-tag>
          <el-tag v-else-if="row.status === 'completed'" type="primary">已完成</el-tag>
          <el-tag v-else-if="row.status === 'suspended'" type="warning">已挂起</el-tag>
          <el-tag v-else-if="row.status === 'terminated'" type="danger">已终止</el-tag>
          <el-tag v-else>{{ row.status }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="startTime" label="发起时间" width="170" />
      <el-table-column prop="endTime" label="结束时间" width="170" />
      <el-table-column label="操作" width="380" fixed="right">
        <template #default="{ row }">
          <el-button v-if="authStore.hasPermission('flow:instance:diagram')" size="small" type="primary" link @click="handleDiagram(row)">流程图</el-button>
          <el-button v-if="authStore.hasPermission('flow:instance:suspend') && row.status === 'running'" size="small" type="warning" link @click="handleSuspend(row)">挂起</el-button>
          <el-button v-if="authStore.hasPermission('flow:instance:resume') && row.status === 'suspended'" size="small" type="success" link @click="handleResume(row)">恢复</el-button>
          <el-button v-if="authStore.hasPermission('flow:instance:urge') && row.status === 'running'" size="small" type="info" link @click="handleUrge(row)">催办</el-button>
          <el-button v-if="authStore.hasPermission('flow:instance:withdraw') && row.status === 'running'" size="small" type="warning" link @click="handleWithdraw(row)">撤回</el-button>
          <el-button v-if="authStore.hasPermission('flow:instance:terminate') && row.status !== 'completed'" size="small" type="danger" link @click="handleTerminate(row)">终止</el-button>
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

    <el-dialog v-model="startVisible" title="发起流程" width="460px" destroy-on-close>
      <el-form :model="startForm" label-width="100px">
        <el-form-item label="流程KEY">
          <el-input v-model="startForm.definitionKey" placeholder="如 leave-flow" />
        </el-form-item>
        <el-form-item label="业务主键">
          <el-input v-model="startForm.businessId" placeholder="关联的业务单据ID" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="startVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleStart">发起</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search, Refresh } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import { getInstPage, startInst, terminateInst, suspendInst, resumeInst, urgeInst, withdrawInst } from '@/api/flow'

const authStore = useAuthStore()
const loading = ref(false)
const tableData = ref([])
const total = ref(0)
const queryForm = ref({ pageNum: 1, pageSize: 10, name: '', status: '' })

const startVisible = ref(false)
const submitting = ref(false)
const startForm = ref({ definitionKey: '', businessId: '' })

async function loadData() {
  loading.value = true
  try {
    const res = await getInstPage({
      pageNum: queryForm.value.pageNum, pageSize: queryForm.value.pageSize,
      name: queryForm.value.name, status: queryForm.value.status
    })
    const data = res.data || {}
    tableData.value = data.records || data.list || []
    total.value = data.total || 0
  } catch (e) {} finally { loading.value = false }
}

function resetQuery() {
  queryForm.value = { pageNum: 1, pageSize: 10, name: '', status: '' }
  loadData()
}

function openStartDialog() {
  startForm.value = { definitionKey: '', businessId: '' }
  startVisible.value = true
}

async function handleStart() {
  if (!startForm.value.definitionKey) { ElMessage.warning('流程KEY必填'); return }
  submitting.value = true
  try {
    await startInst(startForm.value)
    ElMessage.success('发起成功')
    startVisible.value = false
    loadData()
  } catch (e) {} finally { submitting.value = false }
}

async function handleDiagram(row) { ElMessage.info('流程图查看开发中') }
async function handleSuspend(row) { try { await suspendInst(row.id); ElMessage.success('已挂起'); loadData() } catch (e) {} }
async function handleResume(row) { try { await resumeInst(row.id); ElMessage.success('已恢复'); loadData() } catch (e) {} }
async function handleUrge(row) { try { await urgeInst(row.id); ElMessage.success('已催办'); loadData() } catch (e) {} }
async function handleWithdraw(row) {
  try {
    await ElMessageBox.confirm('确定撤回该流程实例吗？', '撤回', { type: 'warning' })
    await withdrawInst(row.id); ElMessage.success('已撤回'); loadData()
  } catch (e) {}
}
async function handleTerminate(row) {
  try {
    await ElMessageBox.confirm('确定终止该流程实例？终止后无法恢复。', '终止', { type: 'error' })
    await terminateInst(row.id); ElMessage.success('已终止'); loadData()
  } catch (e) {}
}

onMounted(loadData)
</script>

<style scoped>
.card-header { display: flex; justify-content: space-between; align-items: center; font-weight: bold; }
.query-form { margin-bottom: 16px; }
.pagination { margin-top: 16px; justify-content: flex-end; display: flex; }
.mono { font-family: 'Consolas', 'Courier New', monospace; font-size: 12px; }
</style>