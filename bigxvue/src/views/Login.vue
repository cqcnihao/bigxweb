<template>
  <div class="login-page">
    <div class="login-box">
      <div class="login-header">
        <el-icon :size="36" color="#409EFF"><Monitor /></el-icon>
        <h2>BigX 管理平台</h2>
        <p>欢迎回来，请登录您的账号</p>
      </div>
      <el-form ref="formRef" :model="form" :rules="rules" size="large" @submit.prevent="handleLogin">
        <el-form-item prop="username">
          <el-input v-model="form.username" placeholder="请输入用户名" :prefix-icon="User" />
        </el-form-item>
        <el-form-item prop="password">
          <el-input v-model="form.password" type="password" placeholder="请输入密码" show-password :prefix-icon="Lock" />
        </el-form-item>
        <el-form-item prop="captchaCode">
          <div class="captcha-row">
            <el-input v-model="form.captchaCode" placeholder="请输入验证码" :prefix-icon="Key" />
            <div class="captcha-img" @click="refreshCaptcha">
              <img v-if="captchaBase64" :src="captchaBase64" alt="验证码" />
              <span v-else>加载中...</span>
            </div>
          </div>
        </el-form-item>
        <!-- 第二步：滑块行为验证（AJ-Captcha），通过后才能登录 -->
        <el-form-item>
          <SlideCaptcha ref="slideRef" @verified="onSlideVerified" @failed="onSlideFailed" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" style="width: 100%" :loading="loading" @click="handleLogin">登 录</el-button>
        </el-form-item>
      </el-form>
      <div class="login-footer">
        <span>默认账号: admin / admin123</span>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User, Lock, Key } from '@element-plus/icons-vue'
import { getCaptcha } from '@/api/auth'
import SlideCaptcha from '@/components/SlideCaptcha.vue'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const route = useRoute()
const authStore = useAuthStore()

const formRef = ref()
const slideRef = ref()
const loading = ref(false)
const captchaKey = ref('')
const captchaBase64 = ref('')
// 滑块行为验证通过后由 SlideCaptcha 组件回调写入的二次校验凭证
const captchaVerification = ref('')

function onSlideVerified(value) {
  captchaVerification.value = value
}

function onSlideFailed() {
  captchaVerification.value = ''
}

const form = ref({
  username: 'admin',
  password: 'admin123',
  captchaCode: '',
  captchaKey: ''
})

const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
  captchaCode: [{ required: true, message: '请输入验证码', trigger: 'blur' }]
}

async function refreshCaptcha() {
  try {
    const res = await getCaptcha()
    captchaKey.value = res.data.captchaKey
    captchaBase64.value = res.data.captchaBase64
    form.value.captchaKey = captchaKey.value
    form.value.captchaCode = ''
  } catch (e) {
    // error handled in interceptor
  }
}

async function handleLogin() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  if (!captchaVerification.value) {
    ElMessage.warning('请先完成滑块验证')
    slideRef.value?.refresh()
    return
  }
  loading.value = true
  try {
    await authStore.loginAction({
      username: form.value.username,
      password: form.value.password,
      captchaCode: form.value.captchaCode,
      captchaKey: form.value.captchaKey,
      captchaVerification: captchaVerification.value
    })
    ElMessage.success('登录成功')
    const redirect = route.query.redirect || '/dashboard'
    router.push(redirect)
  } catch (e) {
    captchaVerification.value = ''
    slideRef.value?.refresh()
    refreshCaptcha()
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  refreshCaptcha()
})
</script>

<style scoped>
.login-page {
  height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  overflow: hidden;
}
.login-box {
  width: 400px;
  background: #fff;
  border-radius: 12px;
  padding: 28px 32px 20px;
  box-shadow: 0 20px 60px rgba(0, 0, 0, 0.2);
}
.login-header {
  text-align: center;
  margin-bottom: 18px;
}
.login-header h2 {
  margin: 6px 0 2px;
  color: #303133;
  font-size: 20px;
}
.login-header p {
  margin: 0;
  color: #909399;
  font-size: 13px;
}
.login-box :deep(.el-form-item) {
  margin-bottom: 12px;
}
.login-box :deep(.el-form-item:last-child) {
  margin-bottom: 0;
}
.captcha-row {
  display: flex;
  gap: 8px;
  width: 100%;
}
.captcha-row .el-input {
  flex: 1;
}
.captcha-img {
  width: 130px;
  height: 30px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #f5f7fa;
  border: 1px solid #dcdfe6;
  border-radius: 4px;
  cursor: pointer;
  overflow: hidden;
}
.captcha-img img {
  width: 100%;
  height: 100%;
}
.captcha-img span {
  color: #909399;
  font-size: 12px;
}
.login-footer {
  text-align: center;
  margin-top: 16px;
  color: #c0c4cc;
  font-size: 12px;
}
</style>