import { defineStore } from 'pinia'
import { login, logout, getCurrentUser } from '@/api/auth'

export const useAuthStore = defineStore('auth', {
  state: () => ({
    token: localStorage.getItem('token') || '',
    userInfo: JSON.parse(localStorage.getItem('userInfo') || 'null'),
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
      localStorage.setItem('token', data.token)
      localStorage.setItem('userInfo', JSON.stringify(this.userInfo))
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
      localStorage.setItem('userInfo', JSON.stringify(this.userInfo))
    },
    clearAuth() {
      this.token = ''
      this.userInfo = null
      this.roles = []
      this.permissions = []
      localStorage.removeItem('token')
      localStorage.removeItem('userInfo')
    }
  }
})