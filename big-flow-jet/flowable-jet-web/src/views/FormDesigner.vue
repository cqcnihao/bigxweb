<template>
  <div class="form-page">
    <aside class="card form-sidebar">
      <div class="sidebar-head">
        <span class="card-title">表单库</span>
        <el-button text size="small" :icon="Refresh" @click="loadFormList" />
      </div>
      <el-input v-model="keyword" size="small" placeholder="搜索表单 Key / 名称" clearable class="mb8">
        <template #prefix><el-icon><Search /></el-icon></template>
      </el-input>
      <el-button type="primary" size="small" :icon="Plus" class="new-btn" @click="newForm">新建表单</el-button>
      <div class="form-list">
        <div
          v-for="item in filteredForms"
          :key="item.form_key"
          class="form-item"
          :class="{ active: item.form_key === selectedFormKey }"
          @click="selectForm(item)"
        >
          <div class="form-item-name">{{ item.name || item.form_key }}</div>
          <div class="form-item-key">{{ item.form_key }}</div>
          <div class="form-item-meta">
            <el-tag size="small" effect="plain">v{{ item.version }}</el-tag>
            <span class="time">{{ shortTime(item.updated_at) }}</span>
          </div>
        </div>
        <el-empty v-if="!filteredForms.length" description="暂无表单" :image-size="60" />
      </div>
    </aside>

    <section class="card form-center">
      <div class="toolbar">
        <div class="toolbar-fields">
          <el-input v-model="formKey" size="small" placeholder="表单标识 formKey" style="width: 200px" />
          <el-input v-model="formName" size="small" placeholder="表单名称" style="width: 200px" />
          <el-tag v-if="currentVersion" size="small" type="info" effect="plain">v{{ currentVersion }}</el-tag>
          <el-tag v-if="dirty" size="small" type="danger" effect="plain">未保存</el-tag>
        </div>
        <div class="toolbar-actions">
          <el-button size="small" :icon="Refresh" @click="syncJson">刷新 JSON</el-button>
          <el-button size="small" type="primary" :icon="Check" :loading="saving" @click="saveForm">保存表单</el-button>
        </div>
      </div>

      <el-tabs v-model="tab" class="design-tabs">
        <el-tab-pane label="可视化设计" name="design">
          <div class="palette">
            <span class="palette-label">添加字段（点击或拖入画布）</span>
            <el-button
              v-for="p in palettes"
              :key="p.type"
              size="small"
              plain
              draggable="true"
              :icon="p.icon"
              @click="addField(p.type)"
              @dragstart="onPaletteDragStart(p.type, $event)"
              @dragend="clearDrag"
            >{{ p.label }}</el-button>
          </div>
          <div class="design-area" :class="{ 'drag-over': dragActive }" @dragover.prevent @drop.prevent="onDrop(fields.length)">
            <div
              v-for="(field, index) in fields"
              :key="field._uid || index"
              class="field-card"
              :class="{ selected: selectedIndex === index, 'drop-target': dragActive && dragOverIndex === index }"
              draggable="true"
              @click="selectedIndex = index"
              @dragstart="onDragStart(index, $event)"
              @dragover.prevent="dragOverIndex = index"
              @drop.stop.prevent="onDrop(index)"
              @dragend="clearDrag"
            >
              <span class="drag-handle">⋮⋮</span>
              <span class="field-index">{{ index + 1 }}</span>
              <div class="field-main">
                <div class="field-title">
                  {{ field.title || field.field }}
                  <span v-if="isRequired(field)" class="required">*</span>
                </div>
                <div class="field-sub">
                  <el-tag size="small" effect="plain">{{ typeLabel(field.type) }}</el-tag>
                  <span class="field-key">{{ field.field }}</span>
                </div>
              </div>
              <div class="field-actions" @click.stop>
                <el-button text size="small" :icon="CopyDocument" @click="duplicateField(index)" />
                <el-button text size="small" type="danger" :icon="Delete" @click="removeField(index)" />
              </div>
            </div>
            <el-empty v-if="!fields.length" description="点击上方字段类型开始设计表单" :image-size="80" />
          </div>
        </el-tab-pane>

        <el-tab-pane label="预览" name="preview">
          <div class="preview-wrap">
            <el-form
              ref="previewFormRef"
              :model="previewData"
              label-position="top"
              class="preview-form"
            >
              <el-form-item
                v-for="(field, index) in fields"
                :key="field._uid || index"
                :label="field.title || field.field"
                :prop="field.field"
                :required="isRequired(field)"
                :rules="previewRules(field)"
              >
                <el-input
                  v-if="!field.type || field.type === 'input'"
                  v-model="previewData[field.field]"
                  :placeholder="field.props?.placeholder || `请输入${field.title || ''}`"
                  clearable
                />
                <el-input
                  v-else-if="field.type === 'textarea'"
                  v-model="previewData[field.field]"
                  type="textarea"
                  :rows="3"
                  :placeholder="field.props?.placeholder || `请输入${field.title || ''}`"
                />
                <el-input-number
                  v-else-if="field.type === 'inputNumber'"
                  v-model="previewData[field.field]"
                  :min="field.props?.min ?? 0"
                  :max="field.props?.max ?? 999999"
                  controls-position="right"
                />
                <el-select
                  v-else-if="field.type === 'select'"
                  v-model="previewData[field.field]"
                  :placeholder="field.props?.placeholder || `请选择${field.title || ''}`"
                  clearable
                  style="width: 100%"
                >
                  <el-option v-for="opt in field.options || []" :key="opt.value" :label="opt.label" :value="opt.value" />
                </el-select>
                <el-radio-group v-else-if="field.type === 'radio'" v-model="previewData[field.field]">
                  <el-radio v-for="opt in field.options || []" :key="opt.value" :value="opt.value">{{ opt.label }}</el-radio>
                </el-radio-group>
                <el-checkbox-group v-else-if="field.type === 'checkbox'" v-model="previewData[field.field]">
                  <el-checkbox v-for="opt in field.options || []" :key="opt.value" :value="opt.value">{{ opt.label }}</el-checkbox>
                </el-checkbox-group>
                <el-date-picker
                  v-else-if="field.type === 'datePicker'"
                  v-model="previewData[field.field]"
                  type="date"
                  value-format="YYYY-MM-DD"
                  :placeholder="field.props?.placeholder || '请选择日期'"
                  style="width: 100%"
                />
                <el-switch v-else-if="field.type === 'switch'" v-model="previewData[field.field]" />
                <el-input v-else v-model="previewData[field.field]" />
              </el-form-item>
              <el-form-item v-if="fields.length">
                <el-button type="primary" @click="validatePreview">校验预览表单</el-button>
                <el-button @click="resetPreview">重置</el-button>
              </el-form-item>
            </el-form>
            <el-empty v-if="!fields.length" description="暂无可预览字段" :image-size="80" />
          </div>
        </el-tab-pane>

        <el-tab-pane label="JSON" name="json">
          <div class="json-wrap">
            <div class="json-toolbar">
              <span class="muted">form-create 规则 JSON</span>
              <div>
                <el-button size="small" @click="syncJson">从设计同步</el-button>
                <el-button size="small" @click="formatJson">格式化</el-button>
                <el-button size="small" type="primary" @click="applyJson">应用 JSON</el-button>
              </div>
            </div>
            <el-input v-model="jsonDraft" type="textarea" :rows="20" class="json-editor" />
          </div>
        </el-tab-pane>
      </el-tabs>
    </section>

    <aside class="card form-props">
      <div class="sidebar-head">
        <span class="card-title">字段属性</span>
        <el-tag v-if="selectedField" size="small" effect="plain">{{ typeLabel(selectedField.type) }}</el-tag>
      </div>
      <template v-if="selectedField">
        <el-form label-position="top" size="small">
          <el-form-item label="字段类型">
            <el-select v-model="selectedField.type" style="width: 100%" @change="onTypeChange">
              <el-option v-for="p in palettes" :key="p.type" :label="p.label" :value="p.type" />
            </el-select>
          </el-form-item>
          <el-form-item label="字段标题">
            <el-input v-model="selectedField.title" placeholder="显示在表单上的标题" />
          </el-form-item>
          <el-form-item label="字段标识（field）" :error="fieldKeyError">
            <el-input v-model="selectedField.field" placeholder="英文字段名" />
          </el-form-item>
          <el-form-item v-if="supportsPlaceholder" label="占位提示">
            <el-input v-model="selectedField.props.placeholder" placeholder="placeholder" />
          </el-form-item>
          <el-form-item label="是否必填">
            <el-switch v-model="requiredFlag" @change="toggleRequired" />
          </el-form-item>

          <template v-if="supportsOptions">
            <el-divider content-position="left">选项配置</el-divider>
            <div v-for="(opt, i) in selectedField.options" :key="i" class="option-row">
              <el-input v-model="opt.label" size="small" placeholder="显示文案" />
              <el-input v-model="opt.value" size="small" placeholder="值" />
              <el-button text size="small" type="danger" :icon="Delete" @click="removeOption(i)" />
            </div>
            <el-button size="small" :icon="Plus" @click="addOption">添加选项</el-button>
          </template>

          <template v-if="selectedField.type === 'inputNumber'">
            <el-divider content-position="left">数值范围</el-divider>
            <div class="number-row">
              <el-input-number v-model="selectedField.props.min" size="small" controls-position="right" placeholder="最小值" />
              <span class="muted">至</span>
              <el-input-number v-model="selectedField.props.max" size="small" controls-position="right" placeholder="最大值" />
            </div>
          </template>

          <el-divider />
          <el-button type="danger" plain size="small" :icon="Delete" style="width: 100%" @click="removeField(selectedIndex)">
            删除该字段
          </el-button>
        </el-form>
      </template>
      <el-empty v-else description="点击画布字段编辑属性" :image-size="70" />
    </aside>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { onBeforeRouteLeave } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  Refresh, Search, Plus, Check, CopyDocument, Delete,
  EditPen, Document, Odometer, ArrowDown, CircleCheck, Finished, Calendar, SwitchButton
} from '@element-plus/icons-vue'
import { jetApi } from '../api/jet'

