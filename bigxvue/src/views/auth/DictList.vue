<template>
  <el-card shadow="never" class="dict-page">
    <template #header>
      <div class="page-header">
        <span class="title">字典管理</span>
        <div class="toolbar">
          <el-button v-if="authStore.hasPermission('auth:dict:create')" type="primary" :icon="Plus" @click="openTypeDialog(null)">新增类型</el-button>
          <el-button v-if="authStore.hasPermission('auth:dict:refresh')" :icon="Refresh" :loading="refreshing" @click="handleRefreshCache">刷新缓存</el-button>
        </div>
      </div>
    </template>

    <div class="main-layout">
      <aside class="type-sidebar">
        <div class="sidebar-header">
          <div class="sidebar-search-row">
            <el-input v-model="typeKeyword" size="small" placeholder="编码/名称" clearable @clear="onTypeSearch" @keyup.enter="onTypeSearch" />
            <el-button size="small" type="primary" :icon="Search" @click="onTypeSearch">查询</el-button>
          </div>
        </div>
        <el-menu :default-active="activeType" class="type-menu" @select="handleSelectType" v-loading="loadingTypes">
          <el-menu-item v-for="t in dictTypes" :key="t.dictCode" :index="t.dictCode">
            <div class="type-item">
              <div class="type-main">
                <el-tag size="small" :type="t.status === 1 ? 'success' : 'info'">{{ t.dictCode }}</el-tag>
                <span class="type-name">{{ t.dictName }}</span>
              </div>
              <div class="type-actions">
                <el-icon v-if="authStore.hasPermission('auth:dict:update')" size="14" @click.stop="openTypeDialog(t)"><Edit /></el-icon>
                <el-icon v-if="authStore.hasPermission('auth:dict:delete')" size="14" @click.stop="handleDeleteType(t)"><Delete /></el-icon>
              </div>
            </div>
          </el-menu-item>
        </el-menu>
        <div class="sidebar-pagination">
          <el-pagination
            small
            layout="prev, pager, next, total"
            :current-page="typePage.current"
            :page-size="typePage.size"
            :total="typePage.total"
            @current-change="onTypePageChange"
          />
        </div>
      </aside>

      <section class="data-panel" v-loading="loadingData">
        <template v-if="activeTypeObj">
          <div class="panel-header">
            <div>
              <el-tag size="small" type="success">{{ activeTypeObj.dictCode }}</el-tag>
              <span class="panel-title">{{ activeTypeObj.dictName }}</span>
              <span v-if="activeTypeObj.remark" class="panel-remark">— {{ activeTypeObj.remark }}</span>
            </div>
            <div style="display:flex; gap:10px; align-items:center">
              <el-input v-model="dataKeyword" size="small" placeholder="编码/标签" clearable style="width:160px" @clear="onDataSearch" @keyup.enter="onDataSearch" />
              <el-select v-model="dataStatus" size="small" placeholder="状态" clearable style="width:100px">
                <el-option label="启用" :value="1" />
                <el-option label="禁用" :value="0" />
              </el-select>
              <el-button size="small" type="primary" :icon="Search" @click="onDataSearch">查询</el-button>
              <el-select v-model="currentLang" size="small" style="width:140px" @change="onLangChange">
                <el-option label="简体中文" value="zh-CN" />
                <el-option label="English" value="en-US" />
                <el-option label="日本語" value="ja-JP" />
                <el-option label="繁体中文" value="zh-TW" />
              </el-select>
              <el-button v-if="authStore.hasPermission('auth:dict:create')" type="primary" size="small" :icon="Plus" @click="openDataDialog(null)">新增字典项</el-button>
            </div>
          </div>
          <el-table :data="dictDataList" border size="small" stripe>
            <el-table-column prop="itemCode" label="编码" width="140" />
            <el-table-column prop="itemValue" label="值" width="120" />
            <el-table-column :label="'标签 (' + (LANG_LABEL[currentLang] || currentLang) + ')'" min-width="160">
              <template #default="{ row }">
                {{ translatedLabels[row.itemCode] ?? row.label }}
                <span v-if="translatedLabels[row.itemCode] && translatedLabels[row.itemCode] !== row.label" class="translated-badge">译</span>
                <span v-else-if="currentLang !== 'zh-CN'" class="fallback-tip">(无翻译)</span>
              </template>
            </el-table-column>
            <el-table-column prop="color" label="颜色" width="100">
              <template #default="{ row }">
                <el-tag v-if="row.color" :color="row.color" effect="dark" size="small">{{ row.color }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="sort" label="排序" width="70" />
            <el-table-column prop="status" label="状态" width="80">
              <template #default="{ row }">
                <el-tag size="small" :type="row.status === 1 ? 'success' : 'danger'">
                  {{ row.status === 1 ? '启用' : '禁用' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="200" fixed="right">
              <template #default="{ row }">
                <el-button v-if="authStore.hasPermission('auth:dict:update')" link type="primary" size="small" @click="openDataDialog(row)">编辑</el-button>
                <el-button v-if="authStore.hasPermission('auth:dict:update')" link type="primary" size="small" @click="openTranslations(row)">翻译</el-button>
                <el-button v-if="authStore.hasPermission('auth:dict:delete')" link type="danger" size="small" @click="handleDeleteData(row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
          <div class="data-pagination">
            <el-pagination
              small
              layout="total, sizes, prev, pager, next, jumper"
              :current-page="dataPage.current"
              :page-size="dataPage.size"
              :page-sizes="[5, 10, 20, 50]"
              :total="dataPage.total"
              @current-change="onDataPageChange"
              @size-change="onDataSizeChange"
            />
          </div>
        </template>
        <el-empty v-else description="请选择左侧字典类型" />
      </section>
    </div>

    <!-- 字典类型对话框 -->
    <el-dialog v-model="typeDialogVisible" :title="editingType ? '编辑字典类型' : '新增字典类型'" width="520px" destroy-on-close>
      <el-form :model="typeForm" :rules="typeRules" ref="typeFormRef" label-width="100px">
        <el-form-item label="字典编码" prop="dictCode">
          <el-input v-model="typeForm.dictCode" :disabled="!!editingType" placeholder="如 order_status" />
          <div class="form-tip">小写字母开头，仅含小写字母/数字/下划线，3-48 字符</div>
        </el-form-item>
        <el-form-item label="字典名称" prop="dictName">
          <el-input v-model="typeForm.dictName" placeholder="如 订单状态" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="typeForm.sort" :min="0" :max="999" />
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="typeForm.status" :active-value="1" :inactive-value="0" active-text="启用" inactive-text="禁用" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="typeForm.remark" type="textarea" :rows="2" maxlength="255" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="typeDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitType">确定</el-button>
      </template>
    </el-dialog>

    <!-- 字典项对话框 -->
    <el-dialog v-model="dataDialogVisible" :title="editingData ? '编辑字典项' : '新增字典项'" width="580px" destroy-on-close>
      <el-form :model="dataForm" :rules="dataRules" ref="dataFormRef" label-width="110px">
        <el-form-item label="字典编码">
          <el-input v-model="dataForm.dictCode" disabled />
        </el-form-item>
        <el-form-item label="项编码" prop="itemCode">
          <el-input v-model="dataForm.itemCode" placeholder="如 pending" />
        </el-form-item>
        <el-form-item label="项值">
          <el-input v-model="dataForm.itemValue" placeholder="如 1" />
        </el-form-item>
        <el-form-item label="默认标签(中文)" prop="label">
          <el-input v-model="dataForm.label" placeholder="如 待确认" />
        </el-form-item>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="颜色">
              <el-input v-model="dataForm.color" placeholder="如 #F56C6C" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="图标">
              <el-input v-model="dataForm.icon" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="排序">
              <el-input-number v-model="dataForm.sort" :min="0" :max="999" style="width:100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态">
              <el-switch v-model="dataForm.status" :active-value="1" :inactive-value="0" active-text="启用" inactive-text="禁用" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="备注">
          <el-input v-model="dataForm.remark" type="textarea" :rows="2" maxlength="255" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dataDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitData">确定</el-button>
      </template>
    </el-dialog>

    <!-- 多语言翻译对话框 -->
    <el-dialog v-model="langDialogVisible" title="多语言翻译" width="620px" destroy-on-close>
      <div v-if="langEditing" v-loading="loadingTranslations">
        <div class="lang-info">
          <el-tag size="small" type="success">{{ langEditing.itemCode }}</el-tag>
          <span>默认中文：{{ langEditing.label }}</span>
        </div>
        <el-table :data="translations" border size="small">
          <el-table-column label="语言码" width="140">
            <template #default="{ row }">
              <el-select v-model="row.langCode" filterable allow-create default-first-option placeholder="zh-CN">
                <el-option label="简体中文" value="zh-CN" />
                <el-option label="English" value="en-US" />
                <el-option label="日本語" value="ja-JP" />
                <el-option label="繁体中文" value="zh-TW" />
                <el-option label="한국어" value="ko-KR" />
              </el-select>
            </template>
          </el-table-column>
          <el-table-column label="翻译标签">
            <template #default="{ row }">
              <el-input v-model="row.label" placeholder="翻译内容" />
            </template>
          </el-table-column>
          <el-table-column label="操作" width="80">
            <template #default="{ $index }">
              <el-button link type="danger" size="small" @click="translations.splice($index, 1)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-button type="primary" link :icon="Plus" @click="addTranslation" style="margin-top:8px">添加翻译</el-button>
      </div>
      <template #footer>
        <el-button @click="langDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitTranslations">保存</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, computed, onMounted, reactive } from 'vue'
import { Plus, Edit, Delete, Refresh, Search } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
const authStore = useAuthStore()
import {
  getDictItems,
  createDictType, updateDictType, deleteDictType,
  createDictData, updateDictData, deleteDictData,
  refreshDictCache, pageDictType, pageDictData, getDictTranslations
} from '@/api/dict'

const dictTypes = ref([])
const activeType = ref('')
const dictDataList = ref([])
const loadingTypes = ref(false)
const loadingData = ref(false)
const refreshing = ref(false)
const submitting = ref(false)
const currentLang = ref(localStorage.getItem('lang') || 'zh-CN')
const translatedLabels = ref({})
const typeKeyword = ref('')
const dataKeyword = ref('')
const dataStatus = ref(null)

const typePage = reactive({ current: 1, size: 10, total: 0 })
const dataPage = reactive({ current: 1, size: 10, total: 0 })
const LANG_LABEL = {
  'en-US': 'English',
  'ja-JP': '日本語',
  'zh-CN': '简体中文',
  'zh-TW': '繁体中文'
}

const typeDialogVisible = ref(false)
const editingType = ref(null)
const typeFormRef = ref(null)
const typeForm = reactive({ id: null, dictCode: '', dictName: '', remark: '', sort: 0, status: 1 })
const typeRules = {
  dictCode: [
    { required: true, message: '请输入字典编码', trigger: 'blur' },
    { pattern: /^[a-z][a-z0-9_]{2,47}$/, message: '小写字母开头，仅含小写字母/数字/下划线，3-48字符', trigger: 'blur' }
  ],
  dictName: [{ required: true, message: '请输入字典名称', trigger: 'blur' }]
}

const dataDialogVisible = ref(false)
const editingData = ref(null)
const dataFormRef = ref(null)
const dataForm = reactive({
  id: null, dictCode: '', itemCode: '', itemValue: '', label: '',
  color: '', icon: '', remark: '', sort: 0, status: 1
})
const dataRules = {
  itemCode: [{ required: true, message: '请输入项编码', trigger: 'blur' }],
  label: [{ required: true, message: '请输入默认中文标签', trigger: 'blur' }]
}

const langDialogVisible = ref(false)
const langEditing = ref(null)
const translations = ref([])
const loadingTranslations = ref(false)

const activeTypeObj = computed(() =>
  dictTypes.value.find(t => t.dictCode === activeType.value)
)

async function loadTypes() {
  loadingTypes.value = true
  try {
    const res = await pageDictType(typePage.current, typePage.size, typeKeyword.value || null)
    dictTypes.value = res.data?.records || []
    typePage.total = res.data?.total || 0
    if (dictTypes.value.length > 0 && !activeType.value) {
      activeType.value = dictTypes.value[0].dictCode
      dataPage.current = 1
      dataKeyword.value = ''
      dataStatus.value = null
      await loadData()
    } else if (dictTypes.value.length === 0) {
      activeType.value = ''
    }
  } catch (e) { console.error(e) }
  finally { loadingTypes.value = false }
}

async function loadData() {
  if (!activeType.value) return
  loadingData.value = true
  try {
    const res = await pageDictData(activeType.value, dataPage.current, dataPage.size, dataKeyword.value || null, dataStatus.value)
    dictDataList.value = res.data?.records || []
    dataPage.total = res.data?.total || 0
    await loadTranslations()
  } catch (e) { console.error(e) }
  finally { loadingData.value = false }
}

function onTypeSearch() { typePage.current = 1; loadTypes() }
function onTypePageChange(p) { typePage.current = p; loadTypes() }
function onDataSearch() { dataPage.current = 1; loadData() }
function onDataPageChange(p) { dataPage.current = p; loadData() }
function onDataSizeChange(s) { dataPage.size = s; dataPage.current = 1; loadData() }

async function loadTranslations() {
  if (currentLang.value === 'zh-CN') {
    translatedLabels.value = {}
    return
  }
  try {
    const res = await getDictItems(activeType.value)
    const list = res.data || []
    const translated = {}
    for (const item of list) {
      if (item.label) translated[item.itemCode] = item.label
    }
    translatedLabels.value = translated
  } catch (e) {
    console.error(e)
    translatedLabels.value = {}
  }
}

function onLangChange() {
  localStorage.setItem('lang', currentLang.value)
  loadTranslations()
}

function handleSelectType(index) {
  activeType.value = index
  loadData()
}

function resetTypeForm() {
  Object.assign(typeForm, { id: null, dictCode: '', dictName: '', remark: '', sort: 0, status: 1 })
}
function openTypeDialog(row) {
  editingType.value = row
  if (row) {
    Object.assign(typeForm, { id: row.id, dictCode: row.dictCode, dictName: row.dictName, remark: row.remark || '', sort: row.sort, status: row.status })
  } else { resetTypeForm() }
  typeDialogVisible.value = true
}
async function submitType() {
  await typeFormRef.value.validate()
  submitting.value = true
  try {
    if (editingType.value) {
      await updateDictType({ ...typeForm })
      ElMessage.success('已更新')
    } else {
      await createDictType({ ...typeForm })
      ElMessage.success('已创建')
    }
    typeDialogVisible.value = false
    await loadTypes()
  } catch (e) { console.error(e) }
  finally { submitting.value = false }
}
async function handleDeleteType(row) {
  try {
    await ElMessageBox.confirm(`确定删除字典类型 "${row.dictCode}"？其下所有字典项和翻译将一并删除。`, '警告', { type: 'warning' })
    await deleteDictType(row.dictCode)
    ElMessage.success('已删除')
    if (activeType.value === row.dictCode) activeType.value = ''
    await loadTypes()
  } catch (e) { if (e !== 'cancel') console.error(e) }
}

function resetDataForm() {
  Object.assign(dataForm, { id: null, dictCode: activeType.value, itemCode: '', itemValue: '', label: '', color: '', icon: '', remark: '', sort: 0, status: 1 })
}
function openDataDialog(row) {
  editingData.value = row
  if (row) {
    Object.assign(dataForm, {
      id: row.id, dictCode: row.dictCode, itemCode: row.itemCode, itemValue: row.itemValue,
      label: row.label, color: row.color || '', icon: row.icon || '', remark: row.remark || '',
      sort: row.sort, status: row.status
    })
  } else { resetDataForm() }
  dataDialogVisible.value = true
}
async function submitData() {
  await dataFormRef.value.validate()
  submitting.value = true
  try {
    if (editingData.value) {
      await updateDictData({ ...dataForm })
      ElMessage.success('已更新')
    } else {
      await createDictData({ ...dataForm })
      ElMessage.success('已创建')
    }
    dataDialogVisible.value = false
    await loadData()
  } catch (e) { console.error(e) }
  finally { submitting.value = false }
}
async function handleDeleteData(row) {
  try {
    await ElMessageBox.confirm(`确定删除字典项 "${row.itemCode}"？其多语言翻译将一并删除。`, '警告', { type: 'warning' })
    await deleteDictData(row.id)
    ElMessage.success('已删除')
    await loadData()
  } catch (e) { if (e !== 'cancel') console.error(e) }
}

async function openTranslations(row) {
  langEditing.value = row
  langDialogVisible.value = true
  loadingTranslations.value = true
  try {
    const res = await getDictTranslations(row.id)
    translations.value = res.data || []
    if (translations.value.length === 0) {
      translations.value = [{ langCode: '', label: '' }]
    }
  } catch (e) {
    console.error(e)
    translations.value = [{ langCode: '', label: '' }]
  } finally {
    loadingTranslations.value = false
  }
}
function addTranslation() {
  translations.value.push({ langCode: '', label: '' })
}
async function submitTranslations() {
  submitting.value = true
  try {
    await updateDictData({
      id: langEditing.value.id,
      dictCode: langEditing.value.dictCode,
      itemCode: langEditing.value.itemCode,
      label: langEditing.value.label,
      translations: translations.value.filter(t => t.langCode && t.label)
    })
    ElMessage.success('翻译已保存')
    langDialogVisible.value = false
  } catch (e) { console.error(e) }
  finally { submitting.value = false }
}

async function handleRefreshCache() {
  try {
    refreshing.value = true
    await refreshDictCache()
    ElMessage.success('缓存已刷新')
  } catch (e) { console.error(e) }
  finally { refreshing.value = false }
}

onMounted(loadTypes)
</script>

<style scoped>
.dict-page { height: calc(100vh - 120px); display: flex; flex-direction: column; }
.dict-page :deep(.el-card__body) { flex: 1; padding: 0; overflow: hidden; }
.page-header { display: flex; justify-content: space-between; align-items: center; }
.page-header .title { font-weight: bold; font-size: 16px; }
.toolbar { display: flex; gap: 10px; }
.main-layout { display: flex; height: 100%; }
.type-sidebar { width: 280px; border-right: 1px solid #ebeef5; overflow-y: auto; }
.sidebar-header { padding: 10px 12px; border-bottom: 1px solid #ebeef5; background: #fafafa; }
.sidebar-search-row { display: flex; gap: 6px; }
.sidebar-search-row .el-input { flex: 1; min-width: 0; }
.type-menu { border-right: none; }
.type-item { display: flex; justify-content: space-between; align-items: center; width: 100%; }
.type-main { display: flex; gap: 8px; align-items: center; flex: 1; min-width: 0; }
.type-name { font-size: 13px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.type-actions { display: flex; gap: 8px; opacity: 0; transition: opacity 0.2s; }
.type-menu .el-menu-item:hover .type-actions { opacity: 1; }
.data-panel { flex: 1; padding: 16px; overflow: auto; }
.panel-header { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px; }
.panel-title { font-weight: 600; margin-left: 8px; font-size: 15px; }
.panel-remark { color: #909399; font-size: 12px; margin-left: 6px; }
.form-tip { color: #909399; font-size: 12px; line-height: 1.4; margin-top: 4px; }
.sidebar-pagination { padding: 10px 12px; border-top: 1px solid #ebeef5; }
.data-pagination { display: flex; justify-content: flex-end; padding: 12px 0; }
.data-pagination :deep(.el-pagination) { --el-pagination-button-disabled-bg-color: transparent; }
.lang-info { display: flex; align-items: center; gap: 12px; margin-bottom: 12px; padding: 10px 12px; background: #f5f7fa; border-radius: 4px; font-size: 13px; }
.translated-badge { display: inline-block; margin-left: 6px; padding: 0 4px; height: 16px; line-height: 16px; font-size: 11px; color: #409eff; background: #ecf5ff; border-radius: 2px; }
.fallback-tip { color: #c0c4cc; font-size: 12px; margin-left: 4px; }
</style>