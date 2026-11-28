<template>
  <div class="dashboard">
    <el-row :gutter="16">
      <el-col :span="6" v-for="card in statCards" :key="card.label">
        <el-card shadow="hover" class="stat-card">
          <div class="stat-content">
            <div class="stat-info">
              <p class="stat-label">{{ card.label }}</p>
              <p class="stat-value">{{ card.value }}</p>
            </div>
            <el-icon :size="48" :color="card.color" class="stat-icon">
              <component :is="iconMap[card.icon]" />
            </el-icon>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-card v-if="authStore.hasPermission('*')" shadow="never" class="admin-banner">
      <el-alert type="success" show-icon :closable="false" title="当前账户为超级管理员（拥有 * 通配权限），所有页面、按钮、数据行级权限均自动放行。" />
    </el-card>

    <el-card class="welcome-card" shadow="never">
      <template #header>
        <div class="card-header">
          <el-icon><User /></el-icon>
          <span>欢迎回来</span>
        </div>
      </template>
      <div class="welcome-content">
        <p class="welcome-title">Hi, {{ authStore.nickname || authStore.username }} 👋</p>
        <p class="welcome-desc">
          您已成功登录 BigX 管理平台，当前拥有
          <strong>{{ authStore.permissions.length }}</strong>
          项权限（含通配符），属于
          <strong>{{ authStore.roles.length }}</strong>
          个角色。
        </p>
        <el-descriptions :column="2" border v-if="authStore.userInfo">
          <el-descriptions-item label="用户ID">{{ authStore.userInfo.userId }}</el-descriptions-item>
          <el-descriptions-item label="用户名">{{ authStore.userInfo.username }}</el-descriptions-item>
          <el-descriptions-item label="所属租户">
            <el-tag v-if="authStore.tenantId" type="primary">{{ authStore.tenantId }}</el-tag>
            <span v-else style="color: #c0c4cc;">未设置</span>
          </el-descriptions-item>
          <el-descriptions-item label="所属部门">
            <el-tag v-if="authStore.deptId" type="info">Dept #{{ authStore.deptId }}</el-tag>
            <span v-else style="color: #c0c4cc;">未设置</span>
          </el-descriptions-item>
          <el-descriptions-item label="数据权限范围">
            <el-tag :type="dataScopeTagType" effect="dark">{{ authStore.dataScopeLabel }}</el-tag>
            <span class="scope-hint">{{ dataScopeHint }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="Token 剩余">
            {{ formatTimeout(authStore.userInfo.tokenTimeout) }}
          </el-descriptions-item>
          <el-descriptions-item label="角色" :span="2">
            <el-tag v-for="r in authStore.roles" :key="r" size="small" style="margin-right: 4px; margin-bottom: 4px">{{ r }}</el-tag>
            <span v-if="!authStore.roles.length" style="color: #c0c4cc;">未分配</span>
          </el-descriptions-item>
        </el-descriptions>
      </div>
    </el-card>

    <el-card class="permission-card" shadow="never">
      <template #header>
        <div class="card-header">
          <el-icon><Lock /></el-icon>
          <span>当前拥有的权限码</span>
          <el-tag type="info" size="small" style="margin-left: 8px;">共 {{ authStore.permissions.length }} 项</el-tag>
        </div>
      </template>
      <div class="perm-tags">
        <template v-if="authStore.hasPermission('*')">
          <el-tag type="danger" effect="dark" size="large">* 通配符（超级管理员）</el-tag>
        </template>
        <template v-for="p in nonWildcardPermissions" :key="p">
          <el-tag size="small" effect="plain" style="margin-right: 6px; margin-bottom: 6px;">{{ p }}</el-tag>
        </template>
        <span v-if="!authStore.permissions.length" style="color: #c0c4cc;">暂无权限</span>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useAuthStore } from '@/stores/auth'
// F1：图标按需引入（替代 main.js 全量注册）；统计卡片图标为字符串名，经 iconMap 解析
import { User, Lock } from '@element-plus/icons-vue'
import { iconMap } from '@/utils/icons'

const authStore = useAuthStore()

const statCards = computed(() => [
  { label: '用户ID', value: authStore.userInfo?.userId || '-', icon: 'User', color: '#409EFF' },
  { label: '角色数', value: authStore.roles.length, icon: 'UserFilled', color: '#67C23A' },
  { label: '权限数', value: authStore.permissions.length, icon: 'Lock', color: '#E6A23C' },
  { label: '数据权限', value: authStore.dataScopeLabel, icon: 'Filter', color: '#F56C6C' }
])

const dataScopeTagType = computed(() => {
  const map = { 1: 'success', 2: 'warning', 3: 'info', 4: 'danger', 5: '' }
  return map[authStore.dataScope] || 'info'
})

const dataScopeHint = computed(() => {
  const map = {
    1: '可见系统内全部数据',
    2: '可查看本部门及下属部门数据',
    3: '仅可查看本部门数据',
    4: '仅可查看本人创建的数据',
    5: '自定义规则，由系统配置具体范围'
  }
  return map[authStore.dataScope] || ''
})

const nonWildcardPermissions = computed(() =>
  authStore.permissions.filter(p => p !== '*')
)

function formatTimeout(seconds) {
  if (!seconds && seconds !== 0) return '-'
  if (seconds < 60) return seconds + ' 秒'
  if (seconds < 3600) return Math.floor(seconds / 60) + ' 分钟'
  return (seconds / 3600).toFixed(1) + ' 小时'
}
</script>

<style scoped>
.dashboard {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.admin-banner {
  border-radius: 8px;
}
.stat-card {
  border-radius: 8px;
}
.stat-content {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.stat-label {
  color: #909399;
  font-size: 14px;
  margin: 0 0 8px;
}
.stat-value {
  color: #303133;
  font-size: 28px;
  font-weight: bold;
  margin: 0;
}
.stat-icon {
  opacity: 0.6;
}
.welcome-card,
.permission-card {
  border-radius: 8px;
}
.card-header {
  display: flex;
  align-items: center;
  gap: 8px;
  font-weight: bold;
}
.welcome-title {
  font-size: 20px;
  font-weight: bold;
  margin: 0 0 8px;
}
.welcome-desc {
  color: #606266;
  margin: 0 0 16px;
}
.scope-hint {
  margin-left: 8px;
  color: #909399;
  font-size: 12px;
}
.perm-tags {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
}
</style>