const palettes = [
  { type: 'input', label: '单行文本', icon: EditPen },
  { type: 'textarea', label: '多行文本', icon: Document },
  { type: 'inputNumber', label: '数字', icon: Odometer },
  { type: 'select', label: '下拉选择', icon: ArrowDown },
  { type: 'radio', label: '单选框', icon: CircleCheck },
  { type: 'checkbox', label: '多选框', icon: Finished },
  { type: 'datePicker', label: '日期', icon: Calendar },
  { type: 'switch', label: '开关', icon: SwitchButton }
]

const forms = ref([])
const keyword = ref('')
const formKey = ref('')
const formName = ref('')
const currentVersion = ref(null)
const selectedFormKey = ref('')
const fields = ref([])
const selectedIndex = ref(-1)
const tab = ref('design')
const jsonDraft = ref('[]')
const saving = ref(false)
const previewFormRef = ref(null)
const previewData = reactive({})
const dragIndex = ref(-1)
const dragType = ref('')
const dragOverIndex = ref(-1)
const baselineJson = ref('')

let uidSeed = 0

const filteredForms = computed(() => {
  const k = keyword.value.trim().toLowerCase()
  if (!k) return forms.value
  return forms.value.filter(f =>
    String(f.form_key || '').toLowerCase().includes(k) ||
    String(f.name || '').toLowerCase().includes(k))
})

