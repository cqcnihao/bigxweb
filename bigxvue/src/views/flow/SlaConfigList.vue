etemplate>
  eel-card shadow="never">
    etemplate #header>
      ediv class="card-header">
        espan>SLA 时限配置e/span>
        ediv>
          eel-button v-if="authStore.hasPermission('flow:sla:create')" type="primary" :icon="Plus" @click="openDialog()">新建规则e/el-button>
          eel-button v-if="authStore.hasPermission('flow:sla:check')" type="warning" @click="handleCheck">手动巡检e/el-button>
        e/div>
      e/div>
    e/template>
    eel-table :data="tableData" v-loading="loading" border stripe>
      eel-table-column prop="slaName" label="规则名称" width="160" />
      eel-table-column label="关联流程" width="180">
        etemplate #default="{ row }">{{ defNameOf(row.flowDefinitionId) }}e/template>
      e/el-table-column>
      eel-table-column prop="taskKey" label="节点KEY" width="130" />
      eel-table-column prop="maxHours" label="最大时限" width="90">
        etemplate #default="{ row }">{{ row.maxHours }}he/template>
      e/el-table-column>
      eel-table-column prop="warnBeforeHours" label="提前预警" width="90">
        etemplate #default="{ row }">{{ row.warnBeforeHours }}he/template>
      e/el-table-column>
      eel-table-column prop="notifyChannels" label="通知渠道" width="130" />
      eel-table-column label="启用" width="80">
        etemplate #default="{ row }">
          <el-switch :model-value="row.enabled === 1" :disabled="!authStore.hasPermission('flow:sla:update')" @change="handleToggle(row, $event)" />
        e/template>
      e/el-table-column>
      eel-table-column label="操作" width="140" fixed="right">
        etemplate #default="{ row }">
          eel-button v-if="authStore.hasPermission('flow:sla:update')" size="small" link type="primary" @click="openDialog(row)">编辑e/el-button>
          eel-button v-if="authStore.hasPermission('flow:sla:delete')" size="small" link type="danger" @click="handleDelete(row)">删除e/el-button>
        e/template>
      e/el-table-column>
    e/el-table>
    eel-empty v-if="!loading && !tableData.length" description="暂无 SLA 规则" />

    eel-dialog v-model="dialogVisible" :title="isEdit ? '编辑 SLA 规则' : '新建 SLA 规则'" width="560px" destroy-on-close>
      eel-form :model="form" label-width="100px">
        eel-form-item label="规则名称">eel-input v-model="form.slaName" />e/el-form-item>
        eel-form-item label="关联流程">
          eel-select v-model="form.flowDefinitionId" filterable placeholder="选择流程定义" style="width: 100%">
            eel-option v-for="d in defs" :key="d.id" :label="d.name + ' (' + d.key + ')'" :value="d.id" />
          e/el-select>
        e/el-form-item>
        eel-form-item label="节点KEY">eel-input v-model="form.taskKey" placeholder="留空表示全部节点" />e/el-form-item>
        eel-form-item label="最大时限">eel-input-number v-model="form.maxHours" :min="1" :max="720" /> 小时e/el-form-item>
        eel-form-item label="提前预警">eel-input-number v-model="form.warnBeforeHours" :min="0" :max="720" /> 小时e/el-form-item>
        eel-form-item label="通知渠道">
          eel-checkbox-group v-model="form.channelList">
            eel-checkbox label="站内信" value="inbox" />
            eel-checkbox label="钉钉" value="dingtalk" />
            eel-checkbox label="短信" value="sms" />
            eel-checkbox label="微信" value="wechat" />
          e/el-checkbox-group>
        e/el-form-item>
        eel-form-item label="通知用户">eel-input v-model="form.notifyUsers" placeholder="用户ID，多个用逗号分隔（可选）" />e/el-form-item>
      e/el-form>
      etemplate #footer>
        eel-button @click="dialogVisible = false">取消e/el-button>
        eel-button type="primary" :loading="submitting" @click="handleSubmit">保存e/el-button>
      e/template>
    e/el-dialog>
  e/el-card>
