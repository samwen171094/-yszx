<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import {
  ElMessage,
  ElMessageBox,
  type FormInstance,
  type FormRules,
  type UploadInstance,
  type UploadRawFile,
  type UploadRequestOptions
} from 'element-plus'
import { Download, Plus, Refresh, Search, Upload } from '@element-plus/icons-vue'
import PageContainer from '@/components/PageContainer.vue'
import { ApiError } from '@/api/request'
import {
  auditQuestion,
  batchDeleteQuestions,
  batchQuestionStatus,
  confirmQuestionImport,
  createQuestion,
  deleteQuestion,
  downloadQuestionTemplate,
  exportQuestions,
  fetchQuestionDetail,
  fetchQuestionStats,
  fetchQuestions,
  previewQuestionImport,
  resubmitQuestion,
  updateQuestion,
  updateQuestionStatus
} from '@/api/questions'
import type { FileErrorItem } from '@/types/api'
import type {
  QuestionDetail,
  QuestionImportPreview,
  QuestionItem,
  QuestionPayload,
  QuestionStats
} from '@/types/content'

const TYPE_SINGLE = 1
const TYPE_MULTI = 2
const TYPE_JUDGE = 3
const TYPE_SHORT = 4

const loading = ref(false)
const rows = ref<QuestionItem[]>([])
const total = ref(0)
const stats = ref<QuestionStats>({
  total: 0,
  onShelfCount: 0,
  pendingCount: 0,
  singleChoiceCount: 0,
  multipleChoiceCount: 0,
  judgeCount: 0,
  shortAnswerCount: 0,
  stages: []
})

const query = reactive({
  keyword: '',
  stageId: undefined as number | undefined,
  type: undefined as number | undefined,
  difficulty: undefined as number | undefined,
  status: undefined as number | undefined,
  page: 1,
  pageSize: 10
})

const selectedRows = ref<QuestionItem[]>([])

// ---------- 新增/编辑弹窗 ----------
const dialogVisible = ref(false)
const dialogMode = ref<'create' | 'edit'>('create')
const editingId = ref<number | null>(null)
const editingStatus = ref(3)
const saving = ref(false)
const formRef = ref<FormInstance>()

interface OptionDraft {
  text: string
  correct: boolean
}

function defaultOptions(): OptionDraft[] {
  return [
    { text: '', correct: true },
    { text: '', correct: false }
  ]
}

const form = reactive({
  content: '',
  stageId: undefined as number | undefined,
  type: TYPE_SINGLE,
  difficulty: 2,
  tags: '',
  options: defaultOptions() as OptionDraft[],
  singleCorrectIndex: 0,
  judgeAnswer: '正确',
  shortAnswer: '',
  analysis: ''
})

const formRules: FormRules = {
  content: [{ required: true, message: '请输入题干', trigger: 'blur' }],
  stageId: [{ required: true, message: '请选择阶段', trigger: 'change' }]
}

// ---------- 详情弹窗 ----------
const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<QuestionDetail | null>(null)

// ---------- 审核驳回弹窗 ----------
const rejectVisible = ref(false)
const rejectingId = ref<number | null>(null)
const rejectReason = ref('')
const rejectSubmitting = ref(false)

// ---------- 导入弹窗 ----------
const importVisible = ref(false)
const importUploading = ref(false)
const importConfirming = ref(false)
const templateDownloading = ref(false)
const importFileName = ref('')
const preview = ref<QuestionImportPreview | null>(null)
const importErrors = ref<FileErrorItem[]>([])
const uploadRef = ref<UploadInstance>()

const exporting = ref(false)
let searchTimer: ReturnType<typeof setTimeout> | undefined

const stageDict = computed(() => stats.value.stages)

const statCards = computed(() => [
  { label: '题目总数', value: String(stats.value.total), icon: '📚', tone: 'blue' },
  { label: '已上架', value: String(stats.value.onShelfCount), icon: '✅', tone: 'green' },
  { label: '待审核', value: String(stats.value.pendingCount), icon: '⏳', tone: 'orange' },
  { label: '单选题', value: String(stats.value.singleChoiceCount), icon: '🔘', tone: 'blue' },
  { label: '多选题', value: String(stats.value.multipleChoiceCount), icon: '☑️', tone: 'green' },
  { label: '判断题', value: String(stats.value.judgeCount), icon: '⚖️', tone: 'orange' },
  { label: '简答题', value: String(stats.value.shortAnswerCount), icon: '✍️', tone: 'purple' }
])

function typeText(type: number) {
  return { 1: '单选', 2: '多选', 3: '判断', 4: '简答' }[type] ?? '未知'
}

function typeTagType(type: number) {
  return { 1: 'primary', 2: 'success', 3: 'warning', 4: 'info' }[type] ?? 'info'
}

function difficultyText(difficulty: number) {
  return { 1: '简单', 2: '中等', 3: '困难' }[difficulty] ?? '未知'
}

