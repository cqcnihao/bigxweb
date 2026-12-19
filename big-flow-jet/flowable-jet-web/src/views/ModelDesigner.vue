<template>
  <div class="model-page">
    <aside class="card model-sidebar">
      <div class="sidebar-head">
        <span class="card-title">模型库</span>
        <el-button text size="small" :icon="Refresh" @click="loadModels" />
      </div>
      <el-input v-model="keyword" size="small" placeholder="搜索 Key / 名称" clearable class="mb8">
        <template #prefix><el-icon><Search /></el-icon></template>
      </el-input>
      <el-button type="primary" size="small" :icon="Plus" class="new-btn" @click="newModel">新建模型</el-button>
      <div class="model-list">
        <div
          v-for="item in filteredModels"
          :key="item.model_key"
          class="model-item"
          :class="{ active: item.model_key === current.modelKey }"
          @click="openModel(item)"
        >
          <div class="model-name">{{ item.name || item.model_key }}</div>
          <div class="model-key">{{ item.model_key }}</div>
          <div class="model-meta">
            <el-tag size="small" :type="item.status === 'DEPLOYED' ? 'success' : 'info'" effect="plain">
              {{ item.status === 'DEPLOYED' ? '已部署' : '草稿' }}
            </el-tag>
            <span>v{{ item.version }}</span>
            <span class="time">{{ shortTime(item.updated_at) }}</span>
          </div>
        </div>
        <el-empty v-if="!filteredModels.length" description="暂无模型" :image-size="60" />
      </div>
    </aside>

    <section class="card model-center">
      <div class="toolbar">
        <div class="toolbar-info">
          <span class="toolbar-name">{{ current.name || '未命名流程' }}</span>
          <el-tag size="small" effect="plain">{{ current.modelKey || '-' }}</el-tag>
          <el-tag v-if="current.version" size="small" type="info" effect="plain">v{{ current.version }}</el-tag>
          <el-tag size="small" :type="current.status === 'DEPLOYED' ? 'success' : 'warning'" effect="plain">
            {{ current.status === 'DEPLOYED' ? '已部署' : '草稿' }}
          </el-tag>
          <el-tag v-if="dirty" size="small" type="danger" effect="plain">未保存</el-tag>
        </div>
        <div class="toolbar-actions">
          <el-button size="small" :icon="RefreshLeft" :disabled="!canUndo" title="撤销 (Ctrl+Z)" @click="undo" />
          <el-button size="small" :icon="RefreshRight" :disabled="!canRedo" title="重做 (Ctrl+Y)" @click="redo" />
          <el-button size="small" :icon="Clock" @click="openHistory">版本</el-button>
          <el-button size="small" :icon="Download" :loading="saving" @click="saveModel(false)">保存模型</el-button>
          <el-button size="small" type="success" :icon="Upload" :loading="deploying" @click="deploy">部署</el-button>
          <el-dropdown trigger="click" @command="handleExport">
            <el-button size="small" :icon="ArrowDown">更多</el-button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="xml">导出 BPMN XML</el-dropdown-item>
                <el-dropdown-item command="svg">导出 SVG</el-dropdown-item>
                <el-dropdown-item command="import" divided>导入 BPMN XML</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </div>
      <div class="canvas-host">
        <div ref="canvas" class="canvas" />
        <div v-if="canvasLoading" class="canvas-mask">
          <el-icon class="is-loading" :size="24"><Loading /></el-icon>
        </div>
        <div v-if="canvasHint" class="canvas-hint">
          <el-alert :title="canvasHint" type="warning" :closable="false" show-icon />
        </div>
        <div class="canvas-tools">
          <el-button circle size="small" :icon="ZoomOut" title="缩小" @click="zoomBy(-0.1)" />
          <span class="zoom-text">{{ zoomPercent }}%</span>
          <el-button circle size="small" :icon="ZoomIn" title="放大" @click="zoomBy(0.1)" />
          <el-button circle size="small" :icon="FullScreen" title="适应画布" @click="fitViewport" />
        </div>
      </div>
      <input ref="fileInput" type="file" accept=".bpmn,.xml,.bpmn20.xml" class="file-input" @change="onImportFile" />
    </section>

    <aside class="card model-props">
      <el-tabs v-model="propTab" class="props-tabs">
        <el-tab-pane label="模型信息" name="model">
          <el-form label-position="top" size="small">
            <el-form-item label="模型 Key">
              <el-input v-model="current.modelKey" placeholder="如 leave_process" @input="markDirty" />
            </el-form-item>
            <el-form-item label="流程名称">
              <el-input v-model="current.name" placeholder="如 请假审批流程" @input="markDirty" />
            </el-form-item>
            <el-form-item label="所属分组">
              <el-select v-model="current.groupCode" clearable placeholder="未分组" style="width: 100%" @change="markDirty">
                <el-option v-for="g in groups" :key="g.group_code" :label="`${g.name}（${g.group_code}）`" :value="g.group_code" />
              </el-select>
            </el-form-item>
            <el-form-item label="绑定表单">
              <el-select
                v-model="current.formKey"
                clearable
                filterable
                allow-create
                placeholder="选择表单设计器中的表单"
                style="width: 100%"
                @change="onFormKeyChange"
              >
                <el-option v-for="f in forms" :key="f.form_key" :label="`${f.name}（${f.form_key}）`" :value="f.form_key" />
              </el-select>
            </el-form-item>
            <el-alert
              v-if="isHistorical"
              :title="`正在查看历史版本 v${current.version}，保存后将生成新版本`"
              type="warning"
              :closable="false"
              show-icon
              class="mb10"
            />
            <el-alert
              title="保存时会自动把 BPMN 流程 ID 同步为模型 Key，部署后即可在审批中心发起。"
              type="info"
              :closable="false"
              show-icon
            />
          </el-form>
        </el-tab-pane>

        <el-tab-pane label="节点属性" name="node">
          <template v-if="selectedElement">
            <div class="node-head">
              <el-tag size="small" type="primary" effect="plain">{{ elementTypeLabel }}</el-tag>
              <span class="node-id">{{ selectedElement.id }}</span>
            </div>
            <el-form label-position="top" size="small">
              <el-form-item v-if="hasName" label="节点名称">
                <el-input v-model="nodeProps.name" placeholder="节点显示名称" @change="applyNodeProp('name', nodeProps.name)" />
              </el-form-item>
              <template v-if="isUserTask">
                <el-divider content-position="left">Flowable 办理配置</el-divider>
                <el-form-item label="办理人（assignee）">
                  <el-input v-model="nodeProps.assignee" placeholder="如 smokeUser" @change="applyNodeProp('assignee', nodeProps.assignee)" />
                </el-form-item>
                <el-form-item label="候选组（candidateGroups）">
                  <el-input v-model="nodeProps.candidateGroups" placeholder="多个用逗号分隔" @change="applyNodeProp('candidateGroups', nodeProps.candidateGroups)" />
                </el-form-item>
                <el-form-item label="候选人（candidateUsers）">
                  <el-input v-model="nodeProps.candidateUsers" placeholder="多个用逗号分隔" @change="applyNodeProp('candidateUsers', nodeProps.candidateUsers)" />
                </el-form-item>
                <el-form-item label="节点表单（formKey）">
                  <el-select
                    v-model="nodeProps.formKey"
                    clearable
                    filterable
                    allow-create
                    placeholder="选择表单"
                    style="width: 100%"
                    @change="applyNodeProp('formKey', nodeProps.formKey)"
                  >
                    <el-option v-for="f in forms" :key="f.form_key" :label="`${f.name}（${f.form_key}）`" :value="f.form_key" />
                  </el-select>
                </el-form-item>
              </template>
              <el-alert
                v-else
                title="选中用户任务节点可配置办理人、候选组与节点表单。"
                type="info"
                :closable="false"
                show-icon
              />
            </el-form>
          </template>
          <el-empty v-else description="点击画布中的节点" :image-size="70" />
        </el-tab-pane>

        <el-tab-pane label="表单绑定" name="form">
          <div class="form-bind-head">
            <span class="muted">当前绑定表单</span>
            <el-button text size="small" :icon="Refresh" @click="loadForms" />
          </div>
          <el-select
            v-model="current.formKey"
            clearable
            filterable
            allow-create
            placeholder="选择表单"
            style="width: 100%"
            @change="onFormKeyChange"
          >
            <el-option v-for="f in forms" :key="f.form_key" :label="`${f.name}（${f.form_key}）`" :value="f.form_key" />
          </el-select>
          <div v-if="boundFormFields.length" class="form-fields">
            <div class="muted mb8">表单字段预览（{{ boundFormFields.length }}）</div>
            <div v-for="(f, i) in boundFormFields" :key="i" class="field-chip">
              <el-tag size="small" effect="plain">{{ f.type || 'input' }}</el-tag>
              <span>{{ f.title || f.field }}</span>
              <span v-if="isRequired(f)" class="required">*</span>
            </div>
          </div>
          <el-empty v-else-if="!current.formKey" description="尚未绑定表单" :image-size="60" />
          <el-button class="mt12" size="small" @click="$router.push('/forms')">前往表单设计</el-button>
        </el-tab-pane>
      </el-tabs>
    </aside>

    <el-drawer v-model="historyVisible" title="版本历史" size="520px">
      <el-alert
        title="查看历史版本后保存会生成新版本，不会覆盖已有记录；部署时默认使用最新版本。"
        type="info"
        :closable="false"
        show-icon
        class="mb12"
      />
      <el-table v-if="currentVersions.length" :data="currentVersions" size="small" stripe>
        <el-table-column label="版本" width="70">
          <template #default="{ row }">v{{ row.version }}</template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status === 'DEPLOYED' ? 'success' : 'info'" effect="plain">
              {{ row.status === 'DEPLOYED' ? '已部署' : '草稿' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="form_key" label="绑定表单" min-width="110" show-overflow-tooltip>
          <template #default="{ row }">{{ row.form_key || '-' }}</template>
        </el-table-column>
        <el-table-column label="更新时间" min-width="140">
          <template #default="{ row }">{{ formatTime(row.updated_at) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="90" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.version !== current.version" size="small" @click="viewVersion(row)">查看</el-button>
            <el-tag v-else size="small" type="success" effect="plain">当前</el-tag>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!currentVersions.length" description="暂无版本记录" :image-size="70" />
    </el-drawer>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref, shallowRef } from 'vue'
import { onBeforeRouteLeave } from 'vue-router'
import Modeler from 'bpmn-js/lib/Modeler'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  Refresh, Search, Plus, FullScreen, Download, Upload, ArrowDown, Loading,
  Clock, RefreshLeft, RefreshRight, ZoomIn, ZoomOut
} from '@element-plus/icons-vue'
import { jetApi } from '../api/jet'
import { flowableModdleDescriptor, starterBpmnXml } from '../bpmn/flowable-moddel'

