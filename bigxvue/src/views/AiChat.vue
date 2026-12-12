<template>
  <div class="ai-chat-page">
    <el-card class="chat-card" shadow="never">
      <template #header>
        <div class="chat-header">
          <div class="chat-title">
            <el-icon :size="20"><MagicStick /></el-icon>
            <span>AI 对话</span>
            <el-tag size="small" type="info" effect="plain">DeepSeek / GLM / Qwen</el-tag>
          </div>
          <div class="chat-header-actions">
            <el-select v-model="selectedModel" size="small" style="width: 150px" :disabled="loading">
              <el-option v-for="m in models" :key="m.value" :label="m.label" :value="m.value" />
            </el-select>
            <el-tooltip content="流式输出" placement="bottom">
              <el-switch v-model="streamMode" size="small" active-text="流式" inactive-text="同步"
                :disabled="loading" style="margin-left: 12px" />
            </el-tooltip>
            <el-button size="small" :disabled="loading || messages.length === 0" @click="clearMessages"
              style="margin-left: 12px">清空</el-button>
          </div>
        </div>
      </template>

      <div ref="messageListRef" class="message-list">
        <div v-if="messages.length === 0" class="empty-hint">
          <el-icon :size="40"><MagicStick /></el-icon>
          <p>输入问题开始对话，Shift + Enter 换行，Enter 发送</p>
        </div>

        <div v-for="(msg, index) in messages" :key="index" class="message-row"
          :class="msg.role === 'user' ? 'user-row' : 'assistant-row'">
          <el-avatar :size="32" :class="msg.role === 'user' ? 'user-avatar' : 'ai-avatar'">
            {{ msg.role === 'user' ? '我' : 'AI' }}
          </el-avatar>
          <div class="message-body">
            <div class="message-meta">
              <span class="message-author">{{ msg.role === 'user' ? '我' : (msg.modelLabel || 'AI') }}</span>
              <span class="message-time">{{ msg.time }}</span>
            </div>
            <div class="message-bubble" :class="msg.role === 'user' ? 'user-bubble' : 'assistant-bubble'">
              <span class="message-text">{{ msg.content }}</span>
              <span v-if="msg.generating" class="typing-cursor">▌</span>
            </div>
          </div>
        </div>
      </div>

      <div class="input-area">
        <el-input v-model="inputText" type="textarea" :rows="3" resize="none"
          placeholder="向 AI 提问…（Enter 发送，Shift + Enter 换行）"
          :disabled="loading" @keydown="handleKeydown" />
        <div class="input-actions">
          <span class="input-tip">模型：{{ selectedModelLabel }} · {{ streamMode ? '流式输出' : '同步输出' }}</span>
          <el-button v-if="loading" type="danger" plain size="small" @click="stopGenerating">
            <el-icon><VideoPause /></el-icon>&nbsp;停止
          </el-button>
          <el-button type="primary" size="small" :loading="loading && !aborting"
            :disabled="!inputText.trim() || loading" @click="sendMessage">
            <el-icon><Promotion /></el-icon>&nbsp;发送
          </el-button>
        </div>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, computed, nextTick, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { chat, chatStream } from '@/api/ai'

const models = [
  { value: 'deepseek', label: 'DeepSeek' },
  { value: 'glm', label: '智谱 GLM' },
  { value: 'qwen', label: '通义千问' }
]

const selectedModel = ref('deepseek')
const streamMode = ref(true)
const inputText = ref('')
const messages = ref([])
const loading = ref(false)
const aborting = ref(false)
const messageListRef = ref(null)
let abortController = null

const selectedModelLabel = computed(() =>
  models.find(m => m.value === selectedModel.value)?.label || selectedModel.value
)

function nowTime() {
  return new Date().toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' })
}

function scrollToBottom() {
  nextTick(() => {
    if (messageListRef.value) {
      messageListRef.value.scrollTop = messageListRef.value.scrollHeight
    }
  })
}

