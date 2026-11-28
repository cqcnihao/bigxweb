<template>
  <div class="modeler-page">
    <!-- 工具栏 -->
    <div class="toolbar">
      <el-button :icon="Plus" @click="newDiagram">新建</el-button>
      <el-select v-model="selectedDefId" placeholder="打开已有定义" filterable clearable style="width: 240px" @change="openDefinition">
        <el-option v-for="d in defOptions" :key="d.id" :label="`${d.flowName || d.flowCode} (#${d.id})`" :value="d.id" />
      </el-select>
      <el-upload :show-file-list="false" accept=".xml,.bpmn,.bpmn20" :auto-upload="false" :on-change="importLocal">
        <el-button :icon="FolderOpened">导入文件</el-button>
      </el-upload>
      <el-button v-if="authStore.hasPermission('flow:definition:create')" type="primary" :icon="Finished" @click="saveVisible = true">保存为流程定义</el-button>
      <el-button :icon="Download" @click="exportXml">导出 XML</el-button>
      <span v-if="dirty" class="dirty-hint">● 有未保存修改</span>
    </div>

    <!-- 画布 + 属性面板 -->
    <div class="modeler-body">
      <div ref="canvasRef" class="canvas"></div>
      <div ref="propsRef" class="properties"></div>
    </div>

    <!-- 保存弹窗 -->
    <el-dialog v-model="saveVisible" title="保存流程定义" width="480px" :close-on-click-modal="false">
      <el-form :model="saveForm" label-width="90px">
        <el-form-item label="流程编码" required>
          <el-input v-model="saveForm.flowCode" placeholder="如 leaveApproval（BPMN process id）" />
        </el-form-item>
        <el-form-item label="流程名称" required>
          <el-input v-model="saveForm.flowName" placeholder="如 请假审批流程" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="saveVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="doSave">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount } from 'vue'
import { useRoute } from 'vue-router'
import { Plus, FolderOpened, Finished, Download } from '@element-plus/icons-vue'
import Modeler from 'bpmn-js/lib/Modeler'
import { BpmnPropertiesPanelModule, BpmnPropertiesProviderModule } from 'bpmn-js-properties-panel'
import { is } from 'bpmn-js/lib/util/ModelUtil'
import { Group, TextFieldEntry } from '@bpmn-io/properties-panel'
import { useService } from 'bpmn-js-properties-panel'
import flowableModdle from '@/utils/flowable-moddle.json'
import { getDefPage, getDeployedBpmnXml, uploadBpmn } from '@/api/flow'
import { useAuthStore } from '@/stores/auth'

import 'bpmn-js/dist/assets/diagram-js.css'
import 'bpmn-js/dist/assets/bpmn-js.css'
import 'bpmn-js/dist/assets/bpmn-font/css/bpmn.css'
import '@bpmn-io/properties-panel/dist/assets/properties-panel.css'

const route = useRoute()
const authStore = useAuthStore()

const canvasRef = ref(null)
const propsRef = ref(null)
const dirty = ref(false)
const saving = ref(false)
const saveVisible = ref(false)
const selectedDefId = ref(null)
const defOptions = ref([])
const saveForm = ref({ flowCode: '', flowName: '' })

let modeler = null

/* ---------- Flowable 扩展属性组（办理人/候选组/表单等，写 flowable: 命名空间） ---------- */

function makeTextEntry(id, label, prop) {
  return function Entry(props) {
    const { element } = props
    const modeling = useService('modeling')
    const debounce = useService('debounce')
    const getValue = () => element.businessObject.get(prop) || ''
    const setValue = (v) => modeling.updateProperties(element, { [prop]: v || undefined })
    return TextFieldEntry({ element, id, label, getValue, setValue, debounce })
  }
}

