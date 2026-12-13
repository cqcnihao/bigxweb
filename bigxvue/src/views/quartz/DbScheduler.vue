<template>
  <div class="db-scheduler-panel">
    <el-card shadow="never" :body-style="{ padding: '0' }">
      <template #header>
        <div class="card-header">
          <span>调度器面板（db-scheduler）</span>
          <div class="toolbar">
            <el-button link type="primary" @click="reload">刷新</el-button>
            <el-button link type="primary" @click="openInNewTab">新窗口打开</el-button>
          </div>
        </div>
      </template>
      <!--
        db-scheduler-ui 是独立浏览器 SPA，入口 /db-scheduler 及其 API /db-scheduler-api
        经网关转发到 big-quartz。登录态通过同域 Cookie(DB_SCHED_TOKEN) 传递，
        由网关 SaTokenAuthGlobalFilter 校验，未登录访问会被拦截返回 401。
      -->
      <iframe
        ref="frameRef"
        class="db-scheduler-frame"
        :src="iframeSrc"
        title="db-scheduler"
        frameborder="0"
      />
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'

// 入口必须是 /db-scheduler（不要加尾斜杠、也不要用 index.html）：
//  1) /db-scheduler/ 会触发 big-quartz 静态资源 NoResourceFoundException（目录不解析到 index）；
//  2) /db-scheduler/index.html 会被 SPA 路由 /:taskName 捕获，把 "index.html" 当成任务名，
//     导致 /db-scheduler-api/tasks/details 持续报 404 "No tasks found for taskName: index.html"。
// 载入 /db-scheduler 时路由为 "/"（首页任务列表），才是正确用法。
const iframeSrc = '/db-scheduler'
const frameRef = ref(null)

function reload() {
  const frame = frameRef.value
  if (!frame) return
  try {
    // 同源，直接 reload；给 src 赋相同值在部分浏览器不会触发刷新
    frame.contentWindow?.location.reload()
  } catch (e) {
    frame.src = iframeSrc
  }
}

function openInNewTab() {
  window.open(iframeSrc, '_blank')
}

onMounted(() => {
  // 占位：确保父页面挂载后再完成 iframe 首次渲染（避免部分浏览器空白）
})
</script>

<style scoped>
.db-scheduler-panel {
  height: 100%;
}
.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.db-scheduler-frame {
  width: 100%;
  height: calc(100vh - 160px);
  min-height: 600px;
  border: 0;
  display: block;
}
</style>
