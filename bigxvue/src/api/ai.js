import request from './request'
import { STORAGE_KEY_TOKEN } from '@/constants'

/**
 * AI 对话 API。
 *
 * 后端 ChatController 类级 @SmPlain：请求/响应均明文。
 * 因此所有请求必须 `_skipEncrypt: true` 豁免 request.js 的 SM2/SM4 自动加密，
 * 否则后端按明文解析会失败。传输安全由 HTTPS + 网关 HMAC 签名保障。
 */

/** 同步对话：一次性返回完整回复 */
export function chat(data) {
  return request({
    url: '/ai/chat',
    method: 'post',
    data,
    _skipEncrypt: true,
    timeout: 120000
  })
}

/** 获取可用模型列表 */
export function listModels() {
  return request({
    url: '/ai/models',
    method: 'get',
    _skipEncrypt: true
  })
}

/**
 * 解析单个 SSE 帧，取出 data 文本。
 * Spring MVC 的 Flux<String> + text/event-stream 会将每个片段封装为 `data: xxx\n\n`。
 * 这里兼容标准 SSE 的多个 data 行（用 \n 连接）以及裸文本片段。
 */
function parseSseFrame(frame) {
  let data = ''
  let hasDataField = false
  for (const line of frame.split('\n')) {
    if (line.startsWith('data:')) {
      hasDataField = true
      const value = line.slice(5).replace(/^ /, '')
      data += (data ? '\n' : '') + value
    } else if (!hasDataField && line.trim()) {
      // 裸文本兼容（后端若改为 text/plain 流式输出）
      data += line
    }
  }
  return data
}

/**
 * 流式对话：用 fetch + ReadableStream 读取 SSE，逐片段回调。
 * 不能用 axios：响应是纯文本流（text/event-stream），axios 响应拦截器会尝试按 JSON 处理。
 *
 * @param {Object}  payload        { message, model }
 * @param {Function} onChunk       收到文本片段时回调 (text: string) => void
 * @param {AbortSignal} [signal]   用于中止生成
 * @returns {Promise<void>}
 */
export async function chatStream(payload, onChunk, signal) {
  const token = localStorage.getItem(STORAGE_KEY_TOKEN)
  const headers = { 'Content-Type': 'application/json' }
  if (token) headers.Authorization = token

  const response = await fetch('/ai/chat/stream', {
    method: 'POST',
    headers,
    body: JSON.stringify(payload),
    signal
  })

  if (response.status === 401) {
    localStorage.removeItem(STORAGE_KEY_TOKEN)
    throw new Error('登录已过期，请重新登录')
  }
  if (!response.ok) {
    let msg = `请求失败 (${response.status})`
    try {
      const body = await response.json()
      msg = body.message || msg
    } catch (_) {
      // 非 JSON 响应，保留默认消息
    }
    throw new Error(msg)
  }
  if (!response.body) {
    throw new Error('浏览器不支持流式响应')
  }

  const reader = response.body.getReader()
  const decoder = new TextDecoder('utf-8')
  let buffer = ''

  try {
    while (true) {
      const { done, value } = await reader.read()
      if (done) break
      buffer += decoder.decode(value, { stream: true })

      // SSE 以空行（\n\n）分隔事件；兼容 \r\n\r\n
      buffer = buffer.replace(/\r\n/g, '\n')
      let boundary
      while ((boundary = buffer.indexOf('\n\n')) !== -1) {
        const frame = buffer.slice(0, boundary)
        buffer = buffer.slice(boundary + 2)
        const text = parseSseFrame(frame)
        if (text) onChunk(text)
      }
    }
    // 处理末尾未以空行结束的残留
    if (buffer.trim()) {
      const text = parseSseFrame(buffer)
      if (text) onChunk(text)
    }
  } finally {
    reader.releaseLock?.()
  }
}
