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
  confirmInterviewImport,
  createInterviewQuestion,
  deleteInterviewQuestion,
  downloadInterviewTemplate,
  fetchInterviewQuestion,
  fetchInterviewQuestions,
  previewInterviewImport,
  updateInterviewQuestion
} from '@/api/interviews'
import { fetchSubjects } from '@/api/subjects'
import type { FileErrorItem } from '@/types/api'
import type {
  InterviewImportPreview,
  InterviewQuestionDetail,
  InterviewQuestionItem,
  InterviewQuestionPayload,
  SubjectOption
} from '@/types/content'

const loading = ref(false)
const rows = ref<InterviewQuestionItem[]>([])
const total = ref(0)
const subjectOptions = ref<SubjectOption[]>([])

const query = reactive({
  keyword: '',
  subjectId: undefined as number | undefined,
  topic: '',
  difficulty: undefined as number | undefined,
  unclassified: false,
  page: 1,
  pageSize: 10
})

// ---------- 录入/编辑弹窗 ----------
const dialogVisible = ref(false)
const dialogMode = ref<'create' | 'edit'>('create')
const editingId = ref<number | null>(null)
const saving = ref(false)
const formRef = ref<FormInstance>()
const form = reactive({
  subjectId: undefined as number | undefined,
  content: '',
  referenceAnswer: '',
  topic: '',
  difficulty: 2,
  tags: ''
})

const formRules: FormRules = {
  subjectId: [{ required: true, message: '请选择所属学科', trigger: 'change' }],
  content: [{ required: true, message: '请输入题干', trigger: 'blur' }]
}

// ---------- 详情弹窗 ----------
const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<InterviewQuestionDetail | null>(null)

// ---------- 导入弹窗 ----------
const importVisible = ref(false)
const importUploading = ref(false)
const importConfirming = ref(false)
const templateDownloading = ref(false)
const importFileName = ref('')
const preview = ref<InterviewImportPreview | null>(null)
const importErrors = ref<FileErrorItem[]>([])
const uploadRef = ref<UploadInstance>()

let searchTimer: ReturnType<typeof setTimeout> | undefined

const dialogTitle = computed(() => (dialogMode.value === 'create' ? '录入题目' : '编辑题目'))

function difficultyText(difficulty: number) {
  return { 1: '简单', 2: '中等', 3: '困难' }[difficulty] ?? '未知'
}

function difficultyTagType(difficulty: number) {
  return { 1: 'success', 2: 'primary', 3: 'danger' }[difficulty] ?? 'info'
}

function sourceText(row: { sourceType: number; sourceDocName: string | null; sourceSeq: number | null }) {
  if (row.sourceType === 2) {
    return '✍️ 手工录入'
  }
  if (row.sourceType === 3 && row.sourceDocName) {
    return `📄 ${row.sourceDocName} · 第 ${row.sourceSeq ?? '-'} 行`
  }
  return '知识库解析（历史）'
}

function formatFileSize(size: number) {
  if (size >= 1024 * 1024) {
    return `${(size / 1024 / 1024).toFixed(1)}MB`
  }
  return `${Math.max(1, Math.round(size / 1024))}KB`
}

// ---------- 列表 ----------
async function loadQuestions() {
  loading.value = true
  try {
    const result = await fetchInterviewQuestions({
      keyword: query.keyword.trim() || undefined,
      subjectId: query.subjectId,
      topic: query.topic.trim() || undefined,
      difficulty: query.difficulty,
      unclassified: query.unclassified || undefined,
      page: query.page,
      pageSize: query.pageSize
    })
    rows.value = result.list
    total.value = result.total
  } catch {
    // 错误提示由请求拦截器统一展示
  } finally {
    loading.value = false
  }
}

async function loadSubjects() {
  try {
    subjectOptions.value = (await fetchSubjects()).map((subject) => ({
      id: subject.id,
      name: subject.name
    }))
  } catch {
    // 错误提示由请求拦截器统一展示
  }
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
  query.subjectId = undefined
  query.topic = ''
  query.difficulty = undefined
  query.unclassified = false
  query.page = 1
  loadQuestions()
}

function handleSizeChange() {
  query.page = 1
  loadQuestions()
}

/** 主题筛选与「只看未分类」互斥（A-I01）。 */
function handleTopicInput() {
  if (query.topic.trim()) {
    query.unclassified = false
  }
}