function getFlowableGroup(element) {
  const entries = []

  // 用户任务：办理人/候选/表单/到期/优先级
  if (is(element, 'bpmn:UserTask')) {
    entries.push(
      { id: 'faAssignee', component: makeTextEntry('faAssignee', '办理人 (assignee)', 'flowable:assignee') },
      { id: 'faCandidateUsers', component: makeTextEntry('faCandidateUsers', '候选用户 (逗号分隔)', 'flowable:candidateUsers') },
      { id: 'faCandidateGroups', component: makeTextEntry('faCandidateGroups', '候选组 (逗号分隔)', 'flowable:candidateGroups') },
      { id: 'faFormKey', component: makeTextEntry('faFormKey', '表单 Key (formKey)', 'flowable:formKey') },
      { id: 'faDueDate', component: makeTextEntry('faDueDate', '到期时间 (dueDate)', 'flowable:dueDate') },
      { id: 'faPriority', component: makeTextEntry('faPriority', '优先级 (priority)', 'flowable:priority') }
    )
  }

  // 服务任务：Java 类 / 表达式 / 委托表达式
  if (is(element, 'bpmn:ServiceTask')) {
    entries.push(
      { id: 'faClass', component: makeTextEntry('faClass', 'Java 类 (class)', 'flowable:class') },
      { id: 'faExpression', component: makeTextEntry('faExpression', '表达式 (expression)', 'flowable:expression') },
      { id: 'faDelegate', component: makeTextEntry('faDelegate', '委托表达式 (delegateExpression)', 'flowable:delegateExpression') }
    )
  }

  // 调用活动：被调用流程
  if (is(element, 'bpmn:CallActivity')) {
    entries.push(
      { id: 'faCalledElement', component: makeTextEntry('faCalledElement', '被调用流程 (calledElement)', 'flowable:calledElement') }
    )
  }

  // 开始事件：表单/发起人变量
  if (is(element, 'bpmn:StartEvent')) {
    entries.push(
      { id: 'faFormKey', component: makeTextEntry('faFormKey', '表单 Key (formKey)', 'flowable:formKey') },
      { id: 'faInitiator', component: makeTextEntry('faInitiator', '发起人变量 (initiator)', 'flowable:initiator') }
    )
  }

  if (!entries.length) return null
  return { id: 'flowable', label: 'Flowable 属性', component: Group, entries }
}

class FlowablePropertiesProvider {
  constructor(propertiesPanel) {
    propertiesPanel.registerProvider(this)
  }
  getGroups(element) {
    return (groups) => {
      const group = getFlowableGroup(element)
      if (group) {
        groups.push(group)
      }
      return groups
    }
  }
}
FlowablePropertiesProvider.$inject = ['propertiesPanel']

const flowablePropertiesModule = {
  __init__: ['flowablePropertiesProvider'],
  flowablePropertiesProvider: ['type', FlowablePropertiesProvider]
}

/* ---------- 生命周期 ---------- */

onMounted(async () => {
  modeler = new Modeler({
    container: canvasRef.value,
    propertiesPanel: { parent: propsRef.value },
    keyboard: { bindTo: document },
    additionalModules: [BpmnPropertiesPanelModule, BpmnPropertiesProviderModule, flowablePropertiesModule],
    moddleExtensions: { flowable: flowableModdle }
  })
  modeler.on('commandStack.changed', () => { dirty.value = true })
  await modeler.createDiagram()

  await loadDefinitions()
  const qid = Number(route.query.id)
  if (qid) {
    selectedDefId.value = qid
    await openDefinition(qid)
  }
})

onBeforeUnmount(() => {
  if (modeler) {
    modeler.destroy()
    modeler = null
  }
})

/* ---------- 工具栏动作 ---------- */

async function loadDefinitions() {
  try {
    const res = await getDefPage({ current: 1, size: 100 })
    defOptions.value = res.data?.records || []
  } catch (e) { /* 下拉加载失败不阻塞建模 */ }
}

function confirmDiscard() {
  if (!dirty.value) return Promise.resolve()
  return ElMessageBox.confirm('当前画布有未保存修改，继续将丢弃这些修改。', '提示', {
    confirmButtonText: '继续', cancelButtonText: '取消', type: 'warning'
  })
}

async function newDiagram() {
  try {
    await confirmDiscard()
  } catch (e) { return }
  selectedDefId.value = null
  await modeler.createDiagram()
  dirty.value = false
  ElMessage.success('已新建空白流程图')
}