function clearMessages() {
  messages.value = []
}

function handleKeydown(event) {
  if (event.key === 'Enter' && !event.shiftKey) {
    event.preventDefault()
    sendMessage()
  }
}

function stopGenerating() {
  aborting.value = true
  abortController?.abort()
}

async function sendMessage() {
  const text = inputText.value.trim()
  if (!text || loading.value) return

  const modelLabel = selectedModelLabel.value
  messages.value.push({ role: 'user', content: text, time: nowTime() })
  messages.value.push({ role: 'assistant', content: '', modelLabel, time: nowTime(), generating: true })
  const assistantMsg = messages.value[messages.value.length - 1]
  inputText.value = ''
  loading.value = true
  aborting.value = false
  scrollToBottom()

  try {
    if (streamMode.value) {
      abortController = new AbortController()
      await chatStream(
        { message: text, model: selectedModel.value },
        chunk => {
          assistantMsg.content += chunk
          scrollToBottom()
        },
        abortController.signal
      )
    } else {
      const res = await chat({ message: text, model: selectedModel.value })
      assistantMsg.content = res.data?.content || '（无回复内容）'
    }
  } catch (e) {
    if (e.name === 'AbortError' || aborting.value) {
      assistantMsg.content += '\n[已停止生成]'
    } else {
      assistantMsg.content = assistantMsg.content
        ? assistantMsg.content + '\n[请求失败] ' + (e.message || '')
        : '[请求失败] ' + (e.message || '')
      ElMessage.error(e.message || '请求失败')
    }
  } finally {
    assistantMsg.generating = false
    loading.value = false
    abortController = null
    scrollToBottom()
  }
}

onMounted(() => scrollToBottom())
</script>

<style scoped>
.ai-chat-page {
  padding: 16px;
  height: calc(100vh - 120px);
  box-sizing: border-box;
}

.chat-card {
  height: 100%;
  display: flex;
  flex-direction: column;
}

.chat-card :deep(.el-card__body) {
  flex: 1;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  padding: 0;
}

.chat-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.chat-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 16px;
  font-weight: 600;
}

.message-list {
  flex: 1;
  overflow-y: auto;
  padding: 20px;
  background: #f5f7fa;
}

.empty-hint {
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  color: #a8abb2;
  gap: 12px;
}

.empty-hint p {
  margin: 0;
  font-size: 14px;
}

.message-row {
  display: flex;
  gap: 10px;
  margin-bottom: 18px;
  align-items: flex-start;
}

.user-row {
  flex-direction: row-reverse;
}

.user-avatar {
  background: #409eff;
  color: #fff;
  flex-shrink: 0;
}

.ai-avatar {
  background: #67c23a;
  color: #fff;
  flex-shrink: 0;
}

.message-body {
  max-width: 75%;
  min-width: 0;
}

.message-meta {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 4px;
  font-size: 12px;
  color: #909399;
}

.user-row .message-meta {
  justify-content: flex-end;
}

.message-author {
  font-weight: 600;
}

.message-bubble {
  padding: 10px 14px;
  border-radius: 8px;
  font-size: 14px;
  line-height: 1.6;
  word-break: break-word;
  white-space: pre-wrap;
}

.user-bubble {
  background: #409eff;
  color: #fff;
  border-top-right-radius: 2px;
}

.assistant-bubble {
  background: #fff;
  color: #303133;
  border: 1px solid #e4e7ed;
  border-top-left-radius: 2px;
}

.typing-cursor {
  animation: blink 1s step-end infinite;
  color: #409eff;
}

@keyframes blink {
  50% { opacity: 0; }
}

.input-area {
  border-top: 1px solid #e4e7ed;
  padding: 12px 16px;
  background: #fff;
}

.input-actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 12px;
  margin-top: 10px;
}

.input-tip {
  margin-right: auto;
  font-size: 12px;
  color: #909399;
}
</style>
