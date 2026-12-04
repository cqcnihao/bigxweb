<template>
  <div>
    <!-- 月历视图 -->
    <el-card shadow="never">
      <template #header>
        <div class="card-header">
          <div class="header-left">
            <el-button :icon="ArrowRight" @click="shiftMonth(-1)" circle />
            <span class="month-title">{{ query.year }} 年 {{ query.month }} 月</span>
            <el-button :icon="ArrowLeft" @click="shiftMonth(1)" circle />
            <el-select v-model="query.region" style="width: 130px" @change="loadAll">
              <el-option v-for="r in REGIONS" :key="r.value" :label="r.label" :value="r.value" />
            </el-select>
            <el-button type="primary" link @click="loadMonth()">回到本月</el-button>
          </div>
          <div class="header-right">
            <el-tag v-for="t in typeTags" :key="t.value" :type="t.tag" size="small" class="legend-tag">{{ t.label }}</el-tag>
          </div>
        </div>
      </template>

      <el-table :data="calendarGrid" border stripe size="small" v-loading="loading">
        <el-table-column v-for="(w, idx) in weekHeads" :key="idx" :label="w" align="center">
          <template #default="{ row }">
            <div v-if="row.cells[idx]" class="day-cell">
              <div class="day-number">{{ row.cells[idx].day }}</div>
              <el-tag :type="typeOf(row.cells[idx]).tag" size="small" effect="light" class="day-tag">
                {{ typeOf(row.cells[idx]).label }}
              </el-tag>
              <div v-if="holidayNameOf(row.cells[idx])" class="holiday-name">{{ holidayNameOf(row.cells[idx]) }}</div>
            </div>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 节假日维护 -->
    <el-card shadow="never" class="mt16">
      <template #header>
        <div class="card-header">
          <div class="header-left">
            <span>{{ query.year }} 年节假日 / 调休定义</span>
            <el-date-picker v-model="query.yearNum" type="year" value-format="YYYY" style="width: 120px; margin-left: 12px" @change="loadAll" />
          </div>
          <div v-if="authStore.hasPermission('auth:calendar:manage')">
            <el-button type="success" plain :loading="initLoading" @click="onInit">初始化 {{ query.year }} 年日历</el-button>
            <el-button type="primary" @click="openCreate">新增节假日</el-button>
          </div>
        </div>
      </template>

      <el-table :data="holidays" border stripe v-loading="holidayLoading">
        <el-table-column prop="holidayName" label="名称" width="160" />
        <el-table-column label="类别" width="110" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="{ 1: 'danger', 2: 'warning', 3: 'info' }[row.holidayKind] || 'info'">
              {{ { 1: '国家法定', 2: '部分公民', 3: '地方/企业' }[row.holidayKind] || '国家法定' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="类型" width="120" align="center">
          <template #default="{ row }">
            <el-tag :type="row.holidayType === 1 ? 'danger' : 'success'" size="small">
              {{ row.holidayType === 1 ? '法定放假' : '调休上班' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="startDate" label="开始日期" width="130" align="center" />
        <el-table-column prop="endDate" label="结束日期" width="130" align="center" />
        <el-table-column prop="remark" label="备注" min-width="200" show-overflow-tooltip />
        <el-table-column label="操作" width="140" align="center" v-if="authStore.hasPermission('auth:calendar:manage')">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="onDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 新增/编辑弹窗 -->
    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="480px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="地区">
          <el-select v-model="form.region" style="width: 100%" :disabled="!!form.id">
            <el-option v-for="r in REGIONS" :key="r.value" :label="r.label" :value="r.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="节日类别">
          <el-select v-model="form.holidayKind" style="width: 100%">
            <el-option :value="1" label="国家法定" />
            <el-option :value="2" label="部分公民放假" />
            <el-option :value="3" label="地方/企业假" />
          </el-select>
        </el-form-item>
        <el-form-item label="类型" prop="holidayType">
          <el-radio-group v-model="form.holidayType">
            <el-radio :value="1">法定放假</el-radio>
            <el-radio :value="2">调休上班</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="名称" prop="holidayName">
          <el-input v-model="form.holidayName" placeholder="如：春节" maxlength="64" />
        </el-form-item>
        <el-form-item label="日期范围" prop="dateRange">
          <el-date-picker v-model="form.dateRange" type="daterange" value-format="YYYY-MM-DD"
                          start-placeholder="开始" end-placeholder="结束（单日选同一天）" style="width: 100%" />
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="256" placeholder="如：国务院办公厅 2027 年部分节假日安排" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onSave">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { reactive, ref, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowLeft, ArrowRight } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import { getMonthCalendar, listHolidays, addHoliday, updateHoliday, deleteHoliday, initYearCalendar, REGIONS } from '@/api/calendar'

const authStore = useAuthStore()
const weekHeads = ['周一', '周二', '周三', '周四', '周五', '周六', '周日']

const loading = ref(false)
const holidayLoading = ref(false)
const initLoading = ref(false)
const saving = ref(false)
const dialogVisible = ref(false)

const now = new Date()
const query = reactive({ year: now.getFullYear(), month: now.getMonth() + 1, yearNum: String(now.getFullYear()), region: 'CN' })
const monthDays = ref([])
const holidays = ref([])

const form = reactive({ id: null, region: 'CN', holidayKind: 1, holidayType: 1, holidayName: '', dateRange: [], remark: '' })
const rules = {
  holidayName: [{ required: true, message: '请输入节假日名称', trigger: 'blur' }],
  dateRange: [{ required: true, message: '请选择日期范围', trigger: 'change' }]
}

const typeTags = [
  { value: 1, label: '工作日', tag: 'info' },
  { value: 2, label: '周末', tag: 'warning' },
  { value: 3, label: '节假日', tag: 'danger' },
  { value: 4, label: '调休上班', tag: 'success' }
]

function typeOf(day) {
  return typeTags.find(t => t.value === day.dayType) || typeTags[0]
}

/** 节假日名称：从 holidayId 反查定义列表 */
const holidayMap = computed(() => {
  const map = {}
  holidays.value.forEach(h => { map[h.id] = h })
  return map
})

function holidayNameOf(day) {
  if (!day.holidayId) return ''
  const h = holidayMap.value[day.holidayId]
  if (!h) return ''
  return h.holidayType === 1 ? h.holidayName : `${h.holidayName}（补班）`
}

/** 6 行 × 7 列月历网格：首列周一，前置上月留白为 null */
const calendarGrid = computed(() => {
  const days = monthDays.value
  if (!days.length) return []
  const rows = []
  let week = { cells: new Array(7).fill(null) }
  days.forEach(d => {
    const col = d.weekDay - 1 // 1=周一 → 0
    week.cells[col] = d
    if (col === 6) {
      rows.push(week)
      week = { cells: new Array(7).fill(null) }
    }
  })
  if (week.cells.some(c => c)) rows.push(week)
  return rows
})

/** 请求序号守卫：快速切换地区/月份时丢弃过期响应，防止慢请求覆盖新数据。
 *  两类请求各自独立计数——loadAll 同时发起月视图与定义列表，共享计数器会误杀先返回者 */
let monthSeq = 0
let holidaySeq = 0

async function loadMonth() {
  const seq = ++monthSeq
  loading.value = true
  try {
    const res = await getMonthCalendar(query.year, query.month, query.region)
    if (seq !== monthSeq) return
    monthDays.value = res.data || []
  } finally {
    if (seq === monthSeq) loading.value = false
  }
}

async function loadHolidays() {
  const seq = ++holidaySeq
  holidayLoading.value = true
  try {
    const res = await listHolidays(query.year, query.region)
    if (seq !== holidaySeq) return
    holidays.value = res.data || []
  } finally {
    if (seq === holidaySeq) holidayLoading.value = false
  }
}

function loadAll() {
  query.year = Number(query.yearNum) || now.getFullYear()
  loadMonth()
  loadHolidays()
}

function shiftMonth(delta) {
  let { year, month } = query
  month += delta
  if (month < 1) { year -= 1; month = 12 }
  if (month > 12) { year += 1; month = 1 }
  query.year = year
  query.month = month
  query.yearNum = String(year)
  loadAll()
}

/** 弹窗标题：编辑态显示原定义名 */
const dialogTitle = computed(() => form.id ? `编辑 - ${form.holidayName || '节假日定义'}` : (form.holidayType === 1 ? '新增法定放假' : '新增调休上班'))

function openCreate() {
  form.id = null
  form.region = query.region
  form.holidayKind = 1
  form.holidayType = 1
  form.holidayName = ''
  form.dateRange = []
  form.remark = ''
  dialogVisible.value = true
}

function openEdit(row) {
  form.id = row.id
  form.region = row.region || 'CN'
  form.holidayKind = row.holidayKind || 1
  form.holidayType = row.holidayType
  form.holidayName = row.holidayName
  form.dateRange = [row.startDate, row.endDate]
  form.remark = row.remark || ''
  dialogVisible.value = true
}

async function onSave() {
  if (!form.holidayName) { ElMessage.warning('请输入节假日名称'); return }
  if (!form.dateRange || form.dateRange.length !== 2) { ElMessage.warning('请选择日期范围'); return }
  saving.value = true
  try {
    const data = {
      region: form.region,
      holidayKind: form.holidayKind,
      holidayType: form.holidayType,
      holidayName: form.holidayName,
      startDate: form.dateRange[0],
      endDate: form.dateRange[1],
      remark: form.remark
    }
    if (form.id) {
      await updateHoliday(form.id, data)
    } else {
      await addHoliday(data)
    }
    ElMessage.success('保存成功，区间日历已刷新')
    dialogVisible.value = false
    loadAll()
  } finally {
    saving.value = false
  }
}

async function onDelete(row) {
  await ElMessageBox.confirm(`删除「${row.holidayName}」后，区间日历将重置为按星期的基础类型，确认删除？`, '提示', { type: 'warning' })
  await deleteHoliday(row.id)
  ElMessage.success('已删除')
  loadAll()
}

async function onInit() {
  await ElMessageBox.confirm(`初始化 ${query.year} 年基础日历？已标注的节假日不受影响（幂等）。`, '提示', { type: 'info' })
  initLoading.value = true
  try {
    await initYearCalendar(query.year, query.region)
    ElMessage.success('初始化完成')
    loadAll()
  } finally {
    initLoading.value = false
  }
}

onMounted(loadAll)
</script>

<style scoped>
.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.header-left {
  display: flex;
  align-items: center;
}
.month-title {
  font-size: 16px;
  font-weight: 600;
  margin: 0 12px;
  min-width: 110px;
  display: inline-block;
  text-align: center;
}
.legend-tag {
  margin-left: 8px;
}
.mt16 {
  margin-top: 16px;
}
.day-cell {
  padding: 4px 0;
}
.day-number {
  font-weight: 600;
  margin-bottom: 4px;
}
.day-tag {
  transform: scale(0.9);
}
.holiday-name {
  font-size: 12px;
  color: #e6a23c;
  margin-top: 2px;
}
</style>