const selectedField = computed(() => {
  if (selectedIndex.value < 0 || selectedIndex.value >= fields.value.length) return null
  return fields.value[selectedIndex.value]
})

const supportsPlaceholder = computed(() => ['input', 'textarea', 'select', 'inputNumber', 'datePicker'].includes(selectedField.value?.type))
const supportsOptions = computed(() => ['select', 'radio', 'checkbox'].includes(selectedField.value?.type))
const dragActive = computed(() => dragIndex.value >= 0 || !!dragType.value)

const fieldKeyError = computed(() => {
  const field = selectedField.value
  if (!field) return ''
  const key = String(field.field || '').trim()
  if (!key) return '字段标识不能为空'
  const duplicate = fields.value.some((f, i) => i !== selectedIndex.value && String(f.field || '').trim() === key)
  return duplicate ? '字段标识重复，请更换' : ''
})

const dirty = computed(() => {
  if (!baselineJson.value) return false
  return serializeState() !== baselineJson.value
})

const requiredFlag = computed({
  get: () => isRequired(selectedField.value || {}),
  set: () => {}
})

watch(fields, list => {
  const keys = new Set()
  for (const f of list) {
    if (!f.field) continue
    keys.add(f.field)
    if (!(f.field in previewData)) {
      previewData[f.field] = defaultPreviewValue(f)
    }
  }
  for (const k of Object.keys(previewData)) {
    if (!keys.has(k)) delete previewData[k]
  }
}, { deep: true, immediate: true })

