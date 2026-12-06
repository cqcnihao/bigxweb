<template>
  <div class="page">
    <!-- 筛选栏 -->
    <el-card shadow="never" class="filter-card">
      <el-form :inline="true" @submit.prevent>
        <el-form-item label="关键字">
          <el-input v-model="query.keyword" placeholder="URI / 操作描述" clearable style="width: 220px" @keyup.enter="load" />
        </el-form-item>
        <el-form-item label="模块">
          <el-select v-model="query.module" placeholder="全部模块" clearable filterable style="width: 160px">
            <el-option v-for="m in moduleOptions" :key="m" :label="m" :value="m" />
          </el-select>
        </el-form-item>
        <el-form-item label="操作类型">
          <el-select v-model="query.operationType" placeholder="全部" clearable style="width: 120px">
            <el-option label="查询 QUERY" value="QUERY" />
            <el-option label="新增 CREATE" value="CREATE" />
            <el-option label="修改 UPDATE" value="UPDATE" />
            <el-option label="删除 DELETE" value="DELETE" />
          </el-select>
        </el-form-item>
        <el-form-item label="响应状态">
          <el-select v-model="query.responseStatus" placeholder="全部" clearable style="width: 120px">
            <el-option label="成功 SUCCESS" value="SUCCESS" />
            <el-option label="失败 FAIL" value="FAIL" />
            <el-option label="异常 ERROR" value="ERROR" />
          </el-select>
        </el-form-item>
        <el-form-item label="时间范围">
          <el-date-picker
            v-model="timeRange"
            type="datetimerange"
            value-format="YYYY-MM-DD HH:mm:ss"
            start-placeholder="开始"
            end-placeholder="结束"
            style="width: 340px" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="load">查询</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- 列表 -->
    <el-card shadow="never">
      <el-table v-loading="loading" :data="rows" stripe>
        <el-table-column label="模块" prop="module" width="140" show-overflow-tooltip />
        <el-table-column label="操作" prop="description" min-width="180" show-overflow-tooltip />
        <el-table-column label="类型" width="90">
          <template #default="{ row }">
            <el-tag :type="typeTag(row.operationType)" size="small">{{ row.operationType || '-' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="请求" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">
            <el-tag :type="methodTag(row.requestMethod)" size="small" style="margin-right: 6px">{{ row.requestMethod }}</el-tag>
            <span>{{ row.requestUri }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="statusTag(row.responseStatus)" size="small">{{ row.responseStatus || '-' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="耗时" width="90">
          <template #default="{ row }">{{ row.executionTime != null ? row.executionTime + 'ms' : '-' }}</template>
        </el-table-column>
        <el-table-column label="用户" prop="userId" width="80" />
        <el-table-column label="IP" prop="clientIp" width="130" show-overflow-tooltip />
        <el-table-column label="时间" prop="createTime" width="170" />
        <el-table-column label="操作" width="70" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="showDetail(row)">详情</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination
        v-model:current-page="query.current"
        v-model:page-size="query.size"
        :total="total"
        :page-sizes="[20, 50, 100]"
        layout="total, sizes, prev, pager, next"
        style="margin-top: 12px; justify-content: flex-end"
        @change="load" />
    </el-card>

    <!-- 详情抽屉 -->
    <el-drawer v-model="detailVisible" title="操作日志详情" size="45%">
      <el-descriptions :column="1" border size="small">
        <el-descriptions-item label="模块">{{ current.module }}</el-descriptions-item>
        <el-descriptions-item label="操作描述">{{ current.description }}</el-descriptions-item>
        <el-descriptions-item label="操作类型">{{ current.operationType }}</el-descriptions-item>
        <el-descriptions-item label="请求">{{ current.requestMethod }} {{ current.requestUri }}</el-descriptions-item>
        <el-descriptions-item label="响应状态">{{ current.responseStatus }} ({{ current.responseCode }})</el-descriptions-item>
        <el-descriptions-item label="耗时">{{ current.executionTime }}ms</el-descriptions-item>
        <el-descriptions-item label="用户 / IP">{{ current.userId }} / {{ current.clientIp }}</el-descriptions-item>
        <el-descriptions-item label="TraceId">{{ current.traceId || '-' }}</el-descriptions-item>
        <el-descriptions-item label="来源">{{ current.serviceName }} / {{ current.requestFrom || '-' }}</el-descriptions-item>
        <el-descriptions-item label="时间">{{ current.createTime }}</el-descriptions-item>
      </el-descriptions>
      <template v-if="current.requestParams">
        <div class="json-label">请求参数</div>
        <pre class="json-block">{{ pretty(current.requestParams) }}</pre>
      </template>
      <template v-if="current.responseData">
        <div class="json-label">响应数据（截断）</div>
        <pre class="json-block">{{ pretty(current.responseData) }}</pre>
      </template>
      <template v-if="current.errorMessage">
        <div class="json-label">异常信息</div>
        <pre class="json-block error">{{ current.errorMessage }}</pre>
      </template>
    </el-drawer>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted, computed } from 'vue'
import { pageOperationLog } from '@/api/oplog'

const loading = ref(false)
const rows = ref([])
const total = ref(0)
const detailVisible = ref(false)
const current = ref({})

const query = reactive({
  current: 1, size: 20, keyword: '', module: '', operationType: '', responseStatus: ''
})
const timeRange = ref(null)

/** 模块下拉选项从已加载数据聚合（首个查询不带 module 过滤时自动补全） */
const moduleOptions = computed(() => {
  const set = new Set((rows.value || []).map(r => r.module).filter(Boolean))
  if (query.module) set.add(query.module)
  return [...set].sort()
})

async function load() {
  loading.value = true
  try {
    const res = await pageOperationLog({
      current: query.current, size: query.size,
      keyword: query.keyword || undefined,
      module: query.module || undefined,
      operationType: query.operationType || undefined,
      responseStatus: query.responseStatus || undefined,
      beginTime: timeRange.value?.[0], endTime: timeRange.value?.[1]
    })
    rows.value = res.data?.records || []
    total.value = Number(res.data?.total || 0)
  } finally {
    loading.value = false
  }
}

function reset() {
  query.current = 1; query.keyword = ''; query.module = ''
  query.operationType = ''; query.responseStatus = ''
  timeRange.value = null
  load()
}

function showDetail(row) {
  current.value = row
  detailVisible.value = true
}

/** JSON 美化（解析失败原样返回，截断存储的 JSON 尾部不完整时容错） */
function pretty(s) {
  try { return JSON.stringify(JSON.parse(s), null, 2) } catch (e) { return s }
}

function typeTag(t) {
  return { QUERY: 'info', CREATE: 'success', UPDATE: 'warning', DELETE: 'danger' }[t] || 'info'
}
function methodTag(m) {
  return { GET: 'info', POST: 'success', PUT: 'warning', DELETE: 'danger' }[m] || 'info'
}
function statusTag(s) {
  return { SUCCESS: 'success', FAIL: 'warning', ERROR: 'danger' }[s] || 'info'
}

onMounted(load)
</script>

<style scoped>
.page { display: flex; flex-direction: column; gap: 12px; }
.filter-card :deep(.el-form-item) { margin-bottom: 0; }
.json-label { margin: 14px 0 6px; font-weight: 600; font-size: 13px; }
.json-block {
  background: #f5f7fa; border-radius: 6px; padding: 10px 12px;
  font-size: 12px; line-height: 1.6; max-height: 260px; overflow: auto;
  white-space: pre-wrap; word-break: break-all; margin: 0;
}
.json-block.error { background: #fef0f0; color: #c45656; }
</style>