const canvas = ref(null)
const fileInput = ref(null)
const keyword = ref('')
const models = ref([])
const allModels = ref([])
const forms = ref([])
const groups = ref([])
const propTab = ref('model')
const canvasLoading = ref(false)
const canvasHint = ref('')
const saving = ref(false)
const deploying = ref(false)
const dirty = ref(false)
// bpmn-js 元素不能被 Vue 深度代理，否则 modeling.updateProperties 会破坏内部只读属性
const selectedElement = shallowRef(null)
const canUndo = ref(false)
const canRedo = ref(false)
const zoomPercent = ref(100)
const historyVisible = ref(false)

const current = reactive({
  modelKey: '',
  name: '',
  groupCode: '',
  formKey: '',
  formJson: '',
  version: null,
  status: 'DRAFT'
})

const nodeProps = reactive({
  name: '',
  assignee: '',
  candidateUsers: '',
  candidateGroups: '',
  formKey: ''
})

let modeler
let suppressDirty = false

const filteredModels = computed(() => {
  const k = keyword.value.trim().toLowerCase()
  if (!k) return models.value
  return models.value.filter(m =>
    String(m.model_key || '').toLowerCase().includes(k) ||
    String(m.name || '').toLowerCase().includes(k))
})

const isUserTask = computed(() => selectedElement.value?.type === 'bpmn:UserTask')
const hasName = computed(() => {
  const t = selectedElement.value?.type || ''
  return t !== 'bpmn:Process' && t !== 'label' && t !== 'bpmn:SequenceFlow'
})
const elementTypeLabel = computed(() => {
  const map = {
    'bpmn:UserTask': '用户任务',
    'bpmn:StartEvent': '开始事件',
    'bpmn:EndEvent': '结束事件',
    'bpmn:SequenceFlow': '连线',
    'bpmn:ExclusiveGateway': '排他网关',
    'bpmn:ParallelGateway': '并行网关',
    'bpmn:InclusiveGateway': '包容网关',
    'bpmn:ServiceTask': '服务任务',
    'bpmn:Process': '流程'
  }
  return map[selectedElement.value?.type] || selectedElement.value?.type || ''
})