watch(tab, value => {
  if (value === 'json') syncJson()
})

function cleanFields () {
  return fields.value.map(({ _uid, ...rest }) => rest)
}

function serializeState () {
  return JSON.stringify({
    formKey: formKey.value,
    formName: formName.value,
    fields: cleanFields()
  })
}

function markClean () {
  baselineJson.value = serializeState()
}

function handleBeforeUnload (event) {
  if (!dirty.value) return
  event.preventDefault()
  event.returnValue = ''
}

onMounted(async () => {
  window.addEventListener('beforeunload', handleBeforeUnload)
  await loadFormList()
  if (forms.value.length) {
    await selectForm(forms.value[0])
  } else {
    newForm()
  }
})

onBeforeUnmount(() => {
  window.removeEventListener('beforeunload', handleBeforeUnload)
})

onBeforeRouteLeave(async () => {
  if (!dirty.value) return true
  try {
    await ElMessageBox.confirm('当前表单有未保存修改，离开后修改将丢失，是否继续？', '未保存提示', { type: 'warning' })
    return true
  } catch {
    return false
  }
})

async function confirmDiscard (message) {
  if (!dirty.value) return true
  try {
    await ElMessageBox.confirm(message, '未保存提示', { type: 'warning' })
    return true
  } catch {
    return false
  }
}

function shortTime (value) {
  if (!value) return ''
  return String(value).replace('T', ' ').slice(5, 16)
}

function typeLabel (type) {
  return palettes.find(p => p.type === type)?.label || type || '单行文本'
}

function isRequired (field) {
  const rules = field.validate || field.rules || []
  return Array.isArray(rules) && rules.some(r => r && r.required)
}

function setRequired (field, required) {
  if (!field) return
  const rules = Array.isArray(field.validate) ? field.validate.filter(r => !r?.required) : []
  if (required) {
    const choose = ['select', 'radio', 'checkbox', 'datePicker'].includes(field.type)
    rules.unshift({
      required: true,
      message: `${choose ? '请选择' : '请填写'}${field.title || field.field}`,
      trigger: choose ? 'change' : 'blur'
    })
  }
  field.validate = rules
}

function toggleRequired (value) {
  setRequired(selectedField.value, value)
}

function defaultOptions () {
  return [
    { label: '选项一', value: '1' },
    { label: '选项二', value: '2' }
  ]
}

function nextFieldKey (base = 'field') {
  let key = `${base}_${++uidSeed}`
  while (fields.value.some(f => f.field === key)) {
    key = `${base}_${++uidSeed}`
  }
  return key
}

function makeField (type, title) {
  const meta = palettes.find(p => p.type === type) || palettes[0]
  const field = {
    _uid: `f_${Date.now()}_${Math.floor(Math.random() * 1000)}`,
    type,
    field: nextFieldKey(type === 'textarea' ? 'remark' : type),
    title: title || meta.label,
    props: {}
  }
  if (['input', 'textarea'].includes(type)) {
    field.props.placeholder = `请输入${field.title}`
  } else if (type === 'select') {
    field.props.placeholder = `请选择${field.title}`
    field.options = defaultOptions()
  } else if (type === 'radio' || type === 'checkbox') {
    field.options = defaultOptions()
  } else if (type === 'inputNumber') {
    field.props.min = 0
    field.props.max = 999999
  } else if (type === 'datePicker') {
    field.props.placeholder = '请选择日期'
  }
  return field
}

function addField (type, index = fields.value.length) {
  const field = makeField(type)
  fields.value.splice(index, 0, field)
  selectedIndex.value = index
  tab.value = 'design'
}

function duplicateField (index) {
  const source = fields.value[index]
  const copy = JSON.parse(JSON.stringify(source))
  copy._uid = `f_${Date.now()}_${Math.floor(Math.random() * 1000)}`
  copy.field = nextFieldKey(copy.field || copy.type)
  copy.title = `${copy.title || '字段'} 副本`
  fields.value.splice(index + 1, 0, copy)
  selectedIndex.value = index + 1
}

