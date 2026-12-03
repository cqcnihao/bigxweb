<template>
  <div class="page">
    <el-card>
      <template #header>
        <div class="card-header">
          <span>离网 OCR 识别</span>
          <el-tag type="info" size="small">Tesseract 本地识别 · 全程无外网请求</el-tag>
        </div>
      </template>

      <el-tabs v-model="mode">
        <el-tab-pane label="验证码识别" name="captcha" />
        <el-tab-pane label="单行文本识别" name="text" />
      </el-tabs>

      <el-row :gutter="24">
        <!-- 左：图片输入 -->
        <el-col :span="12">
          <div
            class="drop-zone"
            :class="{ dragging }"
            @click="pickFile"
            @dragover.prevent="dragging = true"
            @dragleave="dragging = false"
            @drop.prevent="onDrop"
          >
            <template v-if="previewUrl">
              <img :src="previewUrl" class="preview" alt="预览" />
            </template>
            <template v-else>
              <el-icon :size="42"><UploadFilled /></el-icon>
              <p>点击选择图片，或拖拽 / Ctrl+V 粘贴截图</p>
              <p class="hint">支持 png / jpg / bmp · 识别在本机完成，图片不会上传到外部网络</p>
            </template>
          </div>
          <input ref="fileInput" type="file" accept="image/*" hidden @change="onFileChange" />

          <div class="actions">
            <el-button type="primary" :loading="recognizing" :disabled="!file" @click="recognize">
              {{ recognizing ? '识别中…' : '开始识别' }}
            </el-button>
            <el-button v-if="file" @click="reset">清空</el-button>
          </div>
          <el-progress v-if="uploadPercent > 0 && uploadPercent < 100" :percentage="uploadPercent" />
        </el-col>

        <!-- 右：识别结果 -->
        <el-col :span="12">
          <el-descriptions :column="1" border>
            <el-descriptions-item label="识别模式">
              {{ mode === 'captcha' ? '验证码（放大 + 去噪 + 二值化预处理）' : '单行文本（原始直识）' }}
            </el-descriptions-item>
            <el-descriptions-item label="识别结果">
              <template v-if="result !== null">
                <span class="result-text">{{ result || '（无匹配内容）' }}</span>
                <el-button
                  v-if="result"
                  size="small"
                  type="primary"
                  link
                  :icon="DocumentCopy"
                  @click="copyResult"
                >复制</el-button>
              </template>
              <span v-else class="hint">— 待识别 —</span>
            </el-descriptions-item>
            <el-descriptions-item label="耗时">
              {{ elapsedMs !== null ? elapsedMs + ' ms' : '—' }}
            </el-descriptions-item>
          </el-descriptions>

          <el-alert
            v-if="firstCallHint"
            type="info"
            :closable="false"
            show-icon
            title="首次调用需解压本机 native 库，耗时较长属正常现象，后续调用将显著加快"
            class="first-hint"
          />
        </el-col>
      </el-row>
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount } from 'vue'
import { ElMessage } from 'element-plus'
import { UploadFilled, DocumentCopy } from '@element-plus/icons-vue'
import { recognizeCaptcha, recognizeText } from '@/api/ocr'

const mode = ref('captcha')
const file = ref(null)
const previewUrl = ref('')
const dragging = ref(false)
const recognizing = ref(false)
const result = ref(null)
const elapsedMs = ref(null)
const uploadPercent = ref(0)
const firstCallHint = ref(false)
const fileInput = ref(null)

function pickFile() {
  fileInput.value?.click()
}

function onFileChange(e) {
  const f = e.target.files?.[0]
  if (f) accept(f)
  e.target.value = ''
}

function onDrop(e) {
  dragging.value = false
  const f = e.dataTransfer?.files?.[0]
  if (f && f.type.startsWith('image/')) accept(f)
  else ElMessage.warning('请拖入图片文件')
}

function onPaste(e) {
  const item = Array.from(e.clipboardData?.items || []).find(i => i.type.startsWith('image/'))
  if (item) {
    const f = item.getAsFile()
    if (f) accept(f)
  }
}

function accept(f) {
  file.value = f
  result.value = null
  elapsedMs.value = null
  firstCallHint.value = false
  if (previewUrl.value) URL.revokeObjectURL(previewUrl.value)
  previewUrl.value = URL.createObjectURL(f)
}

function reset() {
  file.value = null
  result.value = null
  elapsedMs.value = null
  uploadPercent.value = 0
  firstCallHint.value = false
  if (previewUrl.value) URL.revokeObjectURL(previewUrl.value)
  previewUrl.value = ''
}

async function recognize() {
  if (!file.value) return
  recognizing.value = true
  result.value = null
  uploadPercent.value = 0
  const start = performance.now()
  try {
    const onProgress = e => { if (e.total) uploadPercent.value = Math.round((e.loaded / e.total) * 100) }
    const res = mode.value === 'captcha'
      ? await recognizeCaptcha(file.value, onProgress)
      : await recognizeText(file.value, onProgress)
    result.value = res.data
    elapsedMs.value = Math.round(performance.now() - start)
    // 首次调用 native 解压耗时明显（>5s），提示一次避免误解为卡死
    if (elapsedMs.value > 5000) firstCallHint.value = true
  } catch (e) {
    // 错误提示由 request 拦截器统一弹出
  } finally {
    recognizing.value = false
  }
}

async function copyResult() {
  try {
    await navigator.clipboard.writeText(result.value)
    ElMessage.success('已复制')
  } catch {
    ElMessage.error('复制失败，请手动选择文本')
  }
}

onMounted(() => window.addEventListener('paste', onPaste))
onBeforeUnmount(() => window.removeEventListener('paste', onPaste))
</script>

<style scoped>
.page {
  padding: 16px;
}
.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.drop-zone {
  border: 1px dashed var(--el-border-color);
  border-radius: 8px;
  min-height: 220px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  color: var(--el-text-color-secondary);
  transition: border-color 0.2s;
}
.drop-zone:hover,
.drop-zone.dragging {
  border-color: var(--el-color-primary);
  color: var(--el-color-primary);
}
.drop-zone p {
  margin: 8px 0 0;
  font-size: 14px;
}
.drop-zone .hint {
  font-size: 12px;
  color: var(--el-text-color-placeholder);
}
.preview {
  max-width: 100%;
  max-height: 260px;
  object-fit: contain;
}
.actions {
  margin-top: 12px;
}
.result-text {
  font-size: 20px;
  font-weight: 600;
  letter-spacing: 2px;
  margin-right: 8px;
}
.first-hint {
  margin-top: 12px;
}
</style>
