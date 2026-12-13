<template>
  <el-dialog
    :model-value="modelValue"
    @update:model-value="$emit('update:modelValue', $event)"
    title="Cron 表达式生成器"
    width="780px"
    destroy-on-close
    append-to-body
  >
    <div class="cron-editor">
      <div class="cron-block">
        <span class="cron-label">快捷模式</span>
        <div class="cron-quick">
          <el-button
            v-for="t in quickTemplates"
            :key="t.label"
            size="small"
            :type="expression === t.cron ? 'primary' : ''"
            @click="applyTemplate(t.cron)"
          >{{ t.label }}</el-button>
        </div>
      </div>

      <div class="cron-block">
        <span class="cron-label">表达式</span>
        <el-input v-model="expression" placeholder="秒 分 时 日 月 周 [年]，如：0 0/5 * * * ?">
          <template #append>
            <el-button @click="parseExpression">解析</el-button>
          </template>
        </el-input>
        <div class="cron-hint">格式：秒 分 时 日 月 周 [年]，共 6~7 位。修改下方选择会自动生成表达式，也可直接编辑后点“解析”。</div>
      </div>

      <el-tabs v-model="activeField" class="cron-tabs">
        <el-tab-pane v-for="f in fields" :key="f.key" :label="f.label" :name="f.key">
          <el-radio-group v-model="config[f.key].type" size="small" class="cron-mode">
            <el-radio value="every">每{{ f.unit }}</el-radio>
            <el-radio value="specify">指定</el-radio>
            <el-radio value="interval">间隔</el-radio>
            <el-radio value="range">范围</el-radio>
            <el-radio v-if="f.key === 'day' || f.key === 'week'" value="unspecified">不指定</el-radio>
          </el-radio-group>

          <div v-if="config[f.key].type === 'specify'" class="cron-values">
            <el-checkbox-group v-model="config[f.key].values">
              <el-checkbox v-for="v in f.values" :key="v" :value="v" size="small">{{ f.pad ? pad(v) : v }}</el-checkbox>
            </el-checkbox-group>
          </div>

          <div v-else-if="config[f.key].type === 'interval'" class="cron-row">
            <span>从</span>
            <el-select v-model="config[f.key].start" size="small" style="width: 96px">
              <el-option v-for="v in f.values" :key="v" :label="f.pad ? pad(v) : v" :value="v" />
            </el-select>
            <span>开始，每</span>
            <el-input-number v-model="config[f.key].step" size="small" :min="1" :max="f.maxStep" controls-position="right" />
            <span>{{ f.unit }}</span>
          </div>

          <div v-else-if="config[f.key].type === 'range'" class="cron-row">
            <span>从</span>
            <el-select v-model="config[f.key].start" size="small" style="width: 96px">
              <el-option v-for="v in f.values" :key="v" :label="f.pad ? pad(v) : v" :value="v" />
            </el-select>
            <span>到</span>
            <el-select v-model="config[f.key].end" size="small" style="width: 96px">
              <el-option v-for="v in f.values" :key="v" :label="f.pad ? pad(v) : v" :value="v" />
            </el-select>
          </div>

          <div v-else class="cron-empty">{{ config[f.key].type === 'every' ? '每个' + f.unit + '都执行' : '该字段不参与调度' }}</div>
        </el-tab-pane>
      </el-tabs>

      <div class="cron-hint">提示：Quartz 中“日”和“周”必须有一个为“不指定(?)，设置其中一个后另一个会自动变为“不指定”。</div>
    </div>

    <template #footer>
      <el-button @click="$emit('update:modelValue', false)">取消</el-button>
      <el-button type="primary" @click="onConfirm">确定</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  cron: { type: String, default: '' }
})
const emit = defineEmits(['update:modelValue', 'confirm'])

function range(start, end) {
  const arr = []
  for (let i = start; i <= end; i++) arr.push(i)
  return arr
}

const fields = [
  { key: 'second', label: '秒', unit: '秒', values: range(0, 59), maxStep: 59, pad: true },
  { key: 'minute', label: '分', unit: '分钟', values: range(0, 59), maxStep: 59, pad: true },
  { key: 'hour', label: '时', unit: '小时', values: range(0, 23), maxStep: 23, pad: true },
  { key: 'day', label: '日', unit: '天', values: range(1, 31), maxStep: 31 },
  { key: 'month', label: '月', unit: '月', values: range(1, 12), maxStep: 12 },
  { key: 'week', label: '周', unit: '周', values: range(1, 7), maxStep: 7 },
  { key: 'year', label: '年', unit: '年', values: range(2020, 2099), maxStep: 80 }
]

function defaultConfig() {
  const c = {}
  fields.forEach(f => {
    c[f.key] = {
      // Quartz 要求 day-of-month 与 day-of-week 恰好一个为 '?'，默认让「周」为 '?'、「日」为 '*'
      type: f.key === 'week' ? 'unspecified' : 'every',
      values: [],
      start: f.values[0],
      end: f.values[f.values.length - 1],
      step: 1
    }
  })
  return c
}

const config = reactive(defaultConfig())
const expression = ref('')
const activeField = ref('second')

