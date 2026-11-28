<template>
  <el-card shadow="never">
    <template #header>
      <div class="card-header">
        <span>流程定义</span>
        <div class="header-actions">
          <el-upload v-if="authStore.hasPermission('flow:definition:create')" :show-file-list="false" accept=".bpmn,.bpmn20.xml,.xml" :before-upload="handleBpmnUpload">
            <el-button type="success" :icon="Upload">导入 BPMN</el-button>
          </el-upload>
          <el-button v-if="authStore.hasPermission('flow:definition:create')" type="primary" :icon="Plus" @click="openDialog()">新建定义</el-button>
          <el-button v-if="selection.length && authStore.hasPermission('flow:definition:delete')" type="danger" :icon="Delete" @click="handleBatchDelete">批量删除({{ selection.length }})</el-button>
        </div>
      </div>
    </template>
    <el-form :inline="true" :model="queryForm" class="query-form">
      <el-form-item label="名称"><el-input v-model="queryForm.name" clearable /></el-form-item>
      <el-form-item>
        <el-button type="primary" :icon="Search" @click="loadData">查询</el-button>
        <el-button :icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>
    <el-table :data="tableData" v-loading="loading" border stripe @selection-change="rows => selection = rows">
      <el-table-column type="selection" width="42" />
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="name" label="流程名称" width="180">
        <template #default="{ row }">{{ row.name || row.flowName }}</template>
      </el-table-column>
      <el-table-column label="流程KEY" width="160">
        <template #default="{ row }"><span class="mono">{{ row.key || row.flowCode }}</span></template>
      </el-table-column>
      <el-table-column prop="version" label="版本" width="80" />
      <el-table-column prop="category" label="分类" width="120" />
      <el-table-column label="状态" width="110">
        <template #default="{ row }">
          <el-tag v-if="row.status === 'published' || row.status === 1" type="success">已发布</el-tag>
          <el-tag v-else-if="row.status === 'draft' || row.status === 0" type="info">草稿</el-tag>
          <el-tag v-else-if="row.status === 'suspended' || row.status === 2" type="warning">已挂起</el-tag>
          <el-tag v-else type="info">{{ row.status }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="deployTime" label="发布时间" width="170" />
      <el-table-column label="操作" width="480" fixed="right">
        <template #default="{ row }">
          <div class="op-cell">
            <el-button class="op-btn" size="small" type="primary" link @click="handleViewDiagram(row)">流程图</el-button>
            <el-button class="op-btn" size="small" type="primary" link @click="handleViewXml(row)">BPMN</el-button>
            <el-button class="op-btn" size="small" type="primary" link @click="router.push('/flow/modeler?id=' + row.id)">设计</el-button>
            <el-button v-if="authStore.hasPermission('flow:definition:update')" class="op-btn" size="small" type="primary" link :icon="Edit" @click="openDialog(row)">编辑</el-button>
            <el-button v-if="authStore.hasPermission('flow:definition:create')" class="op-btn" size="small" link @click="handleClone(row)">克隆</el-button>
            <el-button v-if="authStore.hasPermission('flow:definition:publish') && row.status !== 'published'" class="op-btn" size="small" type="success" link :icon="Check" @click="handlePublish(row)">发布</el-button>
            <el-button v-if="authStore.hasPermission('flow:definition:suspend') && row.status === 'published'" class="op-btn" size="small" type="warning" link @click="handleSuspend(row)">挂起</el-button>
            <el-button v-if="authStore.hasPermission('flow:definition:resume') && row.status === 'suspended'" class="op-btn" size="small" type="success" link @click="handleResume(row)">恢复</el-button>
            <el-button v-if="authStore.hasPermission('flow:definition:delete')" class="op-btn" size="small" type="danger" link :icon="Delete" @click="handleDelete(row)">删除</el-button>
          </div>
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

    <el-dialog v-model="dialogVisible" :title="isEdit ? '编辑流程' : '新建流程'" width="520px" destroy-on-close>
      <el-form :model="formData" label-width="90px">
        <el-form-item label="流程名称"><el-input v-model="formData.name" /></el-form-item>
        <el-form-item label="流程KEY"><el-input v-model="formData.key" placeholder="如 leave-flow" /></el-form-item>
        <el-form-item label="分类"><el-input v-model="formData.category" placeholder="如 OA / 审批" /></el-form-item>
        <el-form-item label="描述"><el-input v-model="formData.description" type="textarea" :rows="3" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleSubmit">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="cloneVisible" title="克隆流程定义为草稿" width="460px" destroy-on-close>
      <el-form label-width="90px">
        <el-form-item label="新名称"><el-input v-model="cloneForm.newFlowName" /></el-form-item>
        <el-form-item label="新KEY"><el-input v-model="cloneForm.newFlowCode" placeholder="新流程KEY（全局唯一）" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="cloneVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="confirmClone">克隆</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="diagramVisible" title="流程图预览" width="960px" destroy-on-close top="5vh">
      <BpmnDiagram :diagram="diagramData" :loading="diagramLoading" />
    </el-dialog>

    <el-dialog v-model="xmlVisible" :title="'BPMN XML - ' + (xmlRow?.name || xmlRow?.flowName || '')" width="900px" destroy-on-close top="5vh">
      <div style="margin-bottom: 8px">
        <el-button size="small" :icon="Download" @click="handleDownloadXml">下载 XML</el-button>
      </div>
      <el-input v-model="xmlContent" type="textarea" :rows="22" readonly class="xml-view" />
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { Plus, Search, Refresh, Edit, Delete, Check, Upload, Download } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import BpmnDiagram from '@/components/flow/BpmnDiagram.vue'
import {
  getDefPage, createDef, updateDef, deleteDef, publishDef, suspendDef, resumeDef,
  uploadBpmn, cloneDef, batchDeleteDef, getDeployedBpmnXml, downloadDeployedBpmn
} from '@/api/flow'

const authStore = useAuthStore()
const router = useRouter()
const loading = ref(false)
const tableData = ref([])
const total = ref(0)
const selection = ref([])
const queryForm = ref({ current: 1, size: 10, name: '' })

const dialogVisible = ref(false)
const isEdit = ref(false)
const submitting = ref(false)
const formData = ref({ id: null, name: '', key: '', category: '', description: '' })

const cloneVisible = ref(false)
const cloneForm = ref({ id: null, newFlowName: '', newFlowCode: '' })

const diagramVisible = ref(false)
const diagramLoading = ref(false)
const diagramData = ref({})

const xmlVisible = ref(false)
const xmlContent = ref('')
const xmlRow = ref(null)

async function loadData() {
  loading.value = true
  try {
    const res = await getDefPage({ current: queryForm.value.current, size: queryForm.value.size, flowName: queryForm.value.name || undefined })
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
  isEdit.value = !!row
  if (row) {
    formData.value = {
      id: row.id, name: row.name || row.flowName, key: row.key || row.flowCode,
      category: row.category || '', description: row.description || ''
    }
  } else {
    formData.value = { id: null, name: '', key: '', category: '', description: '' }
  }
  dialogVisible.value = true
}

async function handleSubmit() {
  if (!formData.value.name || !formData.value.key) {
    ElMessage.warning('名称和KEY必填')
    return
  }
  submitting.value = true
  try {
    if (isEdit.value) {
      await updateDef(formData.value.id, formData.value)
      ElMessage.success('保存成功')
    } else {
      await createDef(formData.value)
      ElMessage.success('创建成功')
    }
    dialogVisible.value = false
    loadData()
  } catch (e) {} finally { submitting.value = false }
}

async function handleBpmnUpload(file) {
  try {
    await uploadBpmn(file)
    ElMessage.success('BPMN 导入成功')
    loadData()
  } catch (e) {}
  return false // 阻止 el-upload 自动上传
}

function handleClone(row) {
  cloneForm.value = {
    id: row.id,
    newFlowName: (row.name || row.flowName || '') + '-副本',
    newFlowCode: (row.key || row.flowCode || '') + '-copy'
  }
  cloneVisible.value = true
}
async function confirmClone() {
  const f = cloneForm.value
  if (!f.newFlowName || !f.newFlowCode) { ElMessage.warning('新名称和新KEY必填'); return }
  submitting.value = true
  try {
    await cloneDef(f.id, { newFlowName: f.newFlowName, newFlowCode: f.newFlowCode })
    ElMessage.success('克隆成功')
    cloneVisible.value = false
    loadData()
  } catch (e) {} finally { submitting.value = false }
}

async function handleBatchDelete() {
  try {
    await ElMessageBox.confirm('确定删除选中的 ' + selection.value.length + ' 个流程定义？', '批量删除', { type: 'warning' })
    const res = await batchDeleteDef(selection.value.map(r => r.id))
    ElMessage.success('已删除 ' + (res.data ?? selection.value.length) + ' 个')
    loadData()
  } catch (e) {}
}

async function handleViewDiagram(row) {
  diagramVisible.value = true
  diagramLoading.value = true
  diagramData.value = {}
  try {
    const res = await getDeployedBpmnXml(row.id)
    diagramData.value = { bpmnXml: res.data }
  } catch (e) {} finally { diagramLoading.value = false }
}

async function handleViewXml(row) {
  xmlRow.value = row
  xmlVisible.value = true
  xmlContent.value = '加载中...'
  try {
    const res = await getDeployedBpmnXml(row.id)
    xmlContent.value = res.data
  } catch (e) {
    xmlContent.value = ''
  }
}
async function handleDownloadXml() {
  try {
    const res = await downloadDeployedBpmn(xmlRow.value.id)
    const url = URL.createObjectURL(new Blob([res.data], { type: 'application/xml' }))
    const a = document.createElement('a')
    a.href = url
    a.download = 'process-' + xmlRow.value.id + '.bpmn20.xml'
    a.click()
    URL.revokeObjectURL(url)
  } catch (e) {}
}

async function handlePublish(row) {
  try {
    await ElMessageBox.confirm('发布后流程定义将生效，确定发布吗？', '发布流程', { type: 'warning' })
    await publishDef(row.id)
    ElMessage.success('发布成功')
    loadData()
  } catch (e) {}
}
async function handleSuspend(row) {
  try { await suspendDef(row.id); ElMessage.success('已挂起'); loadData() } catch (e) {}
}
async function handleResume(row) {
  try { await resumeDef(row.id); ElMessage.success('已恢复'); loadData() } catch (e) {}
}
async function handleDelete(row) {
  try {
    await ElMessageBox.confirm('确定删除该流程定义？正在运行的实例不受影响。', '删除', { type: 'warning' })
    await deleteDef(row.id)
    ElMessage.success('删除成功')
    loadData()
  } catch (e) {}
}

onMounted(loadData)
</script>

<style scoped>
.card-header { display: flex; justify-content: space-between; align-items: center; font-weight: bold; gap: 8px; }
.header-actions { display: flex; align-items: center; gap: 8px; }
.query-form { margin-bottom: 16px; }
.pagination { margin-top: 16px; justify-content: flex-end; display: flex; }
.mono { font-family: 'Consolas', 'Courier New', monospace; color: #409EFF; }
.op-cell { display: flex; flex-wrap: wrap; align-items: center; gap: 4px 2px; }
.op-btn { margin: 0; padding: 0 3px; height: 22px; }
.xml-view :deep(textarea) { font-family: 'Consolas', 'Courier New', monospace; font-size: 12px; }
</style>