async function openDefinition(id) {
  if (!id) return
  try {
    await confirmDiscard()
  } catch (e) { return }
  try {
    const res = await getDeployedBpmnXml(id)
    const xml = typeof res.data === 'string' ? res.data : String(res.data || '')
    if (!xml.trim()) {
      ElMessage.warning('该定义没有可用的 BPMN XML')
      return
    }
    await modeler.importXML(xml)
    dirty.value = false
    const def = defOptions.value.find(d => d.id === id)
    saveForm.value.flowCode = def?.flowCode || ''
    saveForm.value.flowName = def?.flowName || ''
    ElMessage.success(`已加载定义 #${id}`)
  } catch (e) {
    ElMessage.error('加载 BPMN XML 失败' + (e?.message ? `：${e.message}` : ''))
  }
}

async function importLocal(uploadFile) {
  try {
    await confirmDiscard()
  } catch (e) { return }
  try {
    const text = await uploadFile.raw.text()
    await modeler.importXML(text)
    dirty.value = false
    ElMessage.success('导入成功')
  } catch (e) {
    ElMessage.error('导入失败，请检查文件是否为合法 BPMN 2.0 XML')
  }
}

async function getXml() {
  const { xml } = await modeler.saveXML({ format: true })
  return xml
}

/** 将用户填写的 flowCode/name 写回 process 节点（后端解析 process id 作为 flowCode） */
function applyProcessIdentity(flowCode, flowName) {
  try {
    const modeling = modeler.get('modeling')
    const root = modeler.get('canvas').getRootElement()
    modeling.updateProperties(root, { id: flowCode, name: flowName })
  } catch (e) { /* root 非直接 process 时忽略 */ }
}

async function doSave() {
  const { flowCode, flowName } = saveForm.value
  if (!flowCode?.trim() || !flowName?.trim()) {
    ElMessage.warning('请填写流程编码与名称')
    return
  }
  if (!/^[a-zA-Z][a-zA-Z0-9_-]*$/.test(flowCode.trim())) {
    ElMessage.warning('流程编码需以字母开头，仅含字母/数字/下划线/中划线')
    return
  }
  saving.value = true
  try {
    applyProcessIdentity(flowCode.trim(), flowName.trim())
    const xml = await getXml()
    const file = new File([xml], `${flowCode.trim()}.bpmn20.xml`, { type: 'application/xml' })
    await uploadBpmn(file)
    dirty.value = false
    saveVisible.value = false
    ElMessage.success(`已保存为流程定义：${flowName}（可在流程定义列表中发布）`)
    await loadDefinitions()
    const created = defOptions.value.find(d => d.flowCode === flowCode.trim())
    if (created) selectedDefId.value = created.id
  } catch (e) {
    // 错误提示由 request 拦截器统一弹出（如编码重复 409）
  } finally {
    saving.value = false
  }
}

async function exportXml() {
  try {
    const xml = await getXml()
    const blob = new Blob([xml], { type: 'application/xml' })
    const a = document.createElement('a')
    a.href = URL.createObjectURL(blob)
    a.download = `${saveForm.value.flowCode || 'process'}.bpmn20.xml`
    a.click()
    URL.revokeObjectURL(a.href)
  } catch (e) {
    ElMessage.error('导出失败：' + (e?.message || '未知错误'))
  }
}
</script>

<style scoped>
.modeler-page {
  display: flex;
  flex-direction: column;
  height: calc(100vh - 110px);
  gap: 10px;
}
.toolbar { display: flex; gap: 10px; align-items: center; flex-wrap: wrap; }
.dirty-hint { color: #e6a23c; font-size: 13px; }
.modeler-body {
  flex: 1;
  display: flex;
  min-height: 0;
  background: #fff;
  border-radius: 8px;
  overflow: hidden;
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.08);
}
.canvas { flex: 1; height: 100%; }
.properties {
  width: 280px;
  border-left: 1px solid #e4e7ed;
  overflow-y: auto;
  flex-shrink: 0;
}
/* bpmn-js 面板内样式（scoped 下用 :deep） */
.properties :deep(.bjs-properties-panel) { padding: 8px; }
.canvas :deep(.djs-palette) { left: 12px; top: 12px; }
</style>
