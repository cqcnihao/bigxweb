<template>
  <div class="page">
    <el-card shadow="never">
      <div class="toolbar">
        <el-button type="primary" icon="Plus" @click="openCreate" v-if="authStore.hasPermission('auth:post:create')">
          新增岗位
        </el-button>
      </div>
      <el-table v-loading="loading" :data="rows" stripe>
        <el-table-column label="岗位编码" prop="postCode" width="160" />
        <el-table-column label="岗位名称" prop="postName" min-width="160" />
        <el-table-column label="排序" prop="sort" width="80" />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
              {{ row.status === 1 ? '启用' : '禁用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="关联用户数" width="110">
          <template #default="{ row }">
            <el-tag :type="row.userCount > 0 ? 'warning' : 'info'" size="small" effect="plain">
              {{ row.userCount }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="备注" prop="remark" min-width="140" show-overflow-tooltip />
        <el-table-column label="更新时间" prop="updateTime" width="170" />
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)" v-if="authStore.hasPermission('auth:post:update')">编辑</el-button>
            <el-button link type="danger" @click="onDelete(row)" v-if="authStore.hasPermission('auth:post:delete')">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 新增/编辑弹窗 -->
    <el-dialog v-model="dialogVisible" :title="form.postId ? '编辑岗位' : '新增岗位'" width="480px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="岗位编码" prop="postCode">
          <el-input v-model="form.postCode" :disabled="!!form.postId" placeholder="如 dev，小写字母开头" />
          <div class="field-tip" v-if="form.postId">编码创建后不可修改</div>
        </el-form-item>
        <el-form-item label="岗位名称" prop="postName">
          <el-input v-model="form.postName" maxlength="64" placeholder="如 开发工程师" />
        </el-form-item>
        <el-form-item label="排序" prop="sort">
          <el-input-number v-model="form.sort" :min="0" :max="9999" />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="form.status">
            <el-radio :value="1">启用</el-radio>
            <el-radio :value="0">禁用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="256" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onSave">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { listPosts, createPost, updatePost, deletePost } from '@/api/post'
import { useAuthStore } from '@/stores/auth'

const authStore = useAuthStore()
const loading = ref(false)
const saving = ref(false)
const rows = ref([])
const dialogVisible = ref(false)
const formRef = ref()

const form = reactive({ postId: null, postCode: '', postName: '', sort: 0, status: 1, remark: '' })
const rules = {
  postCode: [
    { required: true, message: '请输入岗位编码', trigger: 'blur' },
    { pattern: /^[a-z][a-z0-9_-]{0,31}$/, message: '小写字母开头的 1-32 位小写字母/数字/下划线/中划线', trigger: 'blur' }
  ],
  postName: [{ required: true, message: '请输入岗位名称', trigger: 'blur' }]
}

async function load() {
  loading.value = true
  try {
    const res = await listPosts()
    rows.value = res.data || []
  } finally {
    loading.value = false
  }
}

function openCreate() {
  Object.assign(form, { postId: null, postCode: '', postName: '', sort: 0, status: 1, remark: '' })
  dialogVisible.value = true
}

function openEdit(row) {
  Object.assign(form, {
    postId: row.postId, postCode: row.postCode, postName: row.postName,
    sort: row.sort, status: row.status, remark: row.remark || ''
  })
  dialogVisible.value = true
}

async function onSave() {
  await formRef.value.validate()
  saving.value = true
  try {
    if (form.postId) {
      await updatePost({ ...form })
      ElMessage.success('已保存')
    } else {
      await createPost({ ...form })
      ElMessage.success('已新增')
    }
    dialogVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function onDelete(row) {
  if (row.userCount > 0) {
    ElMessage.warning(`岗位已关联 ${row.userCount} 个用户，请先在用户管理中解除`)
    return
  }
  await ElMessageBox.confirm(`确定删除岗位「${row.postName}」吗？`, '提示', { type: 'warning' })
  await deletePost(row.postId)
  ElMessage.success('已删除')
  await load()
}

onMounted(load)
</script>

<style scoped>
.page { padding: 0; }
.toolbar { display: flex; justify-content: flex-end; margin-bottom: 12px; }
.field-tip { color: #909399; font-size: 12px; line-height: 1.4; }
</style>
