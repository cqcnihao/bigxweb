import { defineStore } from 'pinia'
import { login, logout, getCurrentUser } from '@/api/auth'
import { STORAGE_KEY_TOKEN, STORAGE_KEY_USER_INFO, STORAGE_KEY_TOKEN_EXPIRE_AT } from '@/constants'

// db-scheduler-ui 是浏览器原生 SPA，其 /db-scheduler-api/** 请求不携带 Authorization 头，
// 登录态通过同域 Cookie 传递（网关 SaTokenAuthGlobalFilter 做 Cookie 兜底校验）。
const DB_SCHED_TOKEN_COOKIE = 'DB_SCHED_TOKEN'

function syncDbSchedulerCookie(token) {
  if (token) {
    document.cookie = `${DB_SCHED_TOKEN_COOKIE}=${encodeURIComponent(token)}; path=/; SameSite=Lax`
  } else {
    document.cookie = `${DB_SCHED_TOKEN_COOKIE}=; path=/; Max-Age=0; SameSite=Lax`
  }
}

// F10：JSON.parse 容错，脏数据（非 JSON）直接清除而不是阻断启动
function readStoredUserInfo() {
  try {
    return JSON.parse(localStorage.getItem(STORAGE_KEY_USER_INFO) || 'null')
  } catch (e) {
    localStorage.removeItem(STORAGE_KEY_USER_INFO)
    return null
  }
}

function clearStoredAuth() {
  localStorage.removeItem(STORAGE_KEY_TOKEN)
  localStorage.removeItem(STORAGE_KEY_USER_INFO)
  localStorage.removeItem(STORAGE_KEY_TOKEN_EXPIRE_AT)
}

// F7：读取 token 时校验过期时间戳，过期即清除登录态（保守方案：仍存 localStorage）。
// TODO：长期方案应改为服务端下发 HttpOnly Cookie，需要后端配合，超出前端范围
function readStoredToken() {
  const token = localStorage.getItem(STORAGE_KEY_TOKEN)
  if (!token) return ''
  const expireAt = Number(localStorage.getItem(STORAGE_KEY_TOKEN_EXPIRE_AT) || 0)
  if (expireAt && Date.now() > expireAt) {
    clearStoredAuth()
    return ''
  }
  // 刷新后恢复 token 时同步 Cookie，保证 db-scheduler 管理台仍可访问
  syncDbSchedulerCookie(token)
  return token
}

// tokenTimeout 为后端返回的剩余有效秒数，换算为绝对过期时间戳持久化
function persistTokenExpire(tokenTimeout) {
  const timeoutSeconds = Number(tokenTimeout || 0)
  if (timeoutSeconds > 0) {
    localStorage.setItem(STORAGE_KEY_TOKEN_EXPIRE_AT, String(Date.now() + timeoutSeconds * 1000))
  } else {
    localStorage.removeItem(STORAGE_KEY_TOKEN_EXPIRE_AT)
  }
}

export const useAuthStore = defineStore('auth', {
  state: () => ({
    token: readStoredToken(),
    userInfo: readStoredUserInfo(),
    // F9：标记用户信息是否已装载（内存态），配合路由守卫在刷新后恢复 roles/permissions
    userInfoLoaded: false,
    roles: [],
    permissions: []
  }),
  getters: {
    isLoggedIn: (state) => !!state.token,
    username: (state) => state.userInfo?.username || '',
    nickname: (state) => state.userInfo?.nickname || '',
    deptId: (state) => state.userInfo?.deptId ?? null,
    tenantId: (state) => state.userInfo?.tenantId ?? null,
    dataScope: (state) => state.userInfo?.dataScope ?? null,
    dataScopeLabel: (state) => {
      const map = { 1: '全部数据', 2: '本部门及子部门', 3: '仅本部门', 4: '仅本人', 5: '自定义' }
      return map[state.userInfo?.dataScope] || '未设置'
    },
    hasRole: (state) => (role) => state.roles.includes(role),
    hasPermission: (state) => (perm) => state.permissions.includes(perm) || state.permissions.includes('*')
  },
  actions: {
    async loginAction(loginForm) {
      const res = await login(loginForm)
      const data = res.data
      this.token = data.token
      this.userInfo = {
        userId: data.userId,
        username: data.username,
        nickname: data.nickname,
        tokenTimeout: data.tokenTimeout,
        deptId: data.deptId ?? null,
        tenantId: data.tenantId ?? null,
        dataScope: data.dataScope ?? null
      }
      this.roles = data.roles || []
      this.permissions = data.permissions || []
      this.userInfoLoaded = true
      localStorage.setItem(STORAGE_KEY_TOKEN, data.token)
      localStorage.setItem(STORAGE_KEY_USER_INFO, JSON.stringify(this.userInfo))
      persistTokenExpire(data.tokenTimeout)
      // 同步同域 Cookie，供 db-scheduler 管理台（浏览器原生 SPA）通过网关鉴权
      syncDbSchedulerCookie(data.token)
      return data
    },
    async logoutAction() {
      try {
        await logout()
      } catch (e) {
        // ignore
      }
      this.clearAuth()
    },
    async fetchUserInfo() {
      const res = await getCurrentUser()
      const data = res.data
      this.userInfo = {
        userId: data.userId,
        username: data.username,
        nickname: data.nickname,
        tokenTimeout: data.tokenTimeout,
        deptId: data.deptId ?? null,
        tenantId: data.tenantId ?? null,
        dataScope: data.dataScope ?? null
      }
      this.roles = data.roles || []
      this.permissions = data.permissions || []
      this.userInfoLoaded = true
      localStorage.setItem(STORAGE_KEY_USER_INFO, JSON.stringify(this.userInfo))
      persistTokenExpire(data.tokenTimeout)
    },
    clearAuth() {
      this.token = ''
      this.userInfo = null
      this.userInfoLoaded = false
      this.roles = []
      this.permissions = []
      clearStoredAuth()
      syncDbSchedulerCookie('')
    }
  }
})