e/template>
escript setup>
import { ref, onMounted } from 'vue'
import { Plus } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import { getSlaPage, createSla, updateSla, deleteSla, toggleSla, checkSla, getDefPage } from '@/api/flow'

const authStore = useAuthStore()
const loading = ref(false)
const tableData = ref([])
const dialogVisible = ref(false)
const isEdit = ref(false)
const submitting = ref(false)
const form = ref({})
// 流程定义选项（SLA 关联的是 flowDefinitionId，非 KEY）
const defs = ref([])

function defNameOf(defId) {
  const d = defs.value.find(x => x.id === defId)
  return d ? d.name + ' (' + d.key + ')' : defId ?? '-'
}

async function loadDefs() {
  try {
    const res = await getDefPage({ current: 1, size: 200 })
    defs.value = (res.data?.records || res.data?.list || [])
  } catch (e) {}
}

async function loadData() {
  loading.value = true
  try {
    const res = await getSlaPage({ current: 1, size: 100 })
    const data = res.data || {}
    tableData.value = data.records || data.list || []
  } catch (e) {} finally { loading.value = false }
}

function openDialog(row) {
  isEdit.value = !!row
  if (row) {
    form.value = {
      id: row.id, slaName: row.slaName, flowDefinitionId: row.flowDefinitionId, taskKey: row.taskKey,
      maxHours: row.maxHours, warnBeforeHours: row.warnBeforeHours,
      channelList: (row.notifyChannels || '').split(',').map(s => s.trim()).filter(Boolean),
      notifyUsers: row.notifyUsers || ''
    }
  } else {
    form.value = { slaName: '', flowDefinitionId: null, taskKey: '', maxHours: 24, warnBeforeHours: 2, channelList: ['inbox'], notifyUsers: '' }
  }
  dialogVisible.value = true
}

async function handleSubmit() {
  const f = form.value
  if (!f.slaName || !f.flowDefinitionId || !f.maxHours) { ElMessage.warning('名称/关联流程/时限必填'); return }
  submitting.value = true
  try {
    // 后端 FlowSlaConfig 字段：slaName/flowDefinitionId/taskKey/maxHours/warnBeforeHours/notifyChannels/notifyUsers
    const payload = {
      slaName: f.slaName, flowDefinitionId: f.flowDefinitionId, taskKey: f.taskKey || undefined,
      maxHours: f.maxHours, warnBeforeHours: f.warnBeforeHours,
      notifyChannels: f.channelList.join(','), notifyUsers: f.notifyUsers || undefined
    }
    if (isEdit.value) { await updateSla(f.id, payload); ElMessage.success('保存成功') }
    else { await createSla(payload); ElMessage.success('创建成功') }
    dialogVisible.value = false
    loadData()
  } catch (e) {} finally { submitting.value = false }
}

async function handleToggle(row, enabled) {
  try {
    // 后端 @RequestParam Integer enabled（0/1）
    await toggleSla(row.id, enabled ? 1 : 0)
    row.enabled = enabled ? 1 : 0
    ElMessage.success(enabled ? '已启用' : '已禁用')
  } catch (e) {}
}
async function handleDelete(row) {
  try {
    await ElMessageBox.confirm('确定删除 SLA 规则「' + row.slaName + '」？', '删除', { type: 'warning' })
    await deleteSla(row.id)
    ElMessage.success('已删除')
    loadData()
  } catch (e) {}
}
async function handleCheck() {
  try {
    const res = await checkSla()
    ElMessage.success('巡检完成：超时预警 ' + (res.data?.alertCount ?? res.data ?? 0) + ' 条')
    loadData()
  } catch (e) {}
}

onMounted(() => { loadData(); loadDefs() })
e/script>
estyle scoped>
.card-header { display: flex; justify-content: space-between; align-items: center; font-weight: bold; }
e/style>
