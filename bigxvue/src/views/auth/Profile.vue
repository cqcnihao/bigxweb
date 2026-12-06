<template>
  <div class="profile-page">
    <!-- 基本资料 -->
    <el-card shadow="never" class="card">
      <template #header>
        <div class="card-header">
          <span>基本资料</span>
          <el-tag v-if="authStore.hasPermission('*')" type="danger" effect="dark" size="small">超级管理员</el-tag>
        </div>
      </template>
      <el-row :gutter="24">
        <!-- 只读信息 -->
        <el-col :span="10">
          <el-descriptions :column="1" border v-loading="loading">
            <el-descriptions-item label="用户名">{{ profile.username || '-' }}</el-descriptions-item>
            <el-descriptions-item label="部门">{{ profile.deptName || '未分配' }}</el-descriptions-item>
            <el-descriptions-item label="角色">
              <el-tag v-for="r in profile.roles || []" :key="r" size="small" style="margin-right: 6px">{{ r }}</el-tag>
              <span v-if="!(profile.roles && profile.roles.length)">-</span>
            </el-descriptions-item>
            <el-descriptions-item label="最近登录">{{ profile.lastLoginTime || '暂无记录' }}</el-descriptions-item>
            <el-descriptions-item label="最近登录 IP">{{ profile.lastLoginIp || '-' }}</el-descriptions-item>
            <el-descriptions-item label="创建时间">{{ profile.createTime || '-' }}</el-descriptions-item>
          </el-descriptions>
        </el-col>
        <!-- 编辑表单 -->
        <el-col :span="14">
          <el-form ref="profileFormRef" :model="profileForm" :rules="profileRules" label-width="80px" v-loading="loading">
            <el-form-item label="昵称" prop="nickname">
              <el-input v-model="profileForm.nickname" maxlength="64" placeholder="显示名称" />
            </el-form-item>
            <el-form-item label="邮箱" prop="email">
              <el-input v-model="profileForm.email" maxlength="128" placeholder="example@company.com" />
            </el-form-item>
            <el-form-item label="手机号" prop="phone">
              <el-input v-model="profileForm.phone" maxlength="20" placeholder="13800000000" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="saving" @click="onSaveProfile">保存资料</el-button>
            </el-form-item>
          </el-form>
        </el-col>
      </el-row>
    </el-card>

    <!-- 修改密码 -->
    <el-card shadow="never" class="card">
      <template #header><span>修改密码</span></template>
      <el-form ref="pwdFormRef" :model="pwdForm" :rules="pwdRules" label-width="100px" style="max-width: 480px">
        <el-form-item label="旧密码" prop="oldPassword">
          <el-input v-model="pwdForm.oldPassword" type="password" show-password placeholder="请输入当前密码" />
        </el-form-item>
        <el-form-item label="新密码" prop="newPassword">
          <el-input v-model="pwdForm.newPassword" type="password" show-password placeholder="6-64 位" />
        </el-form-item>
        <el-form-item label="确认新密码" prop="confirmPassword">
          <el-input v-model="pwdForm.confirmPassword" type="password" show-password placeholder="再次输入新密码" />
        </el-form-item>
        <el-form-item>
          <el-button type="danger" :loading="changingPwd" @click="onChangePassword">修改密码</el-button>
          <span class="pwd-tip">修改成功后当前会话立即失效，需重新登录</span>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getProfile, updateProfile, changePassword } from '@/api/auth'
import { useAuthStore } from '@/stores/auth'
import { STORAGE_KEY_USER_INFO } from '@/constants'

const router = useRouter()
const authStore = useAuthStore()

const loading = ref(false)
const saving = ref(false)
const changingPwd = ref(false)
const profile = ref({})
const profileFormRef = ref()
const pwdFormRef = ref()

const profileForm = reactive({ nickname: '', email: '', phone: '' })
const profileRules = {
  email: [{ type: 'email', message: '邮箱格式不正确', trigger: 'blur' }],
  phone: [{ pattern: /^\+?[0-9][0-9 -]{3,18}$/, message: '手机号格式不正确', trigger: 'blur' }]
}

const pwdForm = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })
const pwdRules = {
  oldPassword: [{ required: true, message: '请输入旧密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, max: 64, message: '密码长度必须为 6-64 位', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请再次输入新密码', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        if (value !== pwdForm.newPassword) callback(new Error('两次输入的密码不一致'))
        else callback()
      },
      trigger: 'blur'
    }
  ]
}

async function loadProfile() {
  loading.value = true
  try {
    const res = await getProfile()
    profile.value = res.data || {}
    profileForm.nickname = profile.value.nickname || ''
    profileForm.email = profile.value.email || ''
    profileForm.phone = profile.value.phone || ''
  } finally {
    loading.value = false
  }
}

async function onSaveProfile() {
  await profileFormRef.value.validate()
  saving.value = true
  try {
    const res = await updateProfile({
      nickname: profileForm.nickname,
      email: profileForm.email,
      phone: profileForm.phone
    })
    ElMessage.success('资料已更新')
    // 同步 store（右上角昵称即时生效）并持久化
    if (authStore.userInfo) {
      authStore.userInfo.nickname = res.data?.nickname || profileForm.nickname
      localStorage.setItem(STORAGE_KEY_USER_INFO, JSON.stringify(authStore.userInfo))
    }
    await loadProfile()
  } finally {
    saving.value = false
  }
}

async function onChangePassword() {
  await pwdFormRef.value.validate()
  changingPwd.value = true
  try {
    await changePassword({ oldPassword: pwdForm.oldPassword, newPassword: pwdForm.newPassword })
    ElMessage.success('密码修改成功，请重新登录')
    authStore.clearAuth()
    router.push('/login')
  } finally {
    changingPwd.value = false
  }
}

onMounted(loadProfile)
</script>

<style scoped>
.profile-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.card-header {
  display: flex;
  align-items: center;
  gap: 8px;
}
.pwd-tip {
  margin-left: 12px;
  color: #909399;
  font-size: 12px;
}
</style>