function statusText(status: number) {
  return { 1: '已上架', 2: '已下架', 3: '待审核', 5: '已驳回' }[status] ?? '未知'
}

function statusTagType(status: number) {
  return { 1: 'success', 2: 'info', 3: 'warning', 5: 'danger' }[status] ?? 'info'
}

function optionKey(index: number) {
  return String.fromCharCode(65 + index)
}

// ---------- 列表与统计 ----------
async function loadStats() {
  try {
    stats.value = await fetchQuestionStats()
  } catch {
    // 错误提示由请求拦截器统一展示
  }
}

async function loadQuestions() {
  loading.value = true
  try {
    const result = await fetchQuestions({
      keyword: query.keyword.trim() || undefined,
      stageId: query.stageId,
      type: query.type,
      difficulty: query.difficulty,
      status: query.status,
      page: query.page,
      pageSize: query.pageSize
    })
    rows.value = result.list
    total.value = result.total
    selectedRows.value = []
  } catch {
    // 错误提示由请求拦截器统一展示
  } finally {
    loading.value = false
  }
}

async function refreshAll() {
  await Promise.all([loadStats(), loadQuestions()])
}

function handleSearch() {
  query.page = 1
  loadQuestions()
}

function handleKeywordInput() {
  if (searchTimer) {
    clearTimeout(searchTimer)
  }
  searchTimer = setTimeout(handleSearch, 300)
}

function handleReset() {
  query.keyword = ''
  query.stageId = undefined
  query.type = undefined
  query.difficulty = undefined
  query.status = undefined
  query.page = 1
  loadQuestions()
}

function handleSizeChange() {
  query.page = 1
  loadQuestions()
}

function handleSelectionChange(selection: QuestionItem[]) {
  selectedRows.value = selection
}

// ---------- 新增/编辑 ----------
function openCreate() {
  dialogMode.value = 'create'
  editingId.value = null
  form.content = ''
  form.stageId = undefined
  form.type = TYPE_SINGLE
  form.difficulty = 2
  form.tags = ''
  form.options = defaultOptions()
  form.singleCorrectIndex = 0
  form.judgeAnswer = '正确'
  form.shortAnswer = ''
  form.analysis = ''
  dialogVisible.value = true
}

async function openEdit(row: QuestionItem) {
  try {
    const data = await fetchQuestionDetail(row.id)
    dialogMode.value = 'edit'
    editingId.value = row.id
    editingStatus.value = data.status
    form.content = data.content
    form.stageId = data.stageId
    form.type = data.type
    form.difficulty = data.difficulty
    form.tags = data.tags ?? ''
    form.analysis = data.analysis ?? ''
    form.judgeAnswer = data.type === TYPE_JUDGE ? (data.answer ?? '正确') : '正确'
    // 简答题编辑必须回填参考答案（全量覆盖语义，否则会被清空）
    form.shortAnswer = data.type === TYPE_SHORT ? (data.answer ?? '') : ''
    form.options = data.options.length
      ? data.options.map((option) => ({ text: option.optionText, correct: option.isCorrect }))
      : defaultOptions()
    form.singleCorrectIndex = Math.max(
      0,
      data.options.findIndex((option) => option.isCorrect)
    )
    dialogVisible.value = true
  } catch {
    // 错误提示由请求拦截器统一展示
  }
}

function handleTypeChange() {
  if (form.type === TYPE_SINGLE || form.type === TYPE_MULTI) {
    if (form.options.length < 2) {
      form.options = defaultOptions()
    }
    if (form.type === TYPE_SINGLE) {
      if (form.singleCorrectIndex >= form.options.length) {
        form.singleCorrectIndex = 0
      }
    } else {
      // 转多选时把单选的正确项标记落到各选项上
      form.options.forEach((option, index) => {
        option.correct = index === form.singleCorrectIndex
      })
    }
  }
}

function addOption() {
  if (form.options.length < 6) {
    form.options.push({ text: '', correct: false })
  }
}

function removeOption(index: number) {
  if (form.options.length <= 2) {
    return
  }
  form.options.splice(index, 1)
  if (form.singleCorrectIndex >= form.options.length) {
    form.singleCorrectIndex = 0
  }
}

