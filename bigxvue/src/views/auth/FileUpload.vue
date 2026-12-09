<template>
  <div class="file-upload-page">
    <el-card>
      <template #header>
        <div class="card-header">
          <span>分片上传（断点续传）</span>
          <el-tag v-if="statusText" type="info" size="small">{{ statusText }}</el-tag>
        </div>
      </template>

      <template v-if="authStore.hasPermission('file:upload:create')">
        <el-upload
          :auto-upload="false"
          :show-file-list="false"
          :on-change="handleSelect"
          accept=""
        >
          <el-button type="primary" :loading="calcMd5ing || uploading">
            {{ calcMd5ing ? '计算摘要中…' : uploading ? '上传中…' : '选择文件' }}
          </el-button>
        </el-upload>
        <div class="tip">分片大小 2MB；重复选择同一文件会自动续传（仅上传缺失分片），完整文件已存在则秒传。</div>

        <template v-if="fileInfo">
          <el-descriptions :column="1" border class="info">
            <el-descriptions-item label="文件名">{{ fileInfo.name }}</el-descriptions-item>
            <el-descriptions-item label="大小">{{ formatSize(fileInfo.size) }}</el-descriptions-item>
            <el-descriptions-item label="MD5">{{ fileMd5 }}</el-descriptions-item>
          </el-descriptions>

          <el-progress
            :percentage="md5Progress < 100 ? md5Progress : uploadProgress"
            :status="uploadProgress === 100 ? 'success' : undefined"
            class="progress"
          />
          <div v-if="uploadId" class="tip">批次号：{{ uploadId }} · 分片 {{ doneChunks }}/{{ totalChunks }}</div>

          <div class="actions">
            <el-button type="success" :disabled="!accessUrl" @click="handleDownload()">下载文件</el-button>
            <el-button @click="reset">清除</el-button>
          </div>
        </template>
      </template>
      <el-alert v-else title="当前账号无上传权限（file:upload:create），仅可查看和下载" type="info" :closable="false" />
    </el-card>

    <el-card class="list-card">
      <template #header>
        <div class="card-header"><span>我的文件</span></div>
      </template>
      <el-form inline>
        <el-form-item>
          <el-input v-model="listQuery.keyword" placeholder="文件名关键字" clearable @keyup.enter="loadFiles(1)" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="loadFiles(1)">查询</el-button>
          <el-button @click="listQuery.keyword = ''; loadFiles(1)">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table :data="fileList" v-loading="listLoading" stripe size="small">
        <el-table-column prop="fileName" label="文件名" min-width="180" show-overflow-tooltip />
        <el-table-column label="大小" width="110">
          <template #default="{ row }">{{ formatSize(row.fileSize) }}</template>
        </el-table-column>
        <el-table-column prop="createTime" label="上传时间" width="170" />
        <el-table-column label="操作" width="180" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="handleDownload(row.uploadId, row.fileName)">下载</el-button>
            <el-button v-if="authStore.hasPermission('file:upload:create')" link type="danger"
                       @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination
        class="pagination"
        background
        layout="total, prev, pager, next"
        :current-page="listQuery.current"
        :page-size="listQuery.size"
        :total="listTotal"
        @current-change="loadFiles"
      />
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useAuthStore } from '@/stores/auth'
import { initUpload, uploadChunk, completeUpload, downloadFile, listFiles, deleteFile } from '@/api/file'
import { calcFileMd5 } from '@/utils/fileMd5'

const CHUNK_SIZE = 2 * 1024 * 1024
const authStore = useAuthStore()

const fileInfo = ref(null)
const fileMd5 = ref('')
const uploadId = ref('')
const accessUrl = ref('')
const doneChunks = ref(0)
const totalChunks = ref(0)
const md5Progress = ref(0)
const uploadProgress = ref(0)
const calcMd5ing = ref(false)
const uploading = ref(false)
const statusText = ref('')

const fileList = ref([])
const listTotal = ref(0)
const listLoading = ref(false)
const listQuery = reactive({ current: 1, size: 10, keyword: '' })

function formatSize(bytes) {
  if (!bytes) return '0 B'
  const units = ['B', 'KB', 'MB', 'GB']
  const i = Math.min(Math.floor(Math.log(bytes) / Math.log(1024)), units.length - 1)
  return (bytes / Math.pow(1024, i)).toFixed(2) + ' ' + units[i]
}

