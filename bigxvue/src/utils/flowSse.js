/**
 * Flowable SSE 实时推送（big-flow /flow/sse/connect）—— 全局单例版
 *
 * 事件格式（服务端 SseEmitter，data 为 JSON 字符串需自行 parse）：
 *  - connected:    { message, timestamp }
 *  - heartbeat:    { timestamp }（30 秒一次，服务端保活）
 *  - notification: { title, content, link? } 或 { title, content, type, timestamp }
 *  - progress:     { taskId, current, total, percent, timestamp }
 *  - taskComplete: { taskId, successCount, failCount, status, timestamp }
 *
 * 单例说明：
 *  同一浏览器多个页面组件（如 TaskList 与 NotificationList 同时打开）共用
 *  一条 EventSource 连接（同一 userId），避免每页一条连接造成服务端
 *  SSE 连接数翻倍。组件卸载时 close() 只移除自己的回调；最后一个
 *  订阅者退出后才真正断开连接。
 *
 * 用法（兼容旧签名）：
 *   const sse = connectFlowSse(userId, { onNotification, onTaskComplete })
 *   sse.close()  // 组件卸载时调用
 */

const EVENT_NAMES = ['connected', 'notification', 'progress', 'taskComplete']

// 全局共享状态
let source = null
let sourceUserId = null
let retryTimer = null
let retryDelay = 3000
let refCount = 0
const listeners = Object.fromEntries(EVENT_NAMES.map(n => [n, new Set()]))

function safeParse(data) {
  try {
    return JSON.parse(data)
  } catch (e) {
    return data
  }
}

function dispatch(eventName, rawData) {
  const payload = safeParse(rawData)
  listeners[eventName]?.forEach(fn => {
    try {
      fn(payload)
    } catch (e) {
      console.error('[flowSse] listener error on "' + eventName + '"', e)
    }
  })
}

function teardown() {
  clearTimeout(retryTimer)
  retryTimer = null
  source?.close()
  source = null
  sourceUserId = null
  retryDelay = 3000
}

function connect(userId) {
  if (source) return
  source = new EventSource('/flow/sse/connect?userId=' + encodeURIComponent(userId))
  sourceUserId = userId

  EVENT_NAMES.forEach(name => {
    source.addEventListener(name, e => dispatch(name, e.data))
  })

  source.onerror = () => {
    source?.close()
    source = null
    // 还有订阅者时才重连；服务端主动断开后 EventSource 可能进入 CLOSED 态，需手动重建
    if (refCount > 0 && sourceUserId === userId) {
      retryTimer = setTimeout(() => {
        retryDelay = Math.min(retryDelay * 2, 60000)
        connect(userId)
      }, retryDelay)
    }
  }
}

/**
 * 订阅流程 SSE 推送（同一 userId 的所有调用共享一条连接）
 * @param {string|number} userId
 * @param {Object} handlers { onConnected, onNotification, onProgress, onTaskComplete }
 * @returns {{ close: Function }}
 */
export function connectFlowSse(userId, handlers = {}) {
  if (!userId || typeof window === 'undefined' || !window.EventSource) {
    return { close() {} }
  }

  // 用户变化时（如切换账号）先断开旧连接
  if (source && sourceUserId !== userId) {
    teardown()
  }

  const subs = []
  const add = (event, fn) => {
    if (typeof fn === 'function') {
      listeners[event].add(fn)
      subs.push([event, fn])
    }
  }
  add('connected', handlers.onConnected)
  add('notification', handlers.onNotification)
  add('progress', handlers.onProgress)
  add('taskComplete', handlers.onTaskComplete)

  refCount++
  connect(userId)

  return {
    close() {
      subs.forEach(([event, fn]) => listeners[event].delete(fn))
      refCount = Math.max(0, refCount - 1)
      if (refCount === 0) teardown()
    }
  }
}