async function handleSave() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) {
    return
  }

  const payload: QuestionPayload = {
    stageId: form.stageId as number,
    type: form.type,
    difficulty: form.difficulty,
    content: form.content.trim(),
    analysis: form.analysis.trim() || null,
    tags: form.tags.trim() || null
  }

  if (form.type === TYPE_SINGLE || form.type === TYPE_MULTI) {
    const texts = form.options.map((option) => option.text.trim())
    if (texts.some((text) => !text)) {
      ElMessage.warning('请填写完整的选项内容')
      return
    }
    if (texts.some((text) => text.length > 500)) {
      ElMessage.warning('选项内容不能超过 500 位')
      return
    }
    if (form.type === TYPE_MULTI && !form.options.some((option) => option.correct)) {
      ElMessage.warning('多选题至少勾选 1 个正确项')
      return
    }
    payload.options = form.options.map((option, index) => ({
      optionText: option.text.trim(),
      isCorrect: form.type === TYPE_SINGLE ? index === form.singleCorrectIndex : option.correct
    }))
  } else if (form.type === TYPE_JUDGE) {
    payload.answer = form.judgeAnswer
  } else {
    payload.answer = form.shortAnswer.trim() || null
  }

  saving.value = true
  try {
    if (dialogMode.value === 'create') {
      await createQuestion(payload)
      ElMessage.success('题目已创建，进入待审核')
    } else if (editingId.value != null) {
      await updateQuestion(editingId.value, payload)
      ElMessage.success('题目已更新')
    }
    dialogVisible.value = false
    await refreshAll()
  } catch {
    // 错误提示由请求拦截器统一展示
  } finally {
    saving.value = false
  }
}