const boundFormFields = computed(() => parseFormFields(current.formJson))

const currentVersions = computed(() => {
  return allModels.value
    .filter(m => m.model_key === current.modelKey)
    .slice()
    .sort((a, b) => Number(b.version || 0) - Number(a.version || 0))
})

const isHistorical = computed(() => {
  if (!current.version || !currentVersions.value.length) return false
  return Number(current.version) < Number(currentVersions.value[0].version)
})

function updateUndoState () {
  if (!modeler) return
  const stack = modeler.get('commandStack')
  canUndo.value = stack.canUndo()
  canRedo.value = stack.canRedo()
}

function handleBeforeUnload (event) {
  if (!dirty.value) return
  event.preventDefault()
  event.returnValue = ''
}

onMounted(async () => {
  window.addEventListener('beforeunload', handleBeforeUnload)
  modeler = new Modeler({
    container: canvas.value,
    moddleExtensions: { flowable: flowableModdleDescriptor }
  })
  modeler.on('selection.changed', event => {
    selectedElement.value = event.newSelection?.[0] || null
    syncNodeProps()
    if (selectedElement.value) propTab.value = 'node'
  })
  modeler.on('commandStack.changed', () => {
    if (!suppressDirty) dirty.value = true
    updateUndoState()
    // 撤销/重做后同步右侧属性面板，避免输入框保留旧值
    if (selectedElement.value) syncNodeProps()
  })
  modeler.on('canvas.viewbox.changed', ({ viewbox }) => {
    const scale = Number(viewbox?.scale)
    if (scale > 0) zoomPercent.value = Math.round(scale * 100)
  })
  await Promise.all([loadForms(), loadGroups()])
  await loadModels()
  if (models.value.length) {
    await openModel(models.value[0])
  } else {
    await newModel()
  }
})