async function loadFiles(page) {
  listLoading.value = true
  try {
    const res = await listFiles({ current: page || 1, size: listQuery.size, keyword: listQuery.keyword })
    listQuery.current = page || 1
    fileList.value = res.data.records || []
    listTotal.value = res.data.total || 0
  } finally {
    listLoading.value = false
  }
}

function reset() {
  fileInfo.value = null
  fileMd5.value = ''
  uploadId.value = ''
  accessUrl.value = ''
  doneChunks.value = 0
  totalChunks.value = 0
  md5Progress.value = 0
  uploadProgress.value = 0
  statusText.value = ''
}

async function handleSelect(uploadFile) {
  // on-change 回调参数是 el-upload 的 UploadFile 包装对象，原始 File 在 .raw
  const file = uploadFile.raw || uploadFile
  reset()
  fileInfo.value = { name: file.name, size: file.size }
  calcMd5ing.value = true
  statusText.value = '计算文件摘要'
  try {
    fileMd5.value = await calcFileMd5(file, p => { md5Progress.value = p })
    md5Progress.value = 100
    await startUpload(file)
    await loadFiles(1)
  } catch (e) {
    statusText.value = '失败: ' + (e.message || e.response?.data?.message || '未知错误')
    ElMessage.error(statusText.value)
  } finally {
    calcMd5ing.value = false
    uploading.value = false
  }
}

async function startUpload(file) {
  uploading.value = true
  statusText.value = '初始化上传'
  const initRes = await initUpload({
    fileName: file.name,
    fileSize: file.size,
    chunkSize: CHUNK_SIZE,
    md5: fileMd5.value
  })
  const init = initRes.data
  uploadId.value = init.uploadId
  totalChunks.value = init.totalChunks
  const uploaded = init.uploadedChunks || []

  if (init.completed) {
    accessUrl.value = init.accessUrl
    uploadProgress.value = 100
    doneChunks.value = totalChunks.value
    statusText.value = '秒传成功'
    ElMessage.success('文件已存在，秒传完成')
    return
  }

  doneChunks.value = uploaded.length
  uploadProgress.value = Math.round((doneChunks.value / totalChunks.value) * 100)
  if (uploaded.length) {
    ElMessage.info(`检测到未完成批次，从第 ${doneChunks.value + 1} 片继续`)
  }

  statusText.value = '上传中'
  for (let i = 0; i < totalChunks.value; i++) {
    if (uploaded.includes(i)) continue
    const start = i * CHUNK_SIZE
    const blob = file.slice(start, Math.min(start + CHUNK_SIZE, file.size))
    await uploadChunk(uploadId.value, i, blob, event => {
      if (event.total) {
        const current = Math.round(((i + event.loaded / event.total) / totalChunks.value) * 100)
        uploadProgress.value = Math.min(current, 99)
      }
    })
    doneChunks.value = i + 1
    uploadProgress.value = Math.round((doneChunks.value / totalChunks.value) * 100)
  }

  statusText.value = '合并中'
  const completeRes = await completeUpload(uploadId.value)
  accessUrl.value = completeRes.data.accessUrl
  uploadProgress.value = 100
  statusText.value = '上传完成'
  ElMessage.success('上传完成')
}

async function handleDownload(id, name) {
  const targetId = id || uploadId.value
  if (!targetId) return
  const res = await downloadFile(targetId)
  const url = URL.createObjectURL(res)
  const a = document.createElement('a')
  a.href = url
  a.download = name || fileInfo.value?.name || 'download'
  a.click()
  URL.revokeObjectURL(url)
}

async function handleDelete(row) {
  await ElMessageBox.confirm(`确认删除「${row.fileName}」？此操作不可恢复。`, '提示', { type: 'warning' })
  await deleteFile(row.uploadId)
  ElMessage.success('已删除')
  if (uploadId.value === row.uploadId) reset()
  await loadFiles(listQuery.current)
}

onMounted(loadFiles)
</script>

<style scoped>
.file-upload-page { padding: 20px; }
.card-header { display: flex; justify-content: space-between; align-items: center; }
.tip { color: #909399; font-size: 12px; margin-top: 10px; }
.info { margin-top: 18px; }
.progress { margin-top: 18px; }
.actions { margin-top: 18px; display: flex; gap: 10px; }
.list-card { margin-top: 20px; }
.pagination { margin-top: 14px; justify-content: flex-end; }
</style>