async function handleDelete(row: QuestionItem) {
  try {
    await ElMessageBox.confirm('确定要删除该题目吗？删除后学员端不再出现，历史作答记录保留。', '删除题目', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  try {
    await deleteQuestion(row.id)
    ElMessage.success('题目已删除')
    detailVisible.value = false
    await refreshAll()
  } catch {
    // 错误提示由请求拦截器统一展示
  }
}

// ---------- 状态流转 ----------
async function handleAuditPass(row: QuestionItem) {
  try {
    await ElMessageBox.confirm('确定通过审核吗？通过后题目将上架。', '审核通过', {
      type: 'warning',
      confirmButtonText: '通过',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  try {
    await auditQuestion(row.id, { pass: true })
    ElMessage.success('审核通过，题目已上架')
    detailVisible.value = false
    await refreshAll()
  } catch {
    // 错误提示由请求拦截器统一展示
  }
}

function openReject(row: QuestionItem) {
  rejectingId.value = row.id
  rejectReason.value = ''
  rejectVisible.value = true
}

async function handleRejectSubmit() {
  const reason = rejectReason.value.trim()
  if (!reason) {
    ElMessage.warning('请填写驳回原因')
    return
  }
  if (rejectingId.value == null) {
    return
  }
  rejectSubmitting.value = true
  try {
    await auditQuestion(rejectingId.value, { pass: false, rejectReason: reason })
    ElMessage.success('已驳回，题目进入已驳回状态')
    rejectVisible.value = false
    detailVisible.value = false
    await refreshAll()
  } catch {
    // 错误提示由请求拦截器统一展示
  } finally {
    rejectSubmitting.value = false
  }
}

async function handleToggleStatus(row: QuestionItem, action: 'on' | 'off') {
  const message =
    action === 'off' ? '确定下架该题目吗？下架后学员端不可见。' : '确定上架该题目吗？上架后题目将回到待审核队列。'
  try {
    await ElMessageBox.confirm(message, action === 'off' ? '下架题目' : '上架题目', {
      type: 'warning',
      confirmButtonText: '确定',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  try {
    await updateQuestionStatus(row.id, action)
    ElMessage.success(action === 'off' ? '题目已下架' : '操作成功，题目回到待审核')
    detailVisible.value = false
    await refreshAll()
  } catch {
    // 错误提示由请求拦截器统一展示
  }
}

async function handleResubmit(row: QuestionItem) {
  try {
    await ElMessageBox.confirm('确定重新提交该题目吗？提交后将重新进入审核队列。', '重新提交', {
      type: 'warning',
      confirmButtonText: '确定',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  try {
    await resubmitQuestion(row.id)
    ElMessage.success('已重新提交，进入待审核')
    detailVisible.value = false
    await refreshAll()
  } catch {
    // 错误提示由请求拦截器统一展示
  }
}

// ---------- 批量操作 ----------
async function handleBatchStatus(action: 'on' | 'off') {
  const ids = selectedRows.value.map((row) => row.id)
  if (!ids.length) {
    return
  }
  const message =
    action === 'off'
      ? `确定批量下架选中的 ${ids.length} 道题目吗？`
      : `确定批量上架选中的 ${ids.length} 道题目吗？上架后题目将回到待审核队列。`
  try {
    await ElMessageBox.confirm(message, '批量操作', {
      type: 'warning',
      confirmButtonText: '确定',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  try {
    await batchQuestionStatus(ids, action)
    ElMessage.success('批量操作成功')
    await refreshAll()
  } catch {
    // 错误提示由请求拦截器统一展示
  }
}

async function handleBatchDelete() {
  const ids = selectedRows.value.map((row) => row.id)
  if (!ids.length) {
    return
  }
  try {
    await ElMessageBox.confirm(`确定批量删除选中的 ${ids.length} 道题目吗？`, '批量删除', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  try {
    await batchDeleteQuestions(ids)
    ElMessage.success('批量删除成功')
    await refreshAll()
  } catch {
    // 错误提示由请求拦截器统一展示
  }
}

// ---------- 详情 ----------
async function openDetail(row: QuestionItem) {
  detailLoading.value = true
  detailVisible.value = true
  try {
    detail.value = await fetchQuestionDetail(row.id)
  } catch {
    detailVisible.value = false
  } finally {
    detailLoading.value = false
  }
}

function editFromDetail() {
  if (!detail.value) {
    return
  }
  detailVisible.value = false
  openEdit({ id: detail.value.id } as QuestionItem)
}

// ---------- 导入 ----------
function openImport() {
  preview.value = null
  importErrors.value = []
  importFileName.value = ''
  importUploading.value = false
  importConfirming.value = false
  importVisible.value = true
}

function resetImportPreview() {
  preview.value = null
  importErrors.value = []
  importFileName.value = ''
  uploadRef.value?.clearFiles()
}

function beforeImportUpload(file: UploadRawFile) {
  const lower = file.name.toLowerCase()
  if (!lower.endsWith('.xlsx') && !lower.endsWith('.xls')) {
    ElMessage.error('仅支持 .xlsx/.xls 文件')
    return false
  }
  if (file.size > 5 * 1024 * 1024) {
    ElMessage.error('Excel 文件不能超过 5MB')
    return false
  }
  return true
}

async function uploadForPreview(options: UploadRequestOptions) {
  importFileName.value = options.file.name
  importUploading.value = true
  importErrors.value = []
  preview.value = null
  try {
    const result = await previewQuestionImport(options.file)
    preview.value = result
    options.onSuccess(result)
  } catch (error) {
    if (error instanceof ApiError && error.fileErrors?.length) {
      importErrors.value = error.fileErrors
    }
  } finally {
    importUploading.value = false
  }
}

async function handleTemplateDownload() {
  templateDownloading.value = true
  try {
    await downloadQuestionTemplate()
    ElMessage.success('模板下载已开始')
  } catch {
    // 错误提示由请求拦截器统一展示
  } finally {
    templateDownloading.value = false
  }
}

async function handleConfirmImport() {
  if (!preview.value) {
    return
  }
  importConfirming.value = true
  try {
    const result = await confirmQuestionImport(preview.value.token)
    ElMessage.success(`导入完成：共 ${result.totalCount} 道题，已进入待审核`)
    importVisible.value = false
    resetImportPreview()
    await refreshAll()
  } catch {
    // 错误提示由请求拦截器统一展示
  } finally {
    importConfirming.value = false
  }
}

// ---------- 导出 ----------
async function handleExport() {
  exporting.value = true
  try {
    await exportQuestions({
      keyword: query.keyword.trim() || undefined,
      stageId: query.stageId,
      type: query.type,
      difficulty: query.difficulty,
      status: query.status
    })
    ElMessage.success('导出已开始')
  } catch {
    // 错误提示由请求拦截器统一展示
  } finally {
    exporting.value = false
  }
}

onMounted(refreshAll)

onBeforeUnmount(() => {
  if (searchTimer) {
    clearTimeout(searchTimer)
  }
})
</script>

<template>
  <PageContainer title="题库管理" description="维护题目、审核上下架与 Excel 批量导入导出">
    <template #actions>
      <el-button :icon="Upload" v-permission="'question:import'" @click="openImport">导入Excel</el-button>
      <el-button :icon="Download" :loading="exporting" v-permission="'question:export'" @click="handleExport">
        导出Excel
      </el-button>
      <el-button type="primary" :icon="Plus" v-permission="'question:add'" @click="openCreate">
        新增题目
      </el-button>
    </template>

    <div class="stat-grid">
      <div v-for="card in statCards" :key="card.label" class="stat-card">
        <div class="stat-icon" :class="card.tone">{{ card.icon }}</div>
        <div class="stat-info">
          <div class="stat-value">{{ card.value }}</div>
          <div class="stat-label">{{ card.label }}</div>
        </div>
      </div>
    </div>

    <div class="filter-bar">
      <el-input
        v-model="query.keyword"
        class="filter-input"
        placeholder="搜索题干关键词..."
        clearable
        @input="handleKeywordInput"
        @keyup.enter="handleSearch"
        @clear="handleSearch"
      >
        <template #prefix><el-icon><Search /></el-icon></template>
      </el-input>

      <el-select
        v-model="query.stageId"
        class="filter-select-wide"
        placeholder="全部阶段"
        clearable
        filterable
        @change="handleSearch"
        @clear="query.stageId = undefined"
      >
        <el-option-group v-for="group in stageDict" :key="group.subjectId" :label="group.subjectName">
          <el-option v-for="stage in group.stages" :key="stage.id" :label="stage.name" :value="stage.id" />
        </el-option-group>
      </el-select>

      <el-select
        v-model="query.type"
        class="filter-select"
        placeholder="全部题型"
        clearable
        @change="handleSearch"
        @clear="query.type = undefined"
      >
        <el-option label="单选" :value="1" />
        <el-option label="多选" :value="2" />
        <el-option label="判断" :value="3" />
        <el-option label="简答" :value="4" />
      </el-select>

      <el-select
        v-model="query.difficulty"
        class="filter-select"
        placeholder="全部难度"
        clearable
        @change="handleSearch"
        @clear="query.difficulty = undefined"
      >
        <el-option label="简单" :value="1" />
        <el-option label="中等" :value="2" />
        <el-option label="困难" :value="3" />
      </el-select>

      <el-select
        v-model="query.status"
        class="filter-select"
        placeholder="全部状态"
        clearable
        @change="handleSearch"
        @clear="query.status = undefined"
      >
        <el-option label="已上架" :value="1" />
        <el-option label="已下架" :value="2" />
        <el-option label="待审核" :value="3" />
        <el-option label="已驳回" :value="5" />
      </el-select>

      <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
      <el-button :icon="Refresh" @click="handleReset">重置</el-button>
    </div>

    <div v-if="selectedRows.length" class="batch-bar">
      <span class="batch-count">已选 {{ selectedRows.length }} 项</span>
      <el-button size="small" v-permission="'question:edit'" @click="handleBatchStatus('on')">批量上架</el-button>
      <el-button size="small" v-permission="'question:edit'" @click="handleBatchStatus('off')">批量下架</el-button>
      <el-button size="small" type="danger" v-permission="'question:delete'" @click="handleBatchDelete">
        批量删除
      </el-button>
    </div>

    <el-table
      v-loading="loading"
      :data="rows"
      empty-text="暂无匹配的题目，试试调整筛选条件"
      @selection-change="handleSelectionChange"
    >
      <el-table-column type="selection" width="46" />

      <el-table-column prop="id" label="ID" width="70" align="center" />

      <el-table-column label="题目" min-width="260" show-overflow-tooltip>
        <template #default="{ row }">
          <a class="question-content" @click="openDetail(row)">{{ row.content }}</a>
        </template>
      </el-table-column>

      <el-table-column label="阶段" min-width="180" show-overflow-tooltip>
        <template #default="{ row }">{{ row.subjectName }} / {{ row.stageName }}</template>
      </el-table-column>

      <el-table-column label="题型" width="90" align="center">
        <template #default="{ row }">
          <el-tag :type="typeTagType(row.type)" size="small" effect="plain">{{ typeText(row.type) }}</el-tag>
        </template>
      </el-table-column>

      <el-table-column label="难度" width="80" align="center">
        <template #default="{ row }">{{ difficultyText(row.difficulty) }}</template>
      </el-table-column>

      <el-table-column label="状态" width="96" align="center">
        <template #default="{ row }">
          <el-tag :type="statusTagType(row.status)" size="small">{{ statusText(row.status) }}</el-tag>
        </template>
      </el-table-column>

      <el-table-column prop="createdAt" label="创建时间" width="170" />

      <el-table-column label="操作" width="230" fixed="right">
        <template #default="{ row }">
          <template v-if="row.status === 3">
            <el-button link type="success" v-permission="'question:audit'" @click="handleAuditPass(row)">
              通过
            </el-button>
            <el-button link type="warning" v-permission="'question:audit'" @click="openReject(row)">
              不通过
            </el-button>
          </template>
          <el-button
            v-if="row.status === 1"
            link
            type="warning"
            v-permission="'question:edit'"
            @click="handleToggleStatus(row, 'off')"
          >
            下架
          </el-button>
          <el-button
            v-if="row.status === 2"
            link
            type="success"
            v-permission="'question:edit'"
            @click="handleToggleStatus(row, 'on')"
          >
            上架
          </el-button>
          <el-button
            v-if="row.status === 5"
            link
            type="primary"
            v-permission="'question:edit'"
            @click="handleResubmit(row)"
          >
            重新提交
          </el-button>
          <el-button link type="primary" v-permission="'question:edit'" @click="openEdit(row)">编辑</el-button>
          <el-button link type="danger" v-permission="'question:delete'" @click="handleDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="pagination">
      <el-pagination
        v-model:current-page="query.page"
        v-model:page-size="query.pageSize"
        :total="total"
        :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next, jumper"
        @current-change="loadQuestions"
        @size-change="handleSizeChange"
      />
    </div>

    <!-- 新增/编辑 -->
    <el-dialog
      v-model="dialogVisible"
      :title="dialogMode === 'create' ? '新增题目' : '编辑题目'"
      width="760px"
      destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="90px">
        <el-form-item label="题干" prop="content">
          <el-input
            v-model="form.content"
            type="textarea"
            :rows="4"
            maxlength="10000"
            placeholder="请输入题干（支持多行）"
          />
        </el-form-item>

        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="阶段" prop="stageId">
              <el-select
                v-model="form.stageId"
                class="full-width"
                placeholder="请选择阶段"
                filterable
              >
                <el-option-group v-for="group in stageDict" :key="group.subjectId" :label="group.subjectName">
                  <el-option v-for="stage in group.stages" :key="stage.id" :label="stage.name" :value="stage.id" />
                </el-option-group>
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="题型">
              <el-select v-model="form.type" class="full-width" @change="handleTypeChange">
                <el-option label="单选" :value="1" />
                <el-option label="多选" :value="2" />
                <el-option label="判断" :value="3" />
                <el-option label="简答" :value="4" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="难度">
              <el-select v-model="form.difficulty" class="full-width">
                <el-option label="简单" :value="1" />
                <el-option label="中等" :value="2" />
                <el-option label="困难" :value="3" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>

        <el-form-item v-if="form.type === 1 || form.type === 2" label="选项管理" required>
          <div class="options-list">
            <div v-for="(option, index) in form.options" :key="index" class="option-row">
              <span class="option-key">{{ optionKey(index) }}</span>
              <el-radio
                v-if="form.type === 1"
                :model-value="form.singleCorrectIndex"
                :label="index"
                class="correct-mark"
                @update:model-value="form.singleCorrectIndex = index"
              >
                正确
              </el-radio>
              <el-checkbox v-else v-model="option.correct" class="correct-mark">正确</el-checkbox>
              <el-input v-model="option.text" maxlength="500" placeholder="选项内容" />
              <el-button link type="danger" :disabled="form.options.length <= 2" @click="removeOption(index)">
                删除
              </el-button>
            </div>
            <el-button size="small" :icon="Plus" :disabled="form.options.length >= 6" @click="addOption">
              添加选项
            </el-button>
            <div class="field-hint">2~6 个选项；单选题勾选 1 个正确项，多选题至少勾选 1 个正确项</div>
          </div>
        </el-form-item>

        <el-form-item v-if="form.type === 3" label="正确答案" required>
          <el-radio-group v-model="form.judgeAnswer">
            <el-radio label="正确">正确</el-radio>
            <el-radio label="错误">错误</el-radio>
          </el-radio-group>
        </el-form-item>

        <el-form-item v-if="form.type === 4" label="参考答案">
          <el-input
            v-model="form.shortAnswer"
            type="textarea"
            :rows="6"
            maxlength="10000"
            placeholder="简答题参考答案（可留空，支持多行）"
          />
        </el-form-item>

        <el-form-item label="标签">
          <el-input v-model="form.tags" maxlength="255" placeholder="选填，多个标签用逗号分隔" />
        </el-form-item>

        <el-form-item label="解析">
          <el-input v-model="form.analysis" type="textarea" :rows="3" maxlength="10000" placeholder="选填，题目解析" />
        </el-form-item>

        <el-form-item v-if="dialogMode === 'edit'" label="状态">
          <el-tag :type="statusTagType(editingStatus)" size="small">
            {{ statusText(editingStatus) }}
          </el-tag>
          <span class="field-hint">编辑不改变题目状态；已驳回的题目编辑后回到待审核</span>
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSave">保存</el-button>
      </template>
    </el-dialog>

    <!-- 详情 -->
    <el-dialog v-model="detailVisible" title="题目详情" width="820px" destroy-on-close>
      <div v-loading="detailLoading">
        <template v-if="detail">
          <el-descriptions :column="2" border>
            <el-descriptions-item label="阶段">{{ detail.subjectName }} / {{ detail.stageName }}</el-descriptions-item>
            <el-descriptions-item label="题型">
              <el-tag :type="typeTagType(detail.type)" size="small" effect="plain">{{ typeText(detail.type) }}</el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="难度">{{ difficultyText(detail.difficulty) }}</el-descriptions-item>
            <el-descriptions-item label="状态">
              <el-tag :type="statusTagType(detail.status)" size="small">{{ statusText(detail.status) }}</el-tag>
            </el-descriptions-item>
          </el-descriptions>

          <div v-if="detail.rejectReason" class="reject-alert">
            <el-alert type="error" :closable="false" show-icon :title="`驳回原因：${detail.rejectReason}`" />
          </div>

          <div class="detail-section">
            <div class="section-title">题干</div>
            <div class="content-block">{{ detail.content }}</div>
          </div>

          <div v-if="detail.options.length" class="detail-section">
            <div class="section-title">选项</div>
            <div v-for="option in detail.options" :key="option.optionKey" class="option-line">
              <el-tag v-if="option.isCorrect" type="success" size="small">正确</el-tag>
              <span class="option-key">{{ option.optionKey }}.</span>
              <span>{{ option.optionText }}</span>
            </div>
          </div>

          <div v-if="detail.answer" class="detail-section">
            <div class="section-title">{{ detail.type === 4 ? '参考答案' : '正确答案' }}</div>
            <div class="content-block pre-wrap">{{ detail.answer }}</div>
          </div>

          <div v-if="detail.tags" class="detail-section">
            <div class="section-title">标签</div>
            <div class="tag-row">
              <el-tag v-for="tag in detail.tags.split(',')" :key="tag" size="small" effect="plain">{{ tag }}</el-tag>
            </div>
          </div>

          <div v-if="detail.analysis" class="detail-section">
            <div class="section-title">解析</div>
            <div class="content-block pre-wrap">{{ detail.analysis }}</div>
          </div>

          <div class="detail-section">
            <div class="section-title">答题统计</div>
            <div class="practice-stats">
              <div class="practice-stat">
                <div class="practice-value">{{ detail.doneCount }}</div>
                <div class="practice-label">答题次数</div>
              </div>
              <div class="practice-stat">
                <div class="practice-value">{{ detail.correctCount }}</div>
                <div class="practice-label">正确次数</div>
              </div>
              <div class="practice-stat">
                <div class="practice-value">{{ detail.accuracyRate }}%</div>
                <div class="practice-label">正确率</div>
              </div>
            </div>
          </div>
        </template>
      </div>

      <template #footer>
        <template v-if="detail">
          <el-button v-if="detail.status === 3" type="success" v-permission="'question:audit'" @click="handleAuditPass(detail)">
            审核通过
          </el-button>
          <el-button v-if="detail.status === 3" type="warning" v-permission="'question:audit'" @click="openReject(detail)">
            审核不通过
          </el-button>
          <el-button v-if="detail.status === 1" type="warning" v-permission="'question:edit'" @click="handleToggleStatus(detail, 'off')">
            下架
          </el-button>
          <el-button v-if="detail.status === 2" type="success" v-permission="'question:edit'" @click="handleToggleStatus(detail, 'on')">
            上架
          </el-button>
          <el-button v-if="detail.status === 5" type="primary" v-permission="'question:edit'" @click="handleResubmit(detail)">
            重新提交
          </el-button>
          <el-button v-permission="'question:edit'" @click="editFromDetail">编辑</el-button>
          <el-button type="danger" v-permission="'question:delete'" @click="handleDelete(detail)">删除</el-button>
        </template>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>

    <!-- 审核不通过 -->
    <el-dialog v-model="rejectVisible" title="审核不通过" width="480px" destroy-on-close>
      <el-form label-width="90px">
        <el-form-item label="驳回原因" required>
          <el-input
            v-model="rejectReason"
            type="textarea"
            :rows="4"
            maxlength="255"
            placeholder="请填写驳回原因（1~255 字，将展示给修改人）"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="rejectVisible = false">取消</el-button>
        <el-button type="danger" :loading="rejectSubmitting" @click="handleRejectSubmit">确认驳回</el-button>
      </template>
    </el-dialog>

    <!-- 导入 -->
    <el-dialog v-model="importVisible" title="批量导入题目" width="980px" destroy-on-close>
      <div class="import-dialog">
        <div v-if="!preview" class="upload-area" v-loading="importUploading">
          <el-upload
            ref="uploadRef"
            drag
            :show-file-list="false"
            :http-request="uploadForPreview"
            :before-upload="beforeImportUpload"
            accept=".xlsx,.xls"
            :disabled="importUploading"
          >
            <el-icon :size="36" class="upload-icon"><Upload /></el-icon>
            <div class="upload-text">拖拽 Excel 文件到此处，或 <em>点击选择</em></div>
            <div class="upload-hint">
              支持 .xlsx/.xls，≤5MB，单次 ≤500 行，单张工作表混排四种题型；14 列表头：学科、阶段、题干、题型、难度、选项A~F、正确答案、解析、标签；必需列：学科、阶段、题干、题型、难度
            </div>
          </el-upload>
          <div class="upload-actions">
            <el-button :icon="Download" :loading="templateDownloading" @click="handleTemplateDownload">
              下载导入模板
            </el-button>
            <span v-if="importFileName" class="file-name">{{ importFileName }}</span>
          </div>
        </div>

        <div v-if="importErrors.length" class="import-errors">
          <el-alert
            type="error"
            :closable="false"
            show-icon
            :title="`文件校验未通过，共 ${importErrors.length} 处错误，请修正后重新上传`"
          />
          <el-table :data="importErrors" height="280" class="error-table">
            <el-table-column prop="row" label="行号" width="80" />
            <el-table-column prop="field" label="字段" width="140" />
            <el-table-column prop="reason" label="原因" />
          </el-table>
          <el-button size="small" @click="resetImportPreview">重新选择文件</el-button>
        </div>

        <template v-if="preview">
          <div class="preview-head">
            <div>
              <div class="preview-file">{{ preview.fileName }}</div>
              <div class="preview-stats">
                <span>共 {{ preview.totalRows }} 道题</span>
                <el-tag type="success" size="small">有效 {{ preview.validCount }}</el-tag>
                <el-tag type="warning" size="small">警告 {{ preview.warningCount }}</el-tag>
              </div>
            </div>
            <el-button size="small" @click="resetImportPreview">重新上传</el-button>
          </div>

          <el-alert
            v-if="preview.warningCount > 0"
            type="warning"
            :closable="false"
            show-icon
            title="警告行将照常导入（如判断/简答行填写了选项列会被忽略）"
            class="route-alert"
          />

          <el-table
            v-if="preview.warnings.length"
            :data="preview.warnings"
            height="320"
            class="preview-table"
          >
            <el-table-column prop="row" label="行号" width="80" />
            <el-table-column prop="reason" label="警告说明" />
          </el-table>
          <el-empty v-else description="无警告，所有行校验通过" :image-size="80" />

          <div v-if="preview.truncated" class="truncated-hint">
            仅展示前 200 条警告，其余警告行同样会按文件内容导入。
          </div>
        </template>
      </div>

      <template #footer>
        <el-button @click="importVisible = false">取消</el-button>
        <el-button
          type="primary"
          :disabled="!preview"
          :loading="importConfirming"
          @click="handleConfirmImport"
        >
          确认导入
        </el-button>
      </template>
    </el-dialog>
  </PageContainer>
</template>

<style scoped lang="scss">
.stat-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(170px, 1fr));
  gap: 16px;
  margin-bottom: 20px;
}

.stat-card {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 18px 20px;
  border-radius: var(--radius-lg);
  background: #fff;
  border: 1px solid var(--border-light);
  box-shadow: var(--shadow-sm);
}

.stat-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  flex: none;
  width: 46px;
  height: 46px;
  border-radius: 14px;
  font-size: 22px;

  &.blue {
    background: #ecf5ff;
  }

  &.green {
    background: #f0f9eb;
  }

  &.orange {
    background: #fdf6ec;
  }

  &.purple {
    background: #f4ecff;
  }
}

.stat-value {
  font-size: 24px;
  font-weight: 700;
  line-height: 1.2;
}

.stat-label {
  color: var(--text-secondary);
  font-size: 13px;
}

.filter-bar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 12px;
  margin-bottom: 16px;
}

.filter-input {
  width: 240px;
}

.filter-select {
  width: 130px;
}

.filter-select-wide {
  width: 220px;
}

.batch-bar {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 12px;
  padding: 10px 14px;
  border-radius: var(--radius-md);
  background: #ecf5ff;
  border: 1px solid #d9ecff;
}

.batch-count {
  color: var(--primary-color);
  font-weight: 600;
  font-size: 13px;
}

.question-content {
  color: var(--text-primary);
  font-weight: 500;
  cursor: pointer;

  &:hover {
    color: var(--primary-color);
  }
}

.pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.full-width {
  width: 100%;
}

.field-hint {
  margin-top: 4px;
  color: var(--text-secondary);
  font-size: 12px;
  line-height: 1.6;
}

.options-list {
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.option-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.option-key {
  flex: none;
  width: 22px;
  font-weight: 600;
  color: var(--text-secondary);
}

.correct-mark {
  flex: none;
  margin-right: 4px;
}

.reject-alert {
  margin-top: 12px;
}

.detail-section {
  margin-top: 16px;
}

.section-title {
  margin-bottom: 8px;
  font-weight: 600;
  font-size: 14px;
}

.content-block {
  padding: 12px 14px;
  border-radius: var(--radius-md);
  background: #f7f8fa;
  line-height: 1.8;
  white-space: pre-wrap;
  word-break: break-word;
}

.option-line {
  display: flex;
  align-items: baseline;
  gap: 8px;
  padding: 6px 0;
  line-height: 1.7;
}

.tag-row {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.practice-stats {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}

.practice-stat {
  padding: 14px;
  border-radius: var(--radius-md);
  background: #f7f8fa;
  text-align: center;
}

.practice-value {
  font-size: 22px;
  font-weight: 700;
}

.practice-label {
  margin-top: 2px;
  color: var(--text-secondary);
  font-size: 12px;
}

.upload-area {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.upload-icon {
  color: #a8b0c4;
  margin-bottom: 8px;
}

.upload-text {
  color: var(--text-regular);
  font-size: 14px;

  em {
    color: var(--primary-color);
    font-style: normal;
  }
}

.upload-hint {
  margin-top: 6px;
  color: var(--text-secondary);
  font-size: 12px;
  line-height: 1.8;
}

.upload-actions {
  display: flex;
  align-items: center;
  gap: 12px;
}

.file-name {
  color: var(--text-secondary);
  font-size: 13px;
}

.import-errors {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.error-table {
  margin-top: 4px;
}

.preview-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  margin-bottom: 12px;
}

.preview-file {
  margin-bottom: 6px;
  font-weight: 600;
}

.preview-stats {
  display: flex;
  align-items: center;
  gap: 10px;
  color: var(--text-secondary);
  font-size: 13px;
}

.route-alert {
  margin-bottom: 12px;
}

.preview-table {
  margin-top: 4px;
}

.truncated-hint {
  margin-top: 8px;
  color: var(--text-secondary);
  font-size: 12px;
}
</style>