onBeforeUnmount(() => {
  window.removeEventListener('beforeunload', handleBeforeUnload)
  modeler?.destroy()
})

onBeforeRouteLeave(async () => {
  if (!dirty.value) return true
  try {
    await ElMessageBox.confirm('当前流程有未保存修改，离开后修改将丢失，是否继续？', '未保存提示', { type: 'warning' })
    return true
  } catch {
    return false
  }
})

function shortTime (value) {
  if (!value) return ''
  return String(value).replace('T', ' ').slice(5, 16)
}

function formatTime (value) {
  if (!value) return '-'
  return String(value).replace('T', ' ').slice(0, 19)
}

function parseFormFields (jsonText) {
  if (!jsonText) return []
  try {
    const value = typeof jsonText === 'string' ? JSON.parse(jsonText) : jsonText
    return Array.isArray(value) ? value : []
  } catch {
    return []
  }
}

function isRequired (field) {
  const rules = field.validate || field.rules || []
  return Array.isArray(rules) && rules.some(r => r && r.required)
}

async function loadModels () {
  try {
    const rows = await jetApi.modelList() || []
    allModels.value = rows
    const latest = new Map()
    for (const row of rows) {
      if (!latest.has(row.model_key)) latest.set(row.model_key, row)
    }
    models.value = [...latest.values()]
  } catch {
    models.value = []
    allModels.value = []
  }
}

async function loadGroups () {
  try {
    groups.value = await jetApi.modelGroups() || []
  } catch {
    groups.value = []
  }
}

async function loadForms () {
  try {
    forms.value = await jetApi.formList() || []
  } catch {
    forms.value = []
  }
}

async function importXml (xml) {
  canvasLoading.value = true
  canvasHint.value = ''
  suppressDirty = true
  try {
    await modeler.importXML(xml)
    canvasHint.value = /BPMNDiagram/i.test(xml || '')
      ? ''
      : '该模型 BPMN 缺少图形坐标（BPMNDiagram），画布无法显示节点；可新建模型或重新编排后保存。'
    fitViewport()
    selectedElement.value = null
    dirty.value = false
    updateUndoState()
  } catch (e) {
    canvasHint.value = `BPMN 解析失败：${e?.message || e}`
    throw e
  } finally {
    suppressDirty = false
    canvasLoading.value = false
  }
}