function removeField (index) {
  if (index < 0 || index >= fields.value.length) return
  fields.value.splice(index, 1)
  if (!fields.value.length) {
    selectedIndex.value = -1
  } else if (index < selectedIndex.value) {
    selectedIndex.value--
  } else if (selectedIndex.value >= fields.value.length) {
    selectedIndex.value = fields.value.length - 1
  }
}

function addOption () {
  if (!selectedField.value) return
  if (!Array.isArray(selectedField.value.options)) selectedField.value.options = []
  const n = selectedField.value.options.length + 1
  selectedField.value.options.push({ label: `选项${n}`, value: String(n) })
}

function removeOption (index) {
  selectedField.value?.options?.splice(index, 1)
}

function onTypeChange (type) {
  const field = selectedField.value
  if (!field) return
  if (!field.props) field.props = {}
  const optionTypes = ['select', 'radio', 'checkbox']
  if (!optionTypes.includes(type)) {
    delete field.options
  } else if (!Array.isArray(field.options)) {
    field.options = defaultOptions()
  }
  if (!['input', 'textarea', 'select', 'inputNumber', 'datePicker'].includes(type)) {
    delete field.props.placeholder
  }
  if (type === 'select') field.props.placeholder = field.props.placeholder || `请选择${field.title || ''}`
  if (type === 'input') field.props.placeholder = field.props.placeholder || `请输入${field.title || ''}`
  if (type === 'textarea') field.props.placeholder = field.props.placeholder || `请输入${field.title || ''}`
  if (type === 'datePicker') field.props.placeholder = field.props.placeholder || '请选择日期'
  if (type === 'inputNumber') {
    field.props.min = field.props.min ?? 0
    field.props.max = field.props.max ?? 999999
  }
  setRequired(field, requiredFlag.value)
}

function onDragStart (index, event) {
  dragIndex.value = index
  dragType.value = 'field'
  dragOverIndex.value = index
  event.dataTransfer.effectAllowed = 'move'
  event.dataTransfer.setData('text/plain', String(index))
}

function onPaletteDragStart (type, event) {
  dragIndex.value = -1
  dragType.value = type
  dragOverIndex.value = -1
  event.dataTransfer.effectAllowed = 'copy'
  event.dataTransfer.setData('text/plain', type)
}

function clearDrag () {
  dragIndex.value = -1
  dragType.value = ''
  dragOverIndex.value = -1
}

function onDrop (targetIndex) {
  if (!dragActive.value) return
  if (dragType.value && dragType.value !== 'field') {
    const field = makeField(dragType.value)
    const insertIndex = Math.max(0, Math.min(targetIndex, fields.value.length))
    fields.value.splice(insertIndex, 0, field)
    selectedIndex.value = insertIndex
    clearDrag()
    return
  }
  if (dragIndex.value < 0 || dragIndex.value === targetIndex) {
    clearDrag()
    return
  }
  const [moved] = fields.value.splice(dragIndex.value, 1)
  const insertIndex = Math.max(0, Math.min(targetIndex, fields.value.length))
  fields.value.splice(insertIndex, 0, moved)
  selectedIndex.value = insertIndex
  clearDrag()
}

function defaultPreviewValue (field) {
  if (field.type === 'checkbox') return []
  if (field.type === 'switch') return false
  if (field.type === 'inputNumber') return field.props?.min ?? 0
  return ''
}

function previewRules (field) {
  if (!isRequired(field)) return []
  const choose = ['select', 'radio', 'checkbox', 'datePicker'].includes(field.type)
  return [{
    required: true,
    message: `${choose ? '请选择' : '请填写'}${field.title || field.field}`,
    trigger: choose ? 'change' : 'blur'
  }]
}

function resetPreview () {
  for (const k of Object.keys(previewData)) delete previewData[k]
  for (const f of fields.value) {
    if (f.field) previewData[f.field] = defaultPreviewValue(f)
  }
}

function validatePreview () {
  previewFormRef.value?.validate(valid => {
    if (valid) ElMessage.success('表单校验通过')
    else ElMessage.warning('请检查必填项')
  })
}