function handleUnclassifiedChange(value: boolean | string | number) {
  if (value) {
    query.topic = ''
  }
}

// ---------- 录入/编辑 ----------
function openCreate() {
  dialogMode.value = 'create'
  editingId.value = null
  form.subjectId = undefined
  form.content = ''
  form.referenceAnswer = ''
  form.topic = ''
  form.difficulty = 2
  form.tags = ''
  dialogVisible.value = true
}

async function openEdit(row: InterviewQuestionItem) {
  try {
    const data = await fetchInterviewQuestion(row.id)
    dialogMode.value = 'edit'
    editingId.value = row.id
    // 全量覆盖语义（D4-19）：必须回填全部字段，未填即清空
    form.subjectId = data.subjectId
    form.content = data.content
    form.referenceAnswer = data.referenceAnswer ?? ''
    form.topic = data.topic ?? ''
    form.difficulty = data.difficulty
    form.tags = data.tags ?? ''
    dialogVisible.value = true
  } catch {
    // 错误提示由请求拦截器统一展示
  }
}

async function handleSave() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) {
    return
  }
  const payload: InterviewQuestionPayload = {
    subjectId: form.subjectId as number,
    content: form.content.trim(),
    referenceAnswer: form.referenceAnswer.trim() || null,
    topic: form.topic.trim() || null,
    difficulty: form.difficulty,
    tags: form.tags.trim() || null
  }

  saving.value = true
  try {
    if (dialogMode.value === 'create') {
      await createInterviewQuestion(payload)
      ElMessage.success('题目已录入')
    } else if (editingId.value != null) {
      await updateInterviewQuestion(editingId.value, payload)
      ElMessage.success('题目已更新')
    }
    dialogVisible.value = false
    await loadQuestions()
  } catch {
    // 错误提示由请求拦截器统一展示
  } finally {
    saving.value = false
  }
}

