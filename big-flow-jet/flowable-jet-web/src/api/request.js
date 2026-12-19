import axios from 'axios'
import { ElMessage } from 'element-plus'

const request = axios.create({
  baseURL: '/',
  timeout: 30000
})

let lastNotifyAt = 0
let lastNotifyText = ''

/** 统一的错误提示，避免拦截器和调用方 catch 在同一请求上重复弹两次。 */
function notifyError (message) {
  const text = message || '请求失败'
  const now = Date.now()
  if (text === lastNotifyText && now - lastNotifyAt < 800) return
  lastNotifyText = text
  lastNotifyAt = now
  ElMessage.error(text)
}

request.interceptors.request.use(config => {
  const token = localStorage.getItem('Authorization')
  if (token) {
    config.headers.Authorization = token
  }
  const user = localStorage.getItem('jet-current-user') || localStorage.getItem('X-User-Id')
  if (user && !config.headers['X-User-Id']) {
    config.headers['X-User-Id'] = user
  }
  return config
})

request.interceptors.response.use(
  response => {
    const data = response.data
    // JetResponse.code 是字符串 "0"，JetRt.code 是数字 0；按字符串归一后再判断，避免成功响应被判失败
    if (data && (data.success === false || (data.code !== undefined && String(data.code) !== '0'))) {
      const message = data.message || data.msg || '请求失败'
      notifyError(message)
      return Promise.reject(new Error(message))
    }
    // Spring 框架级错误体没有 code/success，不能当成业务数据返回
    const isFrameworkError = data && typeof data === 'object' && !Array.isArray(data) &&
      data.code === undefined && data.success === undefined && data.data === undefined &&
      (data.error !== undefined || data.path !== undefined || data.status !== undefined)
    if (isFrameworkError) {
      const message = data.message || data.error || `请求失败（HTTP ${data.status || response.status}）`
      notifyError(message)
      return Promise.reject(new Error(message))
    }
    return data?.data !== undefined ? data.data : data
  },
  error => {
    let message
    if (error.response?.status === 401) {
      message = '登录已过期'
    } else if (error.code === 'ECONNABORTED') {
      message = '请求超时，请稍后重试'
    } else if (!error.response) {
      message = '网络异常，请确认服务端已启动'
    } else {
      const body = error.response?.data
      message = body?.message || body?.msg || error.message || '网络异常'
    }
    notifyError(message)
    return Promise.reject(error)
  }
)

export default request
