<template>
  <el-form v-if="fields.length" ref="formRef" :model="formData" :rules="rules" label-width="110px" class="dynamic-form">
    <el-form-item v-for="f in fields" :key="f.key" :label="f.label || f.key" :prop="f.key">
      <el-input v-if="!f.type || f.type === 'input'" v-model="formData[f.key]" :placeholder="f.placeholder || '请输入'" />
      <el-input v-else-if="f.type === 'textarea'" v-model="formData[f.key]" type="textarea" :rows="3" :placeholder="f.placeholder || '请输入'" />
      <el-input-number v-else-if="f.type === 'number'" v-model="formData[f.key]" :placeholder="f.placeholder" style="width: 100%" :precision="f.precision" />
      <el-date-picker v-else-if="f.type === 'date'" v-model="formData[f.key]" type="date" value-format="YYYY-MM-DD" :placeholder="f.placeholder || '选择日期'" style="width: 100%" />
      <el-date-picker v-else-if="f.type === 'datetime'" v-model="formData[f.key]" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" :placeholder="f.placeholder || '选择时间'" style="width: 100%" />
      <el-select v-else-if="f.type === 'select'" v-model="formData[f.key]" :placeholder="f.placeholder || '请选择'" clearable style="width: 100%">
        <el-option v-for="opt in toOptions(f)" :key="String(opt.value)" :label="opt.label" :value="opt.value" />
      </el-select>
      <el-radio-group v-else-if="f.type === 'radio'" v-model="formData[f.key]">
        <el-radio v-for="opt in toOptions(f)" :key="String(opt.value)" :value="opt.value">{{ opt.label }}</el-radio>
      </el-radio-group>
      <el-switch v-else-if="f.type === 'switch'" v-model="formData[f.key]" />
      <span v-else style="color: #909399; font-size: 12px;">暂不支持类型 {{ f.type }}</span>
    </el-form-item>
  </el-form>
  <div v-else class="dynamic-form-empty">未定义表单</div>
</template>

<script setup>
/**
 * 流程动态表单渲染器
 * Schema 约定（flow_form_definition.form_schema）：
 * { "fields": [ { "key": "leaveDays", "label": "请假天数",
 *     "type": "input|textarea|number|date|datetime|select|radio|switch",
 *     "required": true, "placeholder": "...", "options": [{"label":"选项","value":"v"}] } ] }
 * 办理任务时通过 v-model 取整体数据作为流程变量提交。
 */
import { ref, computed, watch, defineModel } from 'vue'

const props = defineProps({
  schema: { type: [String, Object], default: '' }
})
const modelValue = defineModel({ type: Object, default: () => ({}) })

const formRef = ref(null)
const formData = ref({})

const parsed = computed(() => {
  if (!props.schema) return {}
  try {
    return typeof props.schema === 'string' ? JSON.parse(props.schema) : props.schema
  } catch (e) {
    return {}
  }
})

const fields = computed(() => Array.isArray(parsed.value?.fields) ? parsed.value.fields : [])

function toOptions(f) {
  if (!Array.isArray(f.options)) return []
  return f.options.map(o => (typeof o === 'object' ? o : { label: String(o), value: o }))
}

const rules = computed(() => {
  const r = {}
  for (const f of fields.value) {
    if (f.required) r[f.key] = [{ required: true, message: `请填写${f.label || f.key}`, trigger: 'blur' }]
  }
  return r
})

watch(fields, (nf) => {
  const next = {}
  for (const f of nf) {
    next[f.key] = formData.value[f.key] ?? (f.type === 'switch' ? false : (f.type === 'number' ? undefined : ''))
  }
  formData.value = next
}, { immediate: true })

watch(formData, (v) => { modelValue.value = v }, { deep: true })

function validate() {
  if (!formRef.value) return Promise.resolve()
  return formRef.value.validate()
}

defineExpose({ validate })
</script>

<style scoped>
.dynamic-form { padding: 4px 8px 0; }
.dynamic-form-empty { color: #909399; font-size: 13px; padding: 8px; }
</style>