async function openModel (item) {
  if (dirty.value) {
    try {
      await ElMessageBox.confirm('当前流程有未保存修改，切换后修改将丢失，是否继续？', '提示', { type: 'warning' })
    } catch {
      return
    }
  }
  try {
    const detail = await jetApi.modelDetail(item.model_key)
    Object.assign(current, {
      modelKey: detail.model_key,
      name: detail.name || '',
      groupCode: detail.group_code || '',
      formKey: detail.form_key || '',
      formJson: detail.form_json || '',
      version: detail.version,
      status: detail.status || 'DRAFT'
    })
    propTab.value = 'model'
    await importXml(detail.bpmn_xml || starterBpmnXml(detail.model_key))
  } catch (e) {
    ElMessage.error(e?.message || '加载模型失败')
  }
}

async function newModel () {
  if (dirty.value) {
    try {
      await ElMessageBox.confirm('当前流程有未保存修改，新建后修改将丢失，是否继续？', '提示', { type: 'warning' })
    } catch {
      return
    }
  }
  const key = `process_${Date.now().toString(36)}`
  Object.assign(current, {
    modelKey: key,
    name: '新建审批流程',
    groupCode: '',
    formKey: '',
    formJson: '',
    version: null,
    status: 'DRAFT'
  })
  propTab.value = 'model'
  await importXml(starterBpmnXml(key))
}

function syncNodeProps () {
  const el = selectedElement.value
  if (!el) {
    Object.assign(nodeProps, { name: '', assignee: '', candidateUsers: '', candidateGroups: '', formKey: '' })
    return
  }
  const bo = el.businessObject || {}
  Object.assign(nodeProps, {
    name: bo.name || '',
    assignee: bo.assignee || '',
    candidateUsers: bo.candidateUsers || '',
    candidateGroups: bo.candidateGroups || '',
    formKey: bo.formKey || ''
  })
}

function applyNodeProp (key, value) {
  if (!selectedElement.value) return
  const modeling = modeler.get('modeling')
  modeling.updateProperties(selectedElement.value, {
    [key]: value === '' || value === null ? undefined : value
  })
}

function markDirty () {
  dirty.value = true
}

