import { createApp } from 'vue'
import { createPinia } from 'pinia'
// v-loading 指令按需引入：直接走组件级 es 路径，避免 element-plus barrel 全量入口（F1）
import { vLoading } from 'element-plus/es/components/loading/index'
// F1：Element Plus 改按需自动引入（见 vite.config.js 的 AutoImport/Components + ElementPlusResolver）。
// 模板中的 el-* 组件由 unplugin-vue-components 按需解析；此处仅补齐 JS API（ElMessage/ElMessageBox）
// 与 v-loading 指令的样式/注册——这三者无法被模板解析器覆盖，需要手动引入。
import 'element-plus/es/components/message/style/css'
import 'element-plus/es/components/message-box/style/css'
import 'element-plus/es/components/loading/style/css'
import App from './App.vue'
import router from './router'
import request from './api/request'
import smCrypto from './utils/smCrypto'
import { ENDPOINT_PUBLIC_KEY } from './constants'
import './style.css'

async function bootstrapCrypto() {
  // 客户端 SM2 密钥：严格验签要求每个加密请求都带合法签名，
  // 浏览器只能用自己的私钥签名，因此启动即确保本地密钥存在且公钥未过期（过期自动续期）。
  smCrypto.ensureClientKeyPair()
  await smCrypto.ensureClientKeyRegistered()

  // 加密配置始终拉取最新（接口本身仅几毫秒）：服务端轮换 SM4/SM2 密钥后，
  // 若命中 sessionStorage 旧缓存会导致 MAC/解密/验签全部失败且无自愈路径。
  // 缓存仅在拉取失败时兜底（离线/服务未启动时至少能解析历史会话）。
  try {
    // F11：裸 fetch 改走统一 axios 实例（GET 不触发加密拦截器；端点亦在 request.js 加密跳过白名单内）
    const json = await request.get(ENDPOINT_PUBLIC_KEY)
    if (json && json.success && json.data) {
      smCrypto.initCryptoConfig(json.data)
      return
    }
    console.warn('[SM4] /auth/public-key 返回异常:', json)
  } catch (e) {
    console.warn('[SM4] 拉取加密配置失败:', e.message)
  }
  if (!smCrypto.loadCryptoConfigFromCache()) {
    console.warn('[SM4] 加密配置不可用，登录请求将无法加密')
  }
}

bootstrapCrypto().finally(() => {
  const app = createApp(App)

  app.use(createPinia())
  app.use(router)
  // F1：v-loading 指令按需手动注册（指令无法由 unplugin 自动解析）
  app.directive('loading', vLoading)
  app.mount('#app')
})