async function handleDelete(row: InterviewQuestionItem) {
  const risk =
    row.sourceType === 3
      ? '该题由 Excel 导入，系统不留存源文件，删除后只能重新整理导入。'
      : '该题为手工录入，无源文档，删除后不可恢复。'
  try {
    await ElMessageBox.confirm(`确定要删除该面试题吗？${risk}`, '删除面试题', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  try {
    await deleteInterviewQuestion(row.id)
    ElMessage.success('题目已删除')
    detailVisible.value = false
    await loadQuestions()
  } catch {
    // 错误提示由请求拦截器统一展示
  }
}

// ---------- 详情 ----------
async function openDetail(row: InterviewQuestionItem) {
  detailLoading.value = true
  detailVisible.value = true
  try {
    detail.value = await fetchInterviewQuestion(row.id)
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
  openEdit({ id: detail.value.id } as InterviewQuestionItem)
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
    const result = await previewInterviewImport(options.file)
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
    await downloadInterviewTemplate()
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
    const result = await confirmInterviewImport(preview.value.previewToken)
    ElMessage.success(`导入完成：共 ${result.totalCount} 道题`)
    importVisible.value = false
    resetImportPreview()
    await loadQuestions()
  } catch {
    // 错误提示由请求拦截器统一展示
  } finally {
    importConfirming.value = false
  }
}

onMounted(() => {
  loadQuestions()
  loadSubjects()
})

onBeforeUnmount(() => {
  if (searchTimer) {
    clearTimeout(searchTimer)
  }
})
</script>

<template>
  <PageContainer title="面试题库管理" description="维护 AI 面试题库、主题与难度分布">
    <template #actions>
      <el-button :icon="Upload" v-permission="'interviewbank:edit'" @click="openImport">手动导入</el-button>
      <el-button type="primary" :icon="Plus" v-permission="'interviewbank:edit'" @click="openCreate">
        录入题目
      </el-button>
    </template>

    <div class="filter-bar">
      <el-input
        v-model="query.keyword"
        class="filter-input"
        placeholder="搜索题干..."
        clearable
        @input="handleKeywordInput"
        @keyup.enter="handleSearch"
        @clear="handleSearch"
      >
        <template #prefix><el-icon><Search /></el-icon></template>
      </el-input>

      <el-select
        v-model="query.subjectId"
        class="filter-select-wide"
        placeholder="全部学科"
        clearable
        filterable
        @change="handleSearch"
        @clear="query.subjectId = undefined"
      >
        <el-option v-for="subject in subjectOptions" :key="subject.id" :label="subject.name" :value="subject.id" />
      </el-select>

      <el-input
        v-model="query.topic"
        class="filter-input"
        placeholder="主题关键词..."
        clearable
        :disabled="query.unclassified"
        @input="handleTopicInput"
        @keyup.enter="handleSearch"
        @clear="handleSearch"
      />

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

      <el-checkbox
        v-model="query.unclassified"
        class="unclassified-check"
        @change="handleUnclassifiedChange"
      >
        只看未分类
      </el-checkbox>

      <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
      <el-button :icon="Refresh" @click="handleReset">重置</el-button>
    </div>

    <el-table v-loading="loading" :data="rows" :empty-text="query.unclassified ? '没有未分类的题目 —— 题库里的题都标好主题了' : '没有符合条件的题目'">
      <el-table-column prop="id" label="ID" width="70" align="center" />

      <el-table-column label="题目" min-width="280" show-overflow-tooltip>
        <template #default="{ row }">
          <a class="question-content" @click="openDetail(row)">
            <span class="source-mark">{{ row.sourceType === 3 ? '📄' : '✍️' }}</span>
            {{ row.content }}
          </a>
        </template>
      </el-table-column>

      <el-table-column label="来源" min-width="200" show-overflow-tooltip>
        <template #default="{ row }">
          <span class="source-text">{{ sourceText(row) }}</span>
        </template>
      </el-table-column>

      <el-table-column label="难度" width="90" align="center">
        <template #default="{ row }">
          <el-tag :type="difficultyTagType(row.difficulty)" size="small" effect="plain">
            {{ difficultyText(row.difficulty) }}
          </el-tag>
        </template>
      </el-table-column>

      <el-table-column label="主题" min-width="150" show-overflow-tooltip>
        <template #default="{ row }">
          <el-tag v-if="row.topic" size="small" effect="plain">{{ row.topic }}</el-tag>
          <el-tag v-else size="small" type="info" effect="plain">未分类</el-tag>
        </template>
      </el-table-column>

      <el-table-column label="操作" width="160" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" v-permission="'interviewbank:view'" @click="openDetail(row)">
            详情
          </el-button>
          <el-button link type="primary" v-permission="'interviewbank:edit'" @click="openEdit(row)">
            编辑
          </el-button>
          <el-button link type="danger" v-permission="'interviewbank:delete'" @click="handleDelete(row)">
            删除
          </el-button>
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

    <!-- 录入/编辑 -->
    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="720px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="90px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="所属学科" prop="subjectId">
              <el-select v-model="form.subjectId" class="full-width" placeholder="请选择所属学科" filterable>
                <el-option
                  v-for="subject in subjectOptions"
                  :key="subject.id"
                  :label="subject.name"
                  :value="subject.id"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="难度">
              <el-select v-model="form.difficulty" class="full-width">
                <el-option label="简单" :value="1" />
                <el-option label="中等" :value="2" />
                <el-option label="困难" :value="3" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>

        <el-form-item label="题干" prop="content">
          <el-input
            v-model="form.content"
            type="textarea"
            :rows="4"
            maxlength="2000"
            placeholder="请输入题干（支持多行）"
          />
        </el-form-item>

        <el-form-item label="参考答案">
          <el-input
            v-model="form.referenceAnswer"
            type="textarea"
            :rows="8"
            maxlength="20000"
            placeholder="参考答案（可留空，支持多行，原样保存）"
          />
        </el-form-item>

        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="主题">
              <el-input v-model="form.topic" maxlength="50" placeholder="选填，留空=未分类" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="标签">
              <el-input v-model="form.tags" maxlength="255" placeholder="选填，多个标签用逗号分隔" />
            </el-form-item>
          </el-col>
        </el-row>

        <el-form-item v-if="dialogMode === 'edit'" label="编辑说明">
          <div class="field-hint">
            编辑为全量覆盖：未填字段将被清空（参考答案请保留原文）；来源（手工录入 / Excel 文件与行号）不会改变。
          </div>
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSave">保存</el-button>
      </template>
    </el-dialog>

    <!-- 详情 -->
    <el-dialog v-model="detailVisible" title="面试题详情" width="760px" destroy-on-close>
      <div v-loading="detailLoading">
        <template v-if="detail">
          <el-descriptions :column="2" border>
            <el-descriptions-item label="所属学科">{{ detail.subjectName }}</el-descriptions-item>
            <el-descriptions-item label="难度">
              <el-tag :type="difficultyTagType(detail.difficulty)" size="small" effect="plain">
                {{ difficultyText(detail.difficulty) }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="主题">
              <el-tag v-if="detail.topic" size="small" effect="plain">{{ detail.topic }}</el-tag>
              <el-tag v-else size="small" type="info" effect="plain">未分类</el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="来源">{{ sourceText(detail) }}</el-descriptions-item>
          </el-descriptions>

          <div class="detail-section">
            <div class="section-title">题干</div>
            <div class="content-block">{{ detail.content }}</div>
          </div>

          <div class="detail-section">
            <div class="section-title">参考答案</div>
            <div v-if="detail.referenceAnswer" class="content-block pre-wrap">{{ detail.referenceAnswer }}</div>
            <div v-else class="content-block empty-text">未填写参考答案</div>
          </div>

          <div v-if="detail.tags" class="detail-section">
            <div class="section-title">标签</div>
            <div class="tag-row">
              <el-tag v-for="tag in detail.tags.split(',')" :key="tag" size="small" effect="plain">{{ tag }}</el-tag>
            </div>
          </div>
        </template>
      </div>

      <template #footer>
        <template v-if="detail">
          <el-button v-permission="'interviewbank:edit'" @click="editFromDetail">编辑</el-button>
          <el-button type="danger" v-permission="'interviewbank:delete'" @click="handleDelete(detail)">
            删除
          </el-button>
        </template>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>

    <!-- 导入 -->
    <el-dialog v-model="importVisible" title="手动导入面试题" width="980px" destroy-on-close>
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
              支持 .xlsx/.xls，≤5MB，单次 ≤500 行，仅读第一张工作表；6 列表头：所属学科、题干、难度、主题、标签、参考答案（所属学科、题干必填）；所属学科一律以文件列为准，可跨学科混排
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
              <div class="preview-file">{{ preview.fileName }}（{{ formatFileSize(preview.fileSize) }}）</div>
              <div class="preview-stats">
                <span>共 {{ preview.totalCount }} 道题</span>
                <el-tag
                  v-for="summary in preview.subjectSummary"
                  :key="summary.subjectId"
                  size="small"
                  effect="plain"
                >
                  {{ summary.subjectName }} × {{ summary.count }}
                </el-tag>
                <el-tag v-if="preview.warningCount" type="warning" size="small">
                  警告 {{ preview.warningCount }}
                </el-tag>
              </div>
            </div>
            <el-button size="small" @click="resetImportPreview">重新上传</el-button>
          </div>

          <el-table
            v-if="preview.warnings.length"
            :data="preview.warnings"
            height="150"
            class="preview-table"
          >
            <el-table-column prop="row" label="行号" width="80" />
            <el-table-column prop="reason" label="警告说明（警告行照常导入）" />
          </el-table>

          <el-table :data="preview.rows" height="300" class="preview-table">
            <el-table-column prop="row" label="行号" width="70" />
            <el-table-column prop="subjectName" label="所属学科" min-width="150" />
            <el-table-column prop="content" label="题干" min-width="240" show-overflow-tooltip />
            <el-table-column label="难度" width="80" align="center">
              <template #default="{ row }">{{ difficultyText(row.difficulty) }}</template>
            </el-table-column>
            <el-table-column label="主题" min-width="120">
              <template #default="{ row }">{{ row.topic || '未分类' }}</template>
            </el-table-column>
            <el-table-column prop="tags" label="标签" min-width="140" show-overflow-tooltip />
          </el-table>
          <div v-if="preview.truncated" class="truncated-hint">
            仅展示前 200 行明细，其余行同样会按文件内容导入。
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
.filter-bar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 12px;
  margin-bottom: 16px;
}

.filter-input {
  width: 220px;
}

.filter-select {
  width: 130px;
}

.filter-select-wide {
  width: 200px;
}

.unclassified-check {
  margin-right: 4px;
}

.question-content {
  color: var(--text-primary);
  font-weight: 500;
  cursor: pointer;

  &:hover {
    color: var(--primary-color);
  }
}

.source-mark {
  margin-right: 4px;
}

.source-text {
  color: var(--text-secondary);
  font-size: 12px;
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
  color: var(--text-secondary);
  font-size: 12px;
  line-height: 1.6;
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

.empty-text {
  color: var(--text-secondary);
}

.tag-row {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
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
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  color: var(--text-secondary);
  font-size: 13px;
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