async function buildXml () {
  const { xml } = await modeler.saveXML({ format: true })
  if (!current.modelKey) return xml
  // 保证 BPMN 中 process id 与模型 Key 一致，避免部署后业务绑定找不到流程定义
  return xml.replace(/(<(?:\w+:)?process\b[^>]*\bid=")[^"]*(")/, `$1${current.modelKey}$2`)
}

async function saveModel (silent = false) {
  if (!current.modelKey || !current.name) {
    ElMessage.warning('请先填写模型 Key 与流程名称')
    return null
  }
  saving.value = true
  try {
    const bpmnXml = await buildXml()
    const detail = await jetApi.saveModel({
      modelKey: current.modelKey,
      name: current.name,
      groupCode: current.groupCode || undefined,
      formKey: current.formKey || undefined,
      formJson: current.formJson || undefined,
      bpmnXml
    })
    current.version = detail.version
    current.status = detail.status || 'DRAFT'
    dirty.value = false
    await loadModels()
    if (!silent) ElMessage.success(`模型已保存（v${detail.version}）`)
    return detail
  } catch (e) {
    if (!silent) ElMessage.error(e?.message || '保存失败')
    return null
  } finally {
    saving.value = false
  }
}

async function deploy () {
  if (!current.modelKey || !current.name) {
    ElMessage.warning('请先填写模型 Key 与流程名称')
    return
  }
  if (isHistorical.value) {
    ElMessage.warning('当前正在查看历史版本，请先保存生成新版本后再部署')
    return
  }
  deploying.value = true
  try {
    if (!current.version || dirty.value) {
      const saved = await saveModel(true)
      if (!saved) return
    }
    const res = await jetApi.deployModel(current.modelKey, current.version ? { version: current.version } : {})
    current.status = 'DEPLOYED'
    await loadModels()
    ElMessage.success(`部署成功，版本 v${res.version ?? current.version}`)
  } catch (e) {
    ElMessage.error(e?.message || '部署失败')
  } finally {
    deploying.value = false
  }
}

function fitViewport () {
  const bpmnCanvas = modeler?.get('canvas')
  if (!bpmnCanvas) return
  bpmnCanvas.zoom('fit-viewport')
  // 缩放留白，并把图形平移出左侧 bpmn-js 工具面板的遮挡区域
  const vb = bpmnCanvas.viewbox()
  const scale = Number(vb?.scale)
  if (scale > 0.2) {
    bpmnCanvas.zoom(Math.max(0.2, scale * 0.82))
  }
  const host = canvas.value
  if (!host) return
  const palette = host.querySelector('.djs-palette')?.getBoundingClientRect()
  const hostRect = host.getBoundingClientRect()
  const rects = [...host.querySelectorAll('.djs-element')]
    .map(el => el.getBoundingClientRect())
    .filter(r => r.width > 0 && r.height > 0)
  if (!palette || !rects.length) return
  const minLeft = Math.min(...rects.map(r => r.left))
  const maxRight = Math.max(...rects.map(r => r.right))
  const needed = palette.right + 10 - minLeft
  const room = hostRect.right - 10 - maxRight
  const dx = Math.max(0, Math.min(needed, room))
  if (dx > 0) bpmnCanvas.scroll({ dx: Math.round(dx), dy: 0 })
}

function zoomBy (delta) {
  const canvas = modeler?.get('canvas')
  if (!canvas) return
  const currentScale = Number(canvas.viewbox()?.scale) || 1
  canvas.zoom(Math.min(3, Math.max(0.2, currentScale + delta)))
}

function undo () {
  if (!modeler) return
  modeler.get('commandStack').undo()
  updateUndoState()
}

function redo () {
  if (!modeler) return
  modeler.get('commandStack').redo()
  updateUndoState()
}

async function openHistory () {
  await loadModels()
  historyVisible.value = true
}

async function viewVersion (row) {
  if (dirty.value) {
    try {
      await ElMessageBox.confirm('当前流程有未保存修改，查看历史版本后修改将丢失，是否继续？', '提示', { type: 'warning' })
    } catch {
      return
    }
  }
  try {
    const detail = await jetApi.modelDetail(row.model_key, row.version)
    Object.assign(current, {
      modelKey: detail.model_key,
      name: detail.name || '',
      groupCode: detail.group_code || '',
      formKey: detail.form_key || '',
      formJson: detail.form_json || '',
      version: detail.version,
      status: detail.status || 'DRAFT'
    })
    propTab.value = 'model'
    await importXml(detail.bpmn_xml || starterBpmnXml(detail.model_key))
    historyVisible.value = false
    ElMessage.success(`已载入历史版本 v${detail.version}`)
  } catch (e) {
    ElMessage.error(e?.message || '加载版本失败')
  }
}

function download (filename, content, type) {
  const blob = new Blob([content], { type })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = filename
  document.body.appendChild(a)
  a.click()
  document.body.removeChild(a)
  URL.revokeObjectURL(url)
}

async function handleExport (command) {
  if (!modeler) return
  if (command === 'xml') {
    download(`${current.modelKey || 'process'}.bpmn20.xml`, await buildXml(), 'application/xml;charset=utf-8')
  } else if (command === 'svg') {
    const { svg } = await modeler.saveSVG()
    download(`${current.modelKey || 'process'}.svg`, svg, 'image/svg+xml;charset=utf-8')
  } else if (command === 'import') {
    fileInput.value?.click()
  }
}

function readFileText (file) {
  return new Promise((resolve, reject) => {
    const reader = new FileReader()
    reader.onload = () => resolve(String(reader.result || ''))
    reader.onerror = () => reject(new Error('文件读取失败'))
    reader.readAsText(file, 'utf-8')
  })
}

async function onImportFile (event) {
  const file = event.target.files?.[0]
  event.target.value = ''
  if (!file) return
  if (dirty.value) {
    try {
      await ElMessageBox.confirm('当前流程有未保存修改，导入 BPMN 后将替换画布内容，是否继续？', '导入确认', { type: 'warning' })
    } catch {
      return
    }
  }
  try {
    const xml = await readFileText(file)
    if (!xml || !/<(?:\w+:)?definitions\b/.test(xml)) {
      ElMessage.warning('请选择合法的 BPMN XML 文件')
      return
    }
    await importXml(xml)
    dirty.value = true
    ElMessage.success('BPMN XML 已导入，保存模型后生效')
  } catch (e) {
    ElMessage.error(e?.message || '导入失败')
  }
}

async function onFormKeyChange (formKey) {
  markDirty()
  if (!formKey) {
    current.formJson = ''
    return
  }
  const local = forms.value.find(f => f.form_key === formKey)
  if (local?.form_json) {
    current.formJson = local.form_json
    return
  }
  try {
    const detail = await jetApi.formDetail(formKey)
    current.formJson = detail.form_json || ''
  } catch {
    current.formJson = ''
  }
}
</script>

<style scoped>
.model-page {
  display: grid;
  grid-template-columns: 250px minmax(0, 1fr) 310px;
  gap: 12px;
  height: calc(100vh - 92px);
  min-height: 560px;
}
.card {
  background: #fff;
  border-radius: 10px;
  box-shadow: 0 2px 10px rgba(15, 23, 42, 0.06);
  overflow: hidden;
}
.model-sidebar {
  display: flex;
  flex-direction: column;
  padding: 12px;
}
.sidebar-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}
.card-title {
  font-size: 14px;
  font-weight: 600;
}
.mb8 { margin-bottom: 8px; }
.mt12 { margin-top: 12px; }
.new-btn { width: 100%; margin-bottom: 10px; }
.model-list {
  flex: 1;
  overflow: auto;
  margin: 0 -4px;
  padding: 0 4px;
}
.model-item {
  padding: 9px 10px;
  border-radius: 8px;
  border: 1px solid #eef2f7;
  margin-bottom: 8px;
  cursor: pointer;
  transition: all 0.15s ease;
}
.model-item:hover {
  border-color: #bfdbfe;
  background: #f8fbff;
}
.model-item.active {
  border-color: #3b82f6;
  background: #eff6ff;
  box-shadow: 0 0 0 2px rgba(59, 130, 246, 0.08);
}
.model-name {
  font-size: 13px;
  font-weight: 600;
  color: #111827;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.model-key {
  margin-top: 3px;
  font-size: 11px;
  color: #8a96ab;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.model-meta {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: 6px;
  font-size: 11px;
  color: #6b7280;
}
.model-meta .time { margin-left: auto; color: #a0aec0; }
.model-center {
  display: flex;
  flex-direction: column;
  min-width: 0;
}
.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 10px 12px;
  border-bottom: 1px solid #eef2f7;
  flex-wrap: wrap;
}
.toolbar-info {
  display: flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
}
.toolbar-name {
  font-size: 14px;
  font-weight: 600;
  color: #111827;
  max-width: 220px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.toolbar-actions {
  display: flex;
  align-items: center;
  gap: 6px;
}
.canvas-host {
  position: relative;
  flex: 1;
  min-height: 0;
}
.canvas {
  width: 100%;
  height: 100%;
}
.canvas-mask {
  position: absolute;
  inset: 0;
  background: rgba(255, 255, 255, 0.7);
  display: flex;
  align-items: center;
  justify-content: center;
  color: #3b82f6;
}
.canvas-hint {
  position: absolute;
  left: 20px;
  right: 20px;
  bottom: 56px;
  pointer-events: none;
}
.canvas-tools {
  position: absolute;
  right: 12px;
  bottom: 12px;
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 4px 8px;
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.94);
  box-shadow: 0 2px 10px rgba(15, 23, 42, 0.12);
  z-index: 5;
}
.zoom-text {
  min-width: 38px;
  text-align: center;
  font-size: 12px;
  color: #6b7280;
}
.file-input {
  display: none;
}
.mb10 { margin-bottom: 10px; }
.mb12 { margin-bottom: 12px; }
.model-props {
  padding: 6px 12px 12px;
  overflow: auto;
}
.props-tabs :deep(.el-tabs__header) {
  margin-bottom: 10px;
}
.node-head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 10px;
}
.node-id {
  font-size: 11px;
  color: #8a96ab;
  word-break: break-all;
}
.form-bind-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}
.muted {
  font-size: 12px;
  color: #8a96ab;
}
.form-fields {
  margin-top: 12px;
}
.field-chip {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 6px 8px;
  border: 1px solid #eef2f7;
  border-radius: 6px;
  margin-bottom: 6px;
  font-size: 12px;
}
.field-chip .required {
  color: #ef4444;
  font-weight: 700;
}
:deep(.bjs-powered-by) {
  display: none;
}
</style>
