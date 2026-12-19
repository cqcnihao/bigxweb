<template>
  <div class="approval-page">
    <div class="page-toolbar card">
      <div class="toolbar-left">
        <el-icon class="title-icon"><Stamp /></el-icon>
        <span class="toolbar-title">审批工作台</span>
        <el-tag size="small" effect="plain">当前用户：{{ currentUser }}</el-tag>
        <el-tag v-if="mineFallbackSystem" size="small" type="warning" effect="plain">演示模式：发起人 system</el-tag>
      </div>
      <div class="toolbar-right">
        <el-button size="small" :icon="Refresh" :loading="loading" @click="loadAll">刷新</el-button>
        <el-button size="small" type="primary" :icon="Plus" @click="openStartDialog">发起流程</el-button>
      </div>
    </div>

    <div class="card approval-card">
      <el-tabs v-model="activeTab" class="approval-tabs">
        <el-tab-pane :label="`我的待办${todoTasks.length ? ' (' + todoTasks.length + ')' : ''}`" name="todo">
          <el-table v-if="pagedTodo.length" :data="pagedTodo" size="small" v-loading="loading" stripe>
            <el-table-column prop="name" label="任务名称" min-width="130" />
            <el-table-column prop="processInstanceId" label="流程实例" min-width="220" show-overflow-tooltip />
            <el-table-column label="办理人" width="120">
              <template #default="{ row }">
                <el-tag v-if="row.assignee" size="small" effect="plain">{{ row.assignee }}</el-tag>
                <el-tag v-else size="small" type="warning" effect="plain">未认领</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="创建时间" width="160">
              <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="290" fixed="right">
              <template #default="{ row }">
                <el-button size="small" type="primary" @click="openTask(row)">办理</el-button>
                <el-button size="small" type="success" @click="handleApprove(row)">通过</el-button>
                <el-button size="small" type="danger" @click="handleReject(row)">驳回</el-button>
                <el-dropdown trigger="click" @command="cmd => handleTodoMore(cmd, row)">
                  <el-button size="small">更多<el-icon class="el-icon--right"><ArrowDown /></el-icon></el-button>
                  <template #dropdown>
                    <el-dropdown-menu>
                      <el-dropdown-item command="transfer">转办</el-dropdown-item>
                      <el-dropdown-item command="delegate">前加签</el-dropdown-item>
                      <el-dropdown-item v-if="!row.assignee" command="claim">认领任务</el-dropdown-item>
                      <el-dropdown-item command="return" divided>打回节点</el-dropdown-item>
                    </el-dropdown-menu>
                  </template>
                </el-dropdown>
              </template>
            </el-table-column>
          </el-table>
          <el-pagination
            v-if="todoTotal > pageSize"
            v-model:current-page="todoPage"
            :page-size="pageSize"
            :total="todoTotal"
            layout="total, prev, pager, next"
            small
            background
            class="pager"
          />
          <el-empty v-if="!loading && !todoTasks.length" description="暂无待办任务" :image-size="70" />
        </el-tab-pane>

        <el-tab-pane :label="`我的已办${finishedTasks.length ? ' (' + finishedTasks.length + ')' : ''}`" name="finished">
          <el-table v-if="pagedFinished.length" :data="pagedFinished" size="small" stripe>
            <el-table-column prop="name" label="任务名称" min-width="140" />
            <el-table-column prop="processInstanceId" label="流程实例" min-width="220" show-overflow-tooltip />
            <el-table-column label="办结时间" width="180">
              <template #default="{ row }">{{ formatTime(row.endTime) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="140">
              <template #default="{ row }">
                <el-button size="small" @click="openTrace(row)">查看轨迹</el-button>
              </template>
            </el-table-column>
          </el-table>
          <el-pagination
            v-if="finishedTotal > pageSize"
            v-model:current-page="finishedPage"
            :page-size="pageSize"
            :total="finishedTotal"
            layout="total, prev, pager, next"
            small
            background
            class="pager"
          />
          <el-empty v-if="!loading && !finishedTasks.length" description="暂无已办任务" :image-size="70" />
        </el-tab-pane>

        <el-tab-pane :label="`我发起的${myInstances.length ? ' (' + myInstances.length + ')' : ''}`" name="mine">
          <el-alert
            v-if="mineFallbackSystem"
            title="当前演示环境未开启身份头，流程发起人固定为 system，已自动展示 system 发起的流程；右上角切换用户为 system 可保持该视图。"
            type="warning"
            :closable="false"
            show-icon
            class="mb10"
          />
          <el-table v-if="pagedMine.length" :data="pagedMine" size="small" stripe>
            <el-table-column label="流程名称" min-width="130" show-overflow-tooltip>
              <template #default="{ row }">{{ row.processName || row.processDefinitionKey || '-' }}</template>
            </el-table-column>
            <el-table-column label="当前节点" width="110" show-overflow-tooltip>
              <template #default="{ row }">{{ row.ended ? '-' : (row.currentTaskName || '-') }}</template>
            </el-table-column>
            <el-table-column prop="processInstanceId" label="流程实例" min-width="200" show-overflow-tooltip />
            <el-table-column prop="businessKey" label="业务键" min-width="110" show-overflow-tooltip>
              <template #default="{ row }">{{ row.businessKey || '-' }}</template>
            </el-table-column>
            <el-table-column label="状态" width="85">
              <template #default="{ row }">
                <el-tag size="small" :type="row.ended ? 'info' : 'success'" effect="plain">
                  {{ row.ended ? '已结束' : '进行中' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="发起时间" width="155">
              <template #default="{ row }">{{ formatTime(row.startTime) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="225" fixed="right">
              <template #default="{ row }">
                <el-button size="small" @click="openProcess(row)">查看详情</el-button>
                <el-button
                  v-if="!row.ended && row.taskId"
                  size="small"
                  type="primary"
                  plain
                  @click="handleUrge(row)"
                >催办</el-button>
                <el-button v-if="!row.ended" size="small" type="warning" @click="handleWithdraw(row)">撤回</el-button>
              </template>
            </el-table-column>
          </el-table>
          <el-pagination
            v-if="mineTotal > pageSize"
            v-model:current-page="minePage"
            :page-size="pageSize"
            :total="mineTotal"
            layout="total, prev, pager, next"
            small
            background
            class="pager"
          />
          <el-empty v-if="!loading && !myInstances.length" description="暂无发起的流程" :image-size="70" />
        </el-tab-pane>

        <el-tab-pane name="cc">
          <template #label>
            抄送我的
            <el-badge v-if="ccUnreadCount > 0" :value="ccUnreadCount" class="tab-badge" />
          </template>
          <el-table v-if="pagedCc.length" :data="pagedCc" size="small" stripe>
            <el-table-column label="流程名称" min-width="130" show-overflow-tooltip>
              <template #default="{ row }">{{ row.process_name || '-' }}</template>
            </el-table-column>
            <el-table-column label="申请标题" min-width="130" show-overflow-tooltip>
              <template #default="{ row }">{{ row.title || '-' }}</template>
            </el-table-column>
            <el-table-column prop="process_instance_id" label="流程实例" min-width="200" show-overflow-tooltip />
            <el-table-column prop="from_user_id" label="抄送人" width="110" />
            <el-table-column label="状态" width="90">
              <template #default="{ row }">
                <el-tag size="small" :type="Number(row.read_flag) ? 'info' : 'danger'" effect="plain">
                  {{ Number(row.read_flag) ? '已读' : '未读' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="抄送时间" width="160">
              <template #default="{ row }">{{ formatTime(row.cc_time) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="160">
              <template #default="{ row }">
                <el-button v-if="!Number(row.read_flag)" size="small" type="primary" @click="markCcRead(row)">标为已读</el-button>
                <el-button size="small" @click="openCcTrace(row)">轨迹</el-button>
              </template>
            </el-table-column>
          </el-table>
          <el-pagination
            v-if="ccTotal > pageSize"
            v-model:current-page="ccPage"
            :page-size="pageSize"
            :total="ccTotal"
            layout="total, prev, pager, next"
            small
            background
            class="pager"
          />
          <el-empty v-if="!loading && !ccRows.length" description="暂无抄送" :image-size="70" />
        </el-tab-pane>
      </el-tabs>
    </div>

    <el-drawer v-model="drawerVisible" :title="drawerTitle" size="640px" destroy-on-close>
      <div v-loading="drawerLoading" class="drawer-body">
        <template v-if="drawerMode === 'task'">
          <el-tabs v-model="drawerTab">
            <el-tab-pane label="任务信息" name="info">
              <el-descriptions :column="2" border size="small">
                <el-descriptions-item label="任务名称">{{ activeTask?.name || '-' }}</el-descriptions-item>
                <el-descriptions-item label="办理人">{{ activeTask?.assignee || '未认领' }}</el-descriptions-item>
                <el-descriptions-item label="任务 ID" :span="2">{{ activeTask?.taskId }}</el-descriptions-item>
                <el-descriptions-item label="流程实例" :span="2">{{ activeTask?.processInstanceId }}</el-descriptions-item>
                <el-descriptions-item label="创建时间" :span="2">{{ formatTime(activeTask?.createTime) }}</el-descriptions-item>
              </el-descriptions>
              <el-divider content-position="left">流程变量 / 表单数据</el-divider>
              <el-descriptions v-if="variableEntries.length" :column="1" border size="small">
                <el-descriptions-item v-for="item in variableEntries" :key="item.key" :label="item.key">
                  <span class="var-value">{{ item.value }}</span>
                </el-descriptions-item>
              </el-descriptions>
              <el-empty v-else description="暂无流程变量" :image-size="60" />
            </el-tab-pane>
            <el-tab-pane label="流转轨迹" name="trace">
              <el-timeline v-if="traceSteps.length">
                <el-timeline-item
                  v-for="(step, i) in traceSteps"
                  :key="i"
                  :timestamp="formatTime(step.startTime)"
                  placement="top"
                >
                  <div class="trace-name">{{ step.name || step.activityId }}</div>
                  <div class="trace-meta">
                    <span v-if="step.activityType">类型：{{ activityTypeLabel(step.activityType) }}</span>
                    <span>节点：{{ step.activityId }}</span>
                    <span v-if="step.assignee">办理人：{{ step.assignee }}</span>
                    <span v-if="step.endTime">完成：{{ formatTime(step.endTime) }}</span>
                  </div>
                </el-timeline-item>
              </el-timeline>
              <el-empty v-else description="暂无轨迹" :image-size="60" />
            </el-tab-pane>
          </el-tabs>
          <div class="drawer-footer">
            <el-button type="success" @click="handleApprove(activeTask)">通过</el-button>
            <el-button type="danger" @click="handleReject(activeTask)">驳回</el-button>
            <el-button @click="handleTransfer(activeTask)">转办</el-button>
            <el-button @click="handleDelegate(activeTask)">前加签</el-button>
            <el-button v-if="!activeTask?.assignee" @click="handleClaim(activeTask)">认领</el-button>
            <el-button @click="handleReturn(activeTask)">打回节点</el-button>
          </div>
        </template>

        <template v-else-if="drawerMode === 'trace'">
          <el-descriptions :column="1" border size="small" class="mb10">
            <el-descriptions-item label="任务名称">{{ activeTask?.name || '-' }}</el-descriptions-item>
            <el-descriptions-item label="流程实例">{{ activeTask?.processInstanceId }}</el-descriptions-item>
          </el-descriptions>
          <el-timeline v-if="traceSteps.length">
            <el-timeline-item
              v-for="(step, i) in traceSteps"
              :key="i"
              :timestamp="formatTime(step.startTime)"
              placement="top"
            >
              <div class="trace-name">{{ step.name || step.activityId }}</div>
              <div class="trace-meta">
                <span v-if="step.activityType">类型：{{ activityTypeLabel(step.activityType) }}</span>
                <span>节点：{{ step.activityId }}</span>
                <span v-if="step.assignee">办理人：{{ step.assignee }}</span>
                <span v-if="step.endTime">完成：{{ formatTime(step.endTime) }}</span>
              </div>
            </el-timeline-item>
          </el-timeline>
          <el-empty v-else description="暂无轨迹" :image-size="60" />
        </template>

        <template v-else>
          <el-descriptions :column="2" border size="small">
            <el-descriptions-item label="流程名称" :span="2">{{ activeProcess?.processName || activeProcess?.processDefinitionKey || '-' }}</el-descriptions-item>
            <el-descriptions-item label="定义 Key">{{ activeProcess?.processDefinitionKey || '-' }}</el-descriptions-item>
            <el-descriptions-item label="状态">
              <el-tag size="small" :type="activeProcess?.ended ? 'info' : 'success'" effect="plain">
                {{ activeProcess?.ended ? '已结束' : '进行中' }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="流程实例" :span="2">{{ activeProcess?.processInstanceId || '-' }}</el-descriptions-item>
            <el-descriptions-item label="业务键">{{ activeProcess?.businessKey || '-' }}</el-descriptions-item>
            <el-descriptions-item label="申请标题">{{ processTitle || '-' }}</el-descriptions-item>
            <el-descriptions-item label="发起时间">{{ formatTime(activeProcess?.startTime) }}</el-descriptions-item>
            <el-descriptions-item label="结束时间">{{ formatTime(activeProcess?.endTime) }}</el-descriptions-item>
          </el-descriptions>
          <el-divider content-position="left">流程变量</el-divider>
          <el-descriptions v-if="processVariableEntries.length" :column="1" border size="small">
            <el-descriptions-item v-for="item in processVariableEntries" :key="item.key" :label="item.key">
              <span class="var-value">{{ item.value }}</span>
            </el-descriptions-item>

          </el-descriptions>
          <el-empty v-else description="暂无流程变量" :image-size="60" />
          <el-divider content-position="left">任务记录</el-divider>
          <el-table v-if="activeProcess?.tasks?.length" :data="activeProcess.tasks" size="small" stripe>
            <el-table-column prop="name" label="任务名称" />
            <el-table-column label="办理人" width="120">
              <template #default="{ row }">{{ row.assignee || '-' }}</template>
            </el-table-column>
            <el-table-column label="时间" width="180">
              <template #default="{ row }">{{ formatTime(row.endTime || row.createTime) }}</template>
            </el-table-column>
          </el-table>
          <el-empty v-else description="暂无任务记录" :image-size="60" />
          <div class="drawer-footer">
            <el-button v-if="activeProcess && !activeProcess.ended" type="warning" @click="handleWithdraw(activeProcess)">
              撤回流程
            </el-button>
            <el-button @click="drawerVisible = false">关闭</el-button>
          </div>
        </template>
      </div>
    </el-drawer>

    <el-dialog v-model="startVisible" title="发起流程" width="640px" top="5vh" destroy-on-close>
      <el-form label-position="top" size="small">
        <el-form-item label="已部署流程" required>
          <el-select
            v-model="startForm.modelId"
            placeholder="请选择已部署流程"
            filterable
            style="width: 100%"
            @change="onStartModelChange"
          >
            <el-option
              v-for="m in oaModels"
              :key="m.id"
              :label="`${m.name || m.model_key}（${m.model_key} v${m.version}）`"
              :value="String(m.id)"
            />
          </el-select>
        </el-form-item>
        <el-form-item v-if="!startFields.length" label="申请标题">
          <el-input v-model="startForm.title" placeholder="如：张三的请假申请" />
        </el-form-item>
        <el-form-item label="业务键 businessKey">
          <el-input v-model="startForm.businessKey" placeholder="可选，便于关联业务单据" />
        </el-form-item>
      </el-form>

      <template v-if="startFields.length">
        <el-divider content-position="left">申请表单（{{ startFields.length }} 项）</el-divider>
        <el-form
          ref="startDynamicRef"
          :model="startData"
          :rules="startRules"
          label-position="top"
          size="small"
          class="start-form-scroll"
        >
          <el-form-item
            v-for="field in startFields"
            :key="field.field"
            :label="field.title || field.field"
            :prop="field.field"
            :class="{ 'span-2': field.type === 'textarea' || field.type === 'checkbox' }"
          >
            <el-input
              v-if="!field.type || field.type === 'input'"
              v-model="startData[field.field]"
              :placeholder="field.props?.placeholder || `请输入${field.title || ''}`"
              clearable
            />
            <el-input
              v-else-if="field.type === 'textarea'"
              v-model="startData[field.field]"
              type="textarea"
              :rows="3"
              :placeholder="field.props?.placeholder || `请输入${field.title || ''}`"
            />
            <el-input-number
              v-else-if="field.type === 'inputNumber'"
              v-model="startData[field.field]"
              :min="field.props?.min ?? 0"
              :max="field.props?.max ?? 999999"
              controls-position="right"
            />
            <el-select
              v-else-if="field.type === 'select'"
              v-model="startData[field.field]"
              :placeholder="field.props?.placeholder || `请选择${field.title || ''}`"
              clearable
              style="width: 100%"
            >
              <el-option v-for="opt in field.options || []" :key="opt.value" :label="opt.label" :value="opt.value" />
            </el-select>
            <el-radio-group v-else-if="field.type === 'radio'" v-model="startData[field.field]">
              <el-radio v-for="opt in field.options || []" :key="opt.value" :value="opt.value">{{ opt.label }}</el-radio>
            </el-radio-group>
            <el-checkbox-group v-else-if="field.type === 'checkbox'" v-model="startData[field.field]">
              <el-checkbox v-for="opt in field.options || []" :key="opt.value" :value="opt.value">{{ opt.label }}</el-checkbox>
            </el-checkbox-group>
            <el-date-picker
              v-else-if="field.type === 'datePicker'"
              v-model="startData[field.field]"
              type="date"
              value-format="YYYY-MM-DD"
              :placeholder="field.props?.placeholder || '请选择日期'"
              style="width: 100%"
            />
            <el-switch v-else-if="field.type === 'switch'" v-model="startData[field.field]" />
            <el-input v-else v-model="startData[field.field]" />
          </el-form-item>
        </el-form>
      </template>

      <div class="start-extra">
        <div class="start-label">抄送人（可选）</div>
        <el-input v-model="startForm.ccUserIds" size="small" placeholder="多个用户用逗号分隔，如 userA,userB" />
      </div>
      <el-alert
        class="mt10"
        title="流程发起后可在“我发起的”查看；表单内容会写入流程变量，供审批人查看。"
        type="info"
        :closable="false"
        show-icon
      />
      <template #footer>
        <el-button @click="startVisible = false">取消</el-button>
        <el-button type="primary" :loading="starting" @click="submitStart">发起</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="returnVisible" title="打回到指定节点" width="440px">
      <el-form label-position="top" size="small">
        <el-form-item label="目标节点" required>
          <el-select v-model="returnForm.targetActivityId" placeholder="选择历史已办节点" style="width: 100%">
            <el-option
              v-for="t in returnTargets"
              :key="t.activityId"
              :label="`${t.name || t.activityId}（${t.activityId}）`"
              :value="t.activityId"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="打回说明">
          <el-input v-model="returnForm.comment" type="textarea" :rows="3" placeholder="请输入打回原因" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="returnVisible = false">取消</el-button>
        <el-button type="primary" @click="submitReturn">确认打回</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  Refresh, Plus, Stamp, ArrowDown
} from '@element-plus/icons-vue'
import { jetApi } from '../api/jet'
import { currentUser } from '../composables/useCurrentUser'

const activeTab = ref('todo')
const loading = ref(false)
const pageSize = 9
const todoTasks = ref([])
const finishedTasks = ref([])
const myInstances = ref([])
const ccRows = ref([])
const todoTotal = ref(0)
const finishedTotal = ref(0)
const mineTotal = ref(0)
const ccTotal = ref(0)
const ccUnreadCount = ref(0)
const mineFallbackSystem = ref(false)
const todoPage = ref(1)
const finishedPage = ref(1)
const minePage = ref(1)
const ccPage = ref(1)
let suppressPageWatch = false

const drawerVisible = ref(false)
const drawerLoading = ref(false)
const drawerMode = ref('task')
const drawerTab = ref('info')
const activeTask = ref(null)
const activeProcess = ref(null)
const traceSteps = ref([])

const startVisible = ref(false)
const starting = ref(false)
const oaModels = ref([])
const startForm = reactive({ modelId: '', title: '', businessKey: '', ccUserIds: '' })
const startFields = ref([])
const startData = reactive({})
const startDynamicRef = ref(null)

const returnVisible = ref(false)
const returnTargets = ref([])
const returnForm = reactive({ processInstanceId: '', taskId: '', targetActivityId: '', comment: '' })

const pagedTodo = computed(() => todoTasks.value)
const pagedFinished = computed(() => finishedTasks.value)
const pagedMine = computed(() => myInstances.value)
const pagedCc = computed(() => ccRows.value)

const drawerTitle = computed(() => {
  if (drawerMode.value === 'task') return `办理任务：${activeTask.value?.name || ''}`
  if (drawerMode.value === 'trace') return '流程轨迹'
  return '流程详情'
})

const variableEntries = computed(() => toEntries(activeTask.value?.variables))
const processVariableEntries = computed(() => toEntries(activeProcess.value?.variables))
const processTitle = computed(() => {
  const vars = activeProcess.value?.variables || {}
  return vars.title || vars.applyTitle || vars.businessKey || ''
})
const startRules = computed(() => {
  const rules = {}
  for (const field of startFields.value) {
    if (!isFieldRequired(field)) continue
    const choose = ['select', 'radio', 'checkbox', 'datePicker'].includes(field.type)
    rules[field.field] = [{
      required: true,
      message: `${choose ? '请选择' : '请填写'}${field.title || field.field}`,
      trigger: choose ? 'change' : 'blur'
    }]
  }
  return rules
})

watch(currentUser, () => {
  suppressPageWatch = true
  resetPages()
  loadAll().finally(() => { suppressPageWatch = false })
})

watch(todoPage, page => { if (!suppressPageWatch) loadTodo(page) })
watch(finishedPage, page => { if (!suppressPageWatch) loadFinished(page) })
watch(minePage, page => { if (!suppressPageWatch) loadMine(page) })
watch(ccPage, page => { if (!suppressPageWatch) loadCc(page) })

onMounted(loadAll)

function resetPages () {
  todoPage.value = 1
  finishedPage.value = 1
  minePage.value = 1
  ccPage.value = 1
}

function formatTime (value) {
  if (value === null || value === undefined || value === '') return '-'
  const text = String(value)
  if (/^\d{4}-\d{2}-\d{2}/.test(text)) return text.replace('T', ' ').slice(0, 19)
  // Java Date.toString()：Thu Dec 17 22:51:40 CST 2026，避免浏览器把 CST 误判为美国中部时间
  const m = text.match(/^[A-Za-z]{3} ([A-Za-z]{3}) (\d{1,2}) (\d{2}):(\d{2}):(\d{2}) .* (\d{4})$/)
  if (m) {
    const months = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec']
    const month = months.indexOf(m[1]) + 1
    if (month > 0) {
      const pad = n => String(n).padStart(2, '0')
      return `${m[6]}-${pad(month)}-${pad(m[2])} ${m[3]}:${m[4]}:${m[5]}`
    }
  }
  const d = new Date(value)
  return Number.isNaN(d.getTime()) ? text : d.toLocaleString('zh-CN', { hour12: false })
}

function activityTypeLabel (type) {
  const map = {
    startEvent: '开始事件',
    endEvent: '结束事件',
    userTask: '用户任务',
    serviceTask: '服务任务',
    manualTask: '人工任务',
    scriptTask: '脚本任务',
    callActivity: '调用子流程',
    exclusiveGateway: '排他网关',
    parallelGateway: '并行网关',
    inclusiveGateway: '包容网关',
    eventBasedGateway: '事件网关'
  }
  return map[type] || type
}

function formatVariableValue (value) {
  if (value === null || value === undefined || value === '') return '-'
  if (typeof value === 'boolean') return value ? '是' : '否'
  if (typeof value === 'object') return JSON.stringify(value, null, 2)
  const text = String(value)
  if ((text.startsWith('{') && text.endsWith('}')) || (text.startsWith('[') && text.endsWith(']'))) {
    try {
      return JSON.stringify(JSON.parse(text), null, 2)
    } catch {
      return text
    }
  }
  return text
}

function toEntries (vars) {
  if (!vars || typeof vars !== 'object') return []
  return Object.entries(vars).map(([key, value]) => ({
    key,
    value: formatVariableValue(value)
  }))
}

async function loadAll () {
  loading.value = true
  try {
    await Promise.all([loadTodo(), loadFinished(), loadMine(), loadCc(), loadUnread()])
  } finally {
    loading.value = false
  }
}

async function loadTodo (page = todoPage.value) {
  try {
    const [rows, total] = await Promise.all([
      jetApi.todoList({ userId: currentUser.value, pageNum: page, pageSize }),
      jetApi.todoCount({ userId: currentUser.value })
    ])
    todoTasks.value = rows || []
    todoTotal.value = Number(total) || 0
  } catch {
    todoTasks.value = []
    todoTotal.value = 0
  }
}

async function loadFinished (page = finishedPage.value) {
  try {
    const [rows, total] = await Promise.all([
      jetApi.finishedList({ userId: currentUser.value, pageNum: page, pageSize }),
      jetApi.finishedCount({ userId: currentUser.value })
    ])
    finishedTasks.value = rows || []
    finishedTotal.value = Number(total) || 0
  } catch {
    finishedTasks.value = []
    finishedTotal.value = 0
  }
}

async function loadMine (page = minePage.value) {
  try {
    let rows = await jetApi.startByMeList({ userId: currentUser.value, pageNum: page, pageSize }) || []
    let total = Number(await jetApi.startByMeCount({ userId: currentUser.value })) || 0
    let fallback = false
    if (!rows.length && currentUser.value !== 'system' && page === 1) {
      const [systemRows, systemTotal] = await Promise.all([
        jetApi.startByMeList({ userId: 'system', pageNum: page, pageSize }),
        jetApi.startByMeCount({ userId: 'system' })
      ])
      if ((systemRows || []).length) {
        rows = systemRows
        total = Number(systemTotal) || 0
        fallback = true
      }
    } else if (page > 1 && mineFallbackSystem.value) {
      rows = await jetApi.startByMeList({ userId: 'system', pageNum: page, pageSize }) || []
      total = Number(await jetApi.startByMeCount({ userId: 'system' })) || 0
      fallback = true
    }
    myInstances.value = rows
    mineTotal.value = total
    mineFallbackSystem.value = fallback
  } catch {
    myInstances.value = []
    mineTotal.value = 0
    mineFallbackSystem.value = false
  }
}

async function loadCc (page = ccPage.value) {
  try {
    const [rows, total] = await Promise.all([
      jetApi.ccList({ userId: currentUser.value, unreadOnly: 0, pageNum: page, pageSize }),
      jetApi.ccCount({ userId: currentUser.value, unreadOnly: 0 })
    ])
    ccRows.value = rows || []
    ccTotal.value = Number(total) || 0
  } catch {
    ccRows.value = []
    ccTotal.value = 0
  }
}

async function loadUnread () {
  try {
    const count = await jetApi.ccUnreadCount({ userId: currentUser.value })
    ccUnreadCount.value = Number(count) || 0
  } catch {
    ccUnreadCount.value = 0
  }
}

async function promptInput (title, label, defaultValue = '', validator = null) {
  try {
    const res = await ElMessageBox.prompt(label, title, {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      inputValue: defaultValue,
      inputValidator: validator || undefined
    })
    return res.value
  } catch {
    return null
  }
}

async function openTask (row) {
  activeTask.value = row
  activeProcess.value = null
  drawerMode.value = 'task'
  drawerTab.value = 'info'
  drawerVisible.value = true
  drawerLoading.value = true
  traceSteps.value = []
  try {
    const [detail, trace] = await Promise.all([
      jetApi.taskDetail(row.taskId),
      jetApi.trace(row.taskId)
    ])
    activeTask.value = { ...row, ...detail }
    traceSteps.value = trace || []
  } catch {
    traceSteps.value = []
  } finally {
    drawerLoading.value = false
  }
}

async function openTrace (row) {
  activeTask.value = row
  activeProcess.value = null
  drawerMode.value = 'trace'
  drawerVisible.value = true
  drawerLoading.value = true
  traceSteps.value = []
  try {
    traceSteps.value = await jetApi.trace(row.taskId) || []
  } catch {
    traceSteps.value = []
  } finally {
    drawerLoading.value = false
  }
}

async function openCcTrace (row) {
  activeTask.value = { taskId: '', name: '抄送查看', processInstanceId: row.process_instance_id }
  activeProcess.value = null
  drawerMode.value = 'trace'
  drawerVisible.value = true
  drawerLoading.value = true
  traceSteps.value = []
  try {
    // trace 接口基于 taskId，这里通过历史任务无法直接定位；用流程详情更稳妥
    const detail = await jetApi.approveDetail(row.process_instance_id)
    activeProcess.value = detail || {}
    drawerMode.value = 'process'
    drawerVisible.value = true
  } catch (e) {
    ElMessage.error(e?.message || '流程详情加载失败')
    drawerVisible.value = false
  } finally {
    drawerLoading.value = false
  }
}

async function openProcess (row) {
  activeTask.value = null
  activeProcess.value = { ...row }
  drawerMode.value = 'process'
  drawerVisible.value = true
  drawerLoading.value = true
  try {
    activeProcess.value = { ...row, ...(await jetApi.approveDetail(row.processInstanceId)) }
  } catch {
    activeProcess.value = { ...row }
  } finally {
    drawerLoading.value = false
  }
}

async function handleApprove (row) {
  if (!row?.taskId) return
  const comment = await promptInput('通过审批', '审批意见', '同意')
  if (comment === null) return
  try {
    await jetApi.complete({ taskId: row.taskId, pass: true, comment: comment || '同意' })
    ElMessage.success('审批已通过')
    closeIfActive(row.taskId)
    await loadAll()
  } catch (e) {
    ElMessage.error(e?.message || '操作失败')
  }
}

async function handleReject (row) {
  if (!row?.taskId) return
  const comment = await promptInput('驳回审批', '驳回原因', '不同意', v => (v && v.trim() ? true : '请填写驳回原因'))
  if (comment === null) return
  try {
    await jetApi.complete({ taskId: row.taskId, pass: false, comment })
    ElMessage.success('已驳回')
    closeIfActive(row.taskId)
    await loadAll()
  } catch (e) {
    ElMessage.error(e?.message || '操作失败')
  }
}

async function handleTransfer (row) {
  if (!row?.taskId) return
  const target = await promptInput('转办', '目标用户 ID', '', v => (v && v.trim() ? true : '目标用户不能为空'))
  if (target === null) return
  try {
    await jetApi.transfer({ taskId: row.taskId, targetUserId: target.trim() })
    ElMessage.success('转办成功')
    closeIfActive(row.taskId)
    await loadAll()
  } catch (e) {
    ElMessage.error(e?.message || '操作失败')
  }
}

async function handleDelegate (row) {
  if (!row?.taskId) return
  const userId = await promptInput('前加签', '加签人用户 ID', '', v => (v && v.trim() ? true : '加签人不能为空'))
  if (userId === null) return
  try {
    await jetApi.delegate({ taskId: row.taskId, userId: userId.trim() })
    ElMessage.success('加签成功')
    closeIfActive(row.taskId)
    await loadAll()
  } catch (e) {
    ElMessage.error(e?.message || '操作失败')
  }
}

async function handleUrge (row) {
  if (!row?.taskId) return
  const comment = await promptInput('催办', '催办留言', '请尽快处理')
  if (comment === null) return
  try {
    await jetApi.urge({ taskId: row.taskId, comment: comment || '' })
    ElMessage.success('已催办')
    await loadAll()
  } catch (e) {
    ElMessage.error(e?.message || '操作失败')
  }
}

async function handleClaim (row) {
  if (!row?.taskId) return
  try {
    await ElMessageBox.confirm(`确认由 ${currentUser.value} 认领该任务？`, '认领任务', { type: 'info' })
  } catch {
    return
  }
  try {
    await jetApi.claim(row.taskId, currentUser.value)
    ElMessage.success('认领成功')
    if (activeTask.value?.taskId === row.taskId) {
      activeTask.value = { ...activeTask.value, assignee: currentUser.value }
    }
    await loadAll()
  } catch (e) {
    ElMessage.error(e?.message || '操作失败')
  }
}

async function handleReturn (row) {
  if (!row?.taskId) return
  try {
    const targets = await jetApi.rejectTargets(row.taskId) || []
    if (!targets.length) {
      ElMessage.warning('当前没有可打回的历史节点')
      return
    }
    returnTargets.value = targets
    Object.assign(returnForm, {
      processInstanceId: row.processInstanceId,
      taskId: row.taskId,
      targetActivityId: targets[0].activityId,
      comment: ''
    })
    returnVisible.value = true
  } catch (e) {
    ElMessage.error(e?.message || '获取可打回节点失败')
  }
}

async function submitReturn () {
  if (!returnForm.targetActivityId) {
    ElMessage.warning('请选择目标节点')
    return
  }
  try {
    await jetApi.returnTask({
      processInstanceId: returnForm.processInstanceId,
      targetActivityId: returnForm.targetActivityId,
      comment: returnForm.comment
    })
    ElMessage.success('已打回')
    returnVisible.value = false
    closeIfActive(returnForm.taskId)
    await loadAll()
  } catch (e) {
    ElMessage.error(e?.message || '打回失败')
  }
}

function handleTodoMore (command, row) {
  if (command === 'transfer') handleTransfer(row)
  else if (command === 'delegate') handleDelegate(row)
  else if (command === 'claim') handleClaim(row)
  else if (command === 'return') handleReturn(row)
}

async function handleWithdraw (row) {
  if (!row?.processInstanceId) return
  const reason = await promptInput('撤回流程', '撤回原因', '主动撤回')
  if (reason === null) return
  try {
    await jetApi.cancel({ processInstanceId: row.processInstanceId, reason: reason || '' })
    ElMessage.success('已撤回')
    drawerVisible.value = false
    await loadAll()
  } catch (e) {
    const msg = e?.message || '撤回失败'
    ElMessage.error(msg)
  }
}

function closeIfActive (taskId) {
  if (drawerVisible.value && activeTask.value?.taskId === taskId) {
    drawerVisible.value = false
  }
}

async function markCcRead (row) {
  try {
    await jetApi.ccRead(row.id, currentUser.value)
    ElMessage.success('已标记为已读')
    await Promise.all([loadCc(), loadUnread()])
  } catch (e) {
    ElMessage.error(e?.message || '操作失败')
  }
}

function parseFormSchema (row) {
  if (!row) return []
  const raw = row.form_json ?? row.formJson
  if (!raw) return []
  try {
    const parsed = typeof raw === 'string' ? JSON.parse(raw) : raw
    return Array.isArray(parsed) ? parsed.filter(f => f && f.field) : []
  } catch {
    return []
  }
}

function isFieldRequired (field) {
  const rules = field?.validate || field?.rules || []
  return Array.isArray(rules) && rules.some(r => r && r.required)
}

function defaultStartValue (field) {
  if (field.type === 'checkbox') return []
  if (field.type === 'switch') return false
  if (field.type === 'inputNumber') return field.props?.min ?? 0
  return ''
}

function resetStartData (fields) {
  for (const key of Object.keys(startData)) delete startData[key]
  for (const field of fields) {
    startData[field.field] = defaultStartValue(field)
  }
}

let startSchemaSeq = 0

async function onStartModelChange (modelId) {
  const seq = ++startSchemaSeq
  const model = oaModels.value.find(m => String(m.id) === String(modelId))
  let fields = parseFormSchema(model)
  if (!fields.length && model?.form_key) {
    try {
      const detail = await jetApi.formDetail(model.form_key)
      if (seq !== startSchemaSeq) return
      fields = parseFormSchema({ form_json: detail.form_json })
    } catch {
      fields = []
    }
  }
  if (seq !== startSchemaSeq) return
  startFields.value = fields
  resetStartData(fields)
  startForm.title = ''
}

async function openStartDialog () {
  startForm.modelId = ''
  startForm.title = ''
  startForm.businessKey = ''
  startForm.ccUserIds = ''
  startFields.value = []
  resetStartData([])
  try {
    oaModels.value = await jetApi.oaList() || []
  } catch {
    oaModels.value = []
  }
  startVisible.value = true
}

async function submitStart () {
  if (!startForm.modelId) {
    ElMessage.warning('请选择已部署流程')
    return
  }
  if (startFields.value.length && startDynamicRef.value) {
    try {
      await startDynamicRef.value.validate()
    } catch {
      ElMessage.warning('请检查表单必填项')
      return
    }
  }
  starting.value = true
  try {
    const variables = {}
    if (startFields.value.length) {
      for (const field of startFields.value) {
        if (field.field in startData) variables[field.field] = startData[field.field]
      }
    } else if (startForm.title) {
      variables.title = startForm.title
    }
    if (startForm.businessKey.trim()) variables.businessKey = startForm.businessKey.trim()
    const ccList = startForm.ccUserIds.split(/[,，;；\s]+/).map(s => s.trim()).filter(Boolean)
    if (ccList.length) variables.ccUserIds = ccList
    const res = await jetApi.start({ modelId: startForm.modelId, variables })
    ElMessage.success(`流程已发起：${res.processInstanceId || ''}`)
    startVisible.value = false
    activeTab.value = 'mine'
    await loadAll()
  } catch (e) {
    ElMessage.error(e?.message || '发起失败')
  } finally {
    starting.value = false
  }
}
</script>

<style scoped>
.approval-page {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.card {
  background: #fff;
  border-radius: 10px;
  box-shadow: 0 2px 10px rgba(15, 23, 42, 0.06);
}
.page-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 14px;
  gap: 10px;
  flex-wrap: wrap;
}
.toolbar-left {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.title-icon {
  color: #3b82f6;
  font-size: 18px;
}
.toolbar-title {
  font-size: 15px;
  font-weight: 600;
}
.toolbar-right {
  display: flex;
  align-items: center;
  gap: 8px;
}
.approval-card {
  padding: 4px 14px 14px;
}
.approval-tabs :deep(.el-tabs__header) {
  margin-bottom: 10px;
}
.pager {
  margin-top: 12px;
  justify-content: flex-end;
}
.tab-badge {
  margin-left: 4px;
  vertical-align: middle;
}
.mb10 {
  margin-bottom: 10px;
}
.mt10 {
  margin-top: 10px;
}
.start-form-scroll {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0 14px;
  max-height: 38vh;
  overflow: auto;
  padding-right: 4px;
}
.start-form-scroll :deep(.el-form-item) {
  margin-bottom: 14px;
}
.start-form-scroll :deep(.span-2) {
  grid-column: 1 / -1;
}
.start-extra {
  margin-top: 10px;
}
.start-label {
  margin-bottom: 6px;
  font-size: 13px;
  color: #606266;
}
.var-value {
  white-space: pre-wrap;
  word-break: break-word;
}
.drawer-body {
  min-height: 200px;
}
.drawer-footer {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 18px;
  padding-top: 12px;
  border-top: 1px solid #eef2f7;
}
.trace-name {
  font-size: 13px;
  font-weight: 600;
  color: #1f2937;
}
.trace-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  margin-top: 4px;
  font-size: 12px;
  color: #8a96ab;
}
</style>