const quickTemplates = [
  { label: '每秒', cron: '* * * * * ?' },
  { label: '每分钟', cron: '0 * * * * ?' },
  { label: '每5分钟', cron: '0 0/5 * * * ?' },
  { label: '每10分钟', cron: '0 0/10 * * * ?' },
  { label: '每小时', cron: '0 0 * * * ?' },
  { label: '每天0点', cron: '0 0 0 * * ?' },
  { label: '每天8:30', cron: '0 30 8 * * ?' },
  { label: '每周一9点', cron: '0 0 9 ? * 2' },
  { label: '每月1号', cron: '0 0 0 1 * ?' },
  { label: '每年1月1日', cron: '0 0 0 1 1 ?' }
]

function pad(n) {
  return String(n).padStart(2, '0')
}

function fieldValue(f, c) {
  switch (c.type) {
    case 'every': return '*'
    case 'unspecified': return '?'
    case 'specify': return c.values.length ? [...c.values].sort((a, b) => a - b).join(',') : '*'
    case 'interval': return c.start + '/' + c.step
    case 'range': return c.start + '-' + c.end
    default: return '*'
  }
}

function buildExpression() {
  const parts = fields.map(f => fieldValue(f, config[f.key]))
  if (config.year.type === 'every') parts.pop()
  return parts.join(' ')
}

let parsing = false
watch(config, () => {
  if (!parsing) expression.value = buildExpression()
}, { deep: true, flush: 'sync' })

function applyTemplate(cron) {
  expression.value = cron
  parseExpression()
}

function parseExpression() {
  const parts = expression.value.trim().split(/\s+/)
  if (parts.length < 6 || parts.length > 7) return
  parsing = true
  fields.forEach((f, i) => {
    const token = parts[i]
    if (token === undefined) return
    const c = config[f.key]
    if (token === '*') {
      c.type = 'every'
    } else if (token === '?') {
      c.type = 'unspecified'
    } else if (token.includes('/')) {
      const seg = token.split('/')
      c.type = 'interval'
      c.start = seg[0] === '*' ? f.values[0] : Number(seg[0])
      c.step = Number(seg[1]) || 1
    } else if (token.includes('-')) {
      const seg = token.split('-')
      c.type = 'range'
      c.start = Number(seg[0])
      c.end = Number(seg[1])
    } else if (token.includes(',')) {
      c.type = 'specify'
      c.values = token.split(',').map(Number).filter(n => !Number.isNaN(n))
    } else {
      c.type = 'specify'
      c.values = [Number(token)]
    }
  })
  if (parts.length === 6) config.year.type = 'every'
  parsing = false
}

// Quartz 规则：day-of-month 与 day-of-week 必须恰好一个为 '?'。
// 最后编辑的那个字段由用户决定，另一个字段自动取反，保证不会同时为 '?' 或同时为具体值。
let syncingDayWeek = false
function enforceDayWeek(edited) {
  if (syncingDayWeek || parsing) return
  syncingDayWeek = true
  if (edited === 'day') {
    config.week.type = config.day.type === 'unspecified' ? 'every' : 'unspecified'
  } else {
    config.day.type = config.week.type === 'unspecified' ? 'every' : 'unspecified'
  }
  syncingDayWeek = false
}
watch(() => config.day.type, () => enforceDayWeek('day'), { flush: 'sync' })
watch(() => config.week.type, () => enforceDayWeek('week'), { flush: 'sync' })

watch(() => props.modelValue, visible => {
  if (visible) {
    parsing = true
    Object.assign(config, defaultConfig())
    parsing = false
    expression.value = props.cron || buildExpression()
    if (props.cron) parseExpression()
    activeField.value = 'second'
  }
})

function onConfirm() {
  const cron = expression.value.trim()
  const parts = cron.split(/\s+/)
  if (parts.length < 6 || parts.length > 7) {
    ElMessage.warning('Cron 表达式必须是 6 或 7 段（秒 分 时 日 月 周 [年]），当前只有 ' + parts.length + ' 段')
    return
  }
  // 第 4 段是「日」、第 6 段是「周」，Quartz 不允许两者同时为 '?'
  if (parts[3] === '?' && parts[5] === '?') {
    ElMessage.warning('「日」和「周」不能同时为 ?，至少一个需为 * 或具体值')
    return
  }
  emit('confirm', cron)
  emit('update:modelValue', false)
}
</script>

<style scoped>
.cron-editor { padding: 4px 2px; }
.cron-block { margin-bottom: 14px; }
.cron-label { display: block; font-size: 13px; color: #606266; margin-bottom: 6px; font-weight: 600; }
.cron-quick { display: flex; flex-wrap: wrap; gap: 6px; }
.cron-tabs { margin-top: 4px; }
.cron-mode { display: flex; flex-wrap: wrap; gap: 14px; margin: 8px 0 14px; }
.cron-values { max-height: 190px; overflow-y: auto; border: 1px solid #ebeef5; border-radius: 4px; padding: 8px; }
.cron-row { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.cron-empty { color: #909399; font-size: 13px; padding: 12px 0; }
.cron-hint { font-size: 12px; color: #909399; line-height: 1.5; margin-top: 6px; }
</style>