function parseJsonToFields (text) {
  const parsed = JSON.parse(text)
  if (!Array.isArray(parsed)) throw new Error('表单规则必须是 JSON 数组')
  return parsed.map(item => {
    const f = { ...item }
    f._uid = f._uid || `f_${Date.now()}_${Math.floor(Math.random() * 1000)}`
    if (!f.type) f.type = 'input'
    if (!f.field) f.field = nextFieldKey(f.type)
    if (!f.props) f.props = {}
    if (['select', 'radio', 'checkbox'].includes(f.type) && !Array.isArray(f.options)) {
      f.options = defaultOptions()
    }
    return f
  })
}

function syncJson () {
  jsonDraft.value = JSON.stringify(cleanFields(), null, 2)
}

function formatJson () {
  try {
    const parsed = JSON.parse(jsonDraft.value)
    jsonDraft.value = JSON.stringify(parsed, null, 2)
    ElMessage.success('JSON 已格式化')
  } catch (e) {
    ElMessage.error(`JSON 解析失败：${e.message}`)
  }
}

function applyJson () {
  try {
    const next = parseJsonToFields(jsonDraft.value)
    fields.value = next
    selectedIndex.value = next.length ? 0 : -1
    resetPreview()
    ElMessage.success('JSON 已应用到设计器')
  } catch (e) {
    ElMessage.error(`JSON 解析失败：${e.message}`)
  }
}

async function loadFormList () {
  try {
    forms.value = await jetApi.formList() || []
  } catch {
    forms.value = []
  }
}

async function selectForm (item) {
  if (item.form_key === selectedFormKey.value) return
  if (!(await confirmDiscard('当前表单有未保存修改，切换表单后修改将丢失，是否继续？'))) return
  try {
    const detail = await jetApi.formDetail(item.form_key)
    formKey.value = detail.form_key || item.form_key
    formName.value = detail.name || item.name || ''
    currentVersion.value = detail.version || null
    selectedFormKey.value = formKey.value
    fields.value = parseJsonToFields(detail.form_json || '[]')
    selectedIndex.value = fields.value.length ? 0 : -1
    tab.value = 'design'
    resetPreview()
    markClean()
  } catch (e) {
    ElMessage.error(e?.message || '加载表单失败')
  }
}

async function newForm () {
  if (!(await confirmDiscard('当前表单有未保存修改，新建表单后修改将丢失，是否继续？'))) return
  formKey.value = ''
  formName.value = ''
  currentVersion.value = null
  selectedFormKey.value = ''
  selectedIndex.value = 0
  const title = makeField('input', '申请标题')
  title.field = 'title'
  setRequired(title, true)
  const reason = makeField('textarea', '申请事由')
  reason.field = 'reason'
  setRequired(reason, true)
  fields.value = [title, reason]
  resetPreview()
  tab.value = 'design'
  markClean()
}

function validateBeforeSave () {
  if (!formKey.value.trim()) return '请填写表单标识 formKey'
  if (!fields.value.length) return '请至少添加一个字段'
  const seen = new Set()
  for (const f of fields.value) {
    if (!f.field || !String(f.field).trim()) return '存在未填写字段标识的字段'
    if (seen.has(f.field)) return `字段标识重复：${f.field}`
    seen.add(f.field)
    if (['select', 'radio', 'checkbox'].includes(f.type)) {
      const optionValues = new Set()
      for (const opt of f.options || []) {
        const value = String(opt.value ?? '').trim()
        if (!value) return `字段「${f.title || f.field}」存在空选项值`
        if (optionValues.has(value)) return `字段「${f.title || f.field}」选项值重复：${value}`
        optionValues.add(value)
      }
    }
  }
  return ''
}

