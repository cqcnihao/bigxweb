<template>
  <el-container class="app-shell">
    <el-aside width="228px" class="app-aside">
      <div class="brand">
        <div class="brand-logo">FJ</div>
        <div class="brand-text">
          <div class="brand-title">Flowable Jet</div>
          <div class="brand-sub">流程编排与审批平台</div>
        </div>
      </div>
      <el-menu :default-active="$route.path" router class="app-menu">
        <el-menu-item index="/models">
          <el-icon><EditPen /></el-icon>
          <span>流程设计器</span>
        </el-menu-item>
        <el-menu-item index="/forms">
          <el-icon><Document /></el-icon>
          <span>表单设计</span>
        </el-menu-item>
        <el-menu-item index="/approval">
          <el-icon><Stamp /></el-icon>
          <span>审批中心</span>
        </el-menu-item>
        <el-menu-item index="/events">
          <el-icon><Bell /></el-icon>
          <span>事件监控</span>
        </el-menu-item>
      </el-menu>
      <div class="aside-foot">
        <el-tag type="success" effect="dark" round size="small">Flowable 7.1</el-tag>
        <span>国产化轻量审批底座</span>
      </div>
    </el-aside>

    <el-container class="app-body">
      <el-header height="64px" class="app-header">
        <div>
          <div class="page-title">{{ pageTitle }}</div>
          <div class="page-desc">{{ pageDesc }}</div>
        </div>
        <div class="header-actions">
          <span class="user-label">当前用户</span>
          <el-input
            v-model="userInput"
            size="small"
            placeholder="如 smokeUser"
            class="user-input"
            @change="onUserChange"
            @keyup.enter="onUserChange"
          >
            <template #prefix><el-icon><User /></el-icon></template>
          </el-input>
          <el-tooltip content="切换用户后，审批中心会按该用户查询待办/已办/我发起的" placement="bottom">
            <el-icon class="help-icon"><QuestionFilled /></el-icon>
          </el-tooltip>
        </div>
      </el-header>
      <el-main class="app-main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { computed, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { currentUser, setCurrentUser } from './composables/useCurrentUser'

const route = useRoute()
const userInput = ref(currentUser.value)

const metaMap = {
  '/models': ['流程设计器', '拖拽编排 BPMN、配置节点属性、绑定表单并一键部署'],
  '/forms': ['表单设计', '可视化配置审批表单字段，自动生成 form-create 规则'],
  '/approval': ['审批中心', '待办办理、流程发起、审批轨迹与抄送消息'],
  '/events': ['事件监控', '查看 outbox 投递状态、失败原因并人工重投']
}

const pageTitle = computed(() => metaMap[route.path]?.[0] || route.meta?.title || 'Flowable Jet')
const pageDesc = computed(() => metaMap[route.path]?.[1] || '')

function onUserChange () {
  const next = (userInput.value || '').trim() || 'smokeUser'
  if (next === currentUser.value) {
    userInput.value = currentUser.value
    return
  }
  setCurrentUser(next)
  userInput.value = currentUser.value
  ElMessage.success(`当前用户：${currentUser.value}`)
}
</script>

<style>
html, body, #app {
  height: 100%;
  margin: 0;
}
body {
  font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', 'PingFang SC', 'Microsoft YaHei', sans-serif;
  color: #1f2937;
  background: #f4f6fb;
}
* {
  box-sizing: border-box;
}
</style>

<style scoped>
.app-shell {
  height: 100vh;
  background: #f4f6fb;
}
.app-aside {
  display: flex;
  flex-direction: column;
  background: #101827;
  border-right: none;
  color: #dbe4f3;
}
.brand {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 18px 16px 14px;
}
.brand-logo {
  width: 38px;
  height: 38px;
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: 700;
  color: #fff;
  background: linear-gradient(135deg, #3b82f6, #6366f1);
  box-shadow: 0 6px 16px rgba(59, 130, 246, 0.35);
}
.brand-title {
  font-size: 16px;
  font-weight: 700;
  color: #f8fafc;
  letter-spacing: 0.3px;
}
.brand-sub {
  margin-top: 2px;
  font-size: 11px;
  color: #8895ad;
}
.app-menu {
  flex: 1;
  border-right: none;
  background: transparent;
}
.app-menu :deep(.el-menu-item) {
  height: 44px;
  margin: 4px 10px;
  border-radius: 8px;
  color: #aab6ce;
}
.app-menu :deep(.el-menu-item:hover) {
  background: rgba(255, 255, 255, 0.07);
  color: #fff;
}
.app-menu :deep(.el-menu-item.is-active) {
  background: linear-gradient(90deg, rgba(59, 130, 246, 0.95), rgba(99, 102, 241, 0.9));
  color: #fff;
  box-shadow: 0 6px 16px rgba(59, 130, 246, 0.25);
}
.aside-foot {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 14px 16px;
  font-size: 11px;
  color: #7c8aa5;
  border-top: 1px solid rgba(255, 255, 255, 0.06);
}
.app-body {
  min-width: 0;
}
.app-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: #fff;
  border-bottom: 1px solid #e8edf5;
  padding: 0 20px;
}
.page-title {
  font-size: 16px;
  font-weight: 600;
  color: #111827;
}
.page-desc {
  margin-top: 3px;
  font-size: 12px;
  color: #8a96ab;
}
.header-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}
.user-label {
  font-size: 12px;
  color: #6b7280;
}
.user-input {
  width: 150px;
}
.help-icon {
  color: #9ca3af;
  cursor: help;
}
.app-main {
  padding: 14px;
  overflow: auto;
  background: #f4f6fb;
}
</style>
