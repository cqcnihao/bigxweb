<template>
  <el-card shadow="never">
    <template #header>
      <div class="card-header">
        <span>定时任务</span>
        <el-button v-if="authStore.hasPermission('quartz:job:create')" type="primary" :icon="Plus" @click="openDialog()">新增任务</el-button>
      </div>
    </template>

    <el-form :inline="true" :model="queryForm" class="query-form">
      <el-form-item label="名称">
        <el-input v-model="queryForm.name" clearable placeholder="任务名称 / 调用目标" />
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="queryForm.status" placeholder="全部" clearable style="width: 140px">
          <el-option label="运行中" :value="1" />
          <el-option label="已暂停" :value="0" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" :icon="Search" @click="loadData">查询</el-button>
        <el-button :icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <el-table :data="tableData" v-loading="loading" border stripe>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="jobName" label="任务名称" width="160" />
      <el-table-column prop="jobGroup" label="分组" width="100" />
      <el-table-column prop="invokeTarget" label="调用目标" min-width="200">
        <template #default="{ row }"><span class="mono">{{ row.invokeTarget }}</span></template>
      </el-table-column>
      <el-table-column prop="cronExpression" label="Cron 表达式" width="140">
        <template #default="{ row }"><span class="mono">{{ row.cronExpression }}</span></template>
      </el-table-column>
      <el-table-column prop="misfirePolicy" label="错失策略" width="110" />
      <el-table-column label="并发" width="80">
        <template #default="{ row }">
          <el-tag :type="row.concurrent === 1 ? 'warning' : 'success'" size="small">
            {{ row.concurrent === 1 ? '允许' : '禁止' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
            {{ row.status === 1 ? '运行中' : '已暂停' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="lastRunTime" label="上次执行" width="170" />
      <el-table-column prop="nextRunTime" label="下次执行" width="170" />
      <el-table-column label="操作" width="330" fixed="right">
        <template #default="{ row }">
          <el-button v-if="authStore.hasPermission('quartz:job:update')" size="small" type="primary" link :icon="Edit" @click="openDialog(row)">编辑</el-button>
          <el-button v-if="authStore.hasPermission('quartz:job:trigger')" size="small" type="warning" link @click="handleTrigger(row)">立即执行</el-button>
          <el-button v-if="authStore.hasPermission('quartz:job:pause') && row.status === 1" size="small" type="info" link @click="handlePause(row)">暂停</el-button>
          <el-button v-if="authStore.hasPermission('quartz:job:resume') && row.status === 0" size="small" type="success" link @click="handleResume(row)">恢复</el-button>
          <el-button v-if="authStore.hasPermission('quartz:job:delete')" size="small" type="danger" link :icon="Delete" @click="handleDelete(row)">删除</el-button>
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

    <el-dialog v-model="dialogVisible" :title="isEdit ? '编辑定时任务' : '新增定时任务'" width="560px" destroy-on-close>
      <el-form :model="formData" label-width="110px">
        <el-form-item label="任务名称" required>
          <el-input v-model="formData.jobName" placeholder="如：demoHelloWorld" :disabled="isEdit" />
        </el-form-item>
        <el-form-item label="分组">
          <el-input v-model="formData.jobGroup" placeholder="DEFAULT" />
        </el-form-item>
        <el-form-item label="调用目标" required>
          <el-input v-model="formData.invokeTarget" placeholder="beanName#methodName(args)" />
          <div class="form-tip">示例：demoTaskBean#helloWorld() 或 demoTaskBean#ping("test", 5)</div>
        </el-form-item>
        <el-form-item label="Cron表达式" required>
          <el-input v-model="formData.cronExpression" placeholder="如：0 0/5 * * * ?">
            <template #append>
              <el-button @click="openCronEditor">选择模式</el-button>
            </template>
          </el-input>
          <div class="form-tip">可手动输入，或点“选择模式”用可视化方式生成</div>
        </el-form-item>
        <el-form-item label="错失策略">
          <el-select v-model="formData.misfirePolicy" style="width: 100%">
            <el-option label="立即执行一次" value="立即执行一次" />
            <el-option label="放弃执行" value="放弃执行" />
            <el-option label="忽略并继续" value="忽略并继续" />
          </el-select>
        </el-form-item>
        <el-form-item label="并发策略">
          <el-select v-model="formData.concurrent" style="width: 100%">
            <el-option label="允许并发执行" :value="1" />
            <el-option label="禁止并发（@DisallowConcurrentExecution）" :value="0" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="formData.status" :active-value="1" :inactive-value="0" active-text="运行中" inactive-text="暂停" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="formData.remark" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleSubmit">提交</el-button>
      </template>
    </el-dialog>

    <CronEditor v-model="cronEditorVisible" :cron="formData.cronExpression" @confirm="onCronConfirm" />
  </el-card>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { Plus, Search, Refresh, Edit, Delete } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import CronEditor from '@/components/CronEditor.vue'
import { getJobPage, createJob, updateJob, deleteJob, pauseJob, resumeJob, triggerJob } from '@/api/quartz'

const authStore = useAuthStore()
const loading = ref(false)
const tableData = ref([])
const total = ref(0)
const queryForm = ref({ current: 1, size: 10, name: '', status: null })

const dialogVisible = ref(false)
const isEdit = ref(false)
const submitting = ref(false)
const cronEditorVisible = ref(false)
const formData = ref({
  id: null, jobName: '', jobGroup: 'DEFAULT', invokeTarget: '',
  cronExpression: '', misfirePolicy: '立即执行一次', concurrent: 0,
  status: 1, remark: ''
})

async function loadData() {
  loading.value = true
  try {
    const res = await getJobPage({
      current: queryForm.value.current, size: queryForm.value.size,
      jobName: queryForm.value.name, status: queryForm.value.status
    })
    const data = res.data || {}
    tableData.value = data.records || data.list || []
    total.value = data.total || 0
  } catch (e) {} finally { loading.value = false }
}

function resetQuery() {
  queryForm.value = { current: 1, size: 10, name: '', status: null }
  loadData()
}

function openCronEditor() {
  cronEditorVisible.value = true
}

function onCronConfirm(cron) {
  formData.value.cronExpression = cron
}

function openDialog(row) {
  isEdit.value = !!row
  if (row) {
    formData.value = {
      id: row.id, jobName: row.jobName, jobGroup: row.jobGroup || 'DEFAULT',
      invokeTarget: row.invokeTarget, cronExpression: row.cronExpression,
      misfirePolicy: row.misfirePolicy || '立即执行一次',
      concurrent: row.concurrent ?? 0, status: row.status ?? 1, remark: row.remark || ''
    }
  } else {
    formData.value = {
      id: null, jobName: '', jobGroup: 'DEFAULT', invokeTarget: '',
      cronExpression: '', misfirePolicy: '立即执行一次', concurrent: 0, status: 1, remark: ''
    }
  }
  dialogVisible.value = true
}

async function handleSubmit() {
  if (!formData.value.jobName || !formData.value.invokeTarget || !formData.value.cronExpression) {
    ElMessage.warning('任务名称、调用目标、Cron 表达式必填！')
    return
  }
  submitting.value = true
  try {
    if (isEdit.value) {
      await updateJob(formData.value); ElMessage.success('更新成功')
    } else {
      await createJob(formData.value); ElMessage.success('新增成功')
    }
    dialogVisible.value = false; loadData()
  } catch (e) {} finally { submitting.value = false }
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm('确定删除任务 "' + row.jobName + '" 吗？', '删除', { type: 'warning' })
    await deleteJob(row.id); ElMessage.success('删除成功'); loadData()
  } catch (e) {}
}
async function handlePause(row) { try { await pauseJob(row.id); ElMessage.success('已暂停'); loadData() } catch (e) {} }
async function handleResume(row) { try { await resumeJob(row.id); ElMessage.success('已恢复'); loadData() } catch (e) {} }
async function handleTrigger(row) {
  try {
    await ElMessageBox.confirm('立即触发一次任务？', '立即执行', { type: 'warning' })
    await triggerJob(row.id); ElMessage.success('已触发'); loadData()
  } catch (e) {}
}

onMounted(loadData)
</script>

<style scoped>
.card-header { display: flex; justify-content: space-between; align-items: center; font-weight: bold; }
.query-form { margin-bottom: 16px; }
.pagination { margin-top: 16px; justify-content: flex-end; display: flex; }
.mono { font-family: 'Consolas', 'Courier New', monospace; font-size: 12px; color: #409EFF; }
.form-tip { font-size: 12px; color: #909399; line-height: 1.4; margin-top: 2px; }
</style>