async function saveForm () {
  const error = validateBeforeSave()
  if (error) {
    ElMessage.warning(error)
    return
  }
  saving.value = true
  try {
    const res = await jetApi.saveForm({
      formKey: formKey.value.trim(),
      name: formName.value.trim() || formKey.value.trim(),
      formJson: JSON.stringify(cleanFields())
    })
    currentVersion.value = res.version
    selectedFormKey.value = formKey.value.trim()
    await loadFormList()
    syncJson()
    markClean()
    ElMessage.success(`表单已保存（v${res.version}）`)
  } catch (e) {
    ElMessage.error(e?.message || '保存表单失败')
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.form-page {
  display: grid;
  grid-template-columns: 230px minmax(0, 1fr) 300px;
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
.form-sidebar {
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
.new-btn { width: 100%; margin-bottom: 10px; }
.form-list {
  flex: 1;
  overflow: auto;
  margin: 0 -4px;
  padding: 0 4px;
}
.form-item {
  padding: 9px 10px;
  border: 1px solid #eef2f7;
  border-radius: 8px;
  margin-bottom: 8px;
  cursor: pointer;
  transition: all 0.15s ease;
}
.form-item:hover {
  border-color: #bfdbfe;
  background: #f8fbff;
}
.form-item.active {
  border-color: #3b82f6;
  background: #eff6ff;
  box-shadow: 0 0 0 2px rgba(59, 130, 246, 0.08);
}
.form-item-name {
  font-size: 13px;
  font-weight: 600;
  color: #111827;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.form-item-key {
  margin-top: 3px;
  font-size: 11px;
  color: #8a96ab;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.form-item-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 6px;
}
.form-item-meta .time {
  font-size: 11px;
  color: #a0aec0;
}
.form-center {
  display: flex;
  flex-direction: column;
  min-width: 0;
}
.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 10px 12px;
  border-bottom: 1px solid #eef2f7;
  flex-wrap: wrap;
}
.toolbar-fields {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}
.toolbar-actions {
  display: flex;
  align-items: center;
  gap: 6px;
}
.design-tabs {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  padding: 0 12px;
}
.design-tabs :deep(.el-tabs__content) {
  flex: 1;
  min-height: 0;
  overflow: auto;
}
.design-tabs :deep(.el-tab-pane) {
  height: 100%;
}
.palette {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
  padding: 10px 0;
  border-bottom: 1px dashed #e8edf5;
  margin-bottom: 10px;
}
.palette-label {
  font-size: 12px;
  color: #8a96ab;
  margin-right: 2px;
}
.design-area {
  min-height: 300px;
  padding-bottom: 20px;
  border-radius: 8px;
  transition: background 0.15s ease;
}
.design-area.drag-over {
  background: #f8fbff;
  outline: 1px dashed #93c5fd;
  outline-offset: 4px;
}
.field-card.drop-target {
  border-color: #60a5fa;
  box-shadow: 0 0 0 2px rgba(59, 130, 246, 0.16);
}
.field-card {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 12px;
  border: 1px solid #e5eaf3;
  border-radius: 8px;
  margin-bottom: 8px;
  background: #fff;
  cursor: pointer;
  transition: all 0.15s ease;
}
.field-card:hover {
  border-color: #bfdbfe;
  box-shadow: 0 2px 8px rgba(59, 130, 246, 0.08);
}
.field-card.selected {
  border-color: #3b82f6;
  background: #f5f9ff;
  box-shadow: 0 0 0 2px rgba(59, 130, 246, 0.08);
}
.drag-handle {
  color: #b6c2d4;
  font-size: 14px;
  cursor: grab;
  user-select: none;
}
.field-index {
  width: 22px;
  height: 22px;
  border-radius: 50%;
  background: #eef4ff;
  color: #3b82f6;
  font-size: 11px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.field-main {
  flex: 1;
  min-width: 0;
}
.field-title {
  font-size: 13px;
  font-weight: 600;
  color: #1f2937;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.required {
  color: #ef4444;
  margin-left: 2px;
}
.field-sub {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: 4px;
}
.field-key {
  font-size: 11px;
  color: #8a96ab;
}
.field-actions {
  display: flex;
  align-items: center;
  flex-shrink: 0;
}
.preview-wrap {
  padding: 10px 4px 20px;
}
.preview-form {
  max-width: 620px;
}
.json-wrap {
  padding: 10px 0;
}
.json-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}
.muted {
  font-size: 12px;
  color: #8a96ab;
}
.json-editor :deep(textarea) {
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  font-size: 12px;
  line-height: 1.6;
}
.form-props {
  padding: 12px;
  overflow: auto;
}
.option-row {
  display: grid;
  grid-template-columns: 1fr 1fr auto;
  gap: 6px;
  margin-bottom: 6px;
}
.number-row {
  display: flex;
  align-items: center;
  gap: 6px;
}
.number-row :deep(.el-input-number) {
  width: 110px;
}
</style>
