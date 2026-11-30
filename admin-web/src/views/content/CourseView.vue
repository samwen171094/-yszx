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
  confirmCourseImport,
  createCourse,
  deleteCourse,
  downloadCourseTemplate,
  fetchCourseStats,
  fetchCourses,
  previewCourseImport,
  updateCourse
} from '@/api/courses'
import type { FileErrorItem } from '@/types/api'
import type { CourseImportPreview, CourseItem, CourseStats } from '@/types/content'

const OTHER_SUBJECT_ID = 0

const loading = ref(false)
const rows = ref<CourseItem[]>([])
const total = ref(0)
const stats = ref<CourseStats>({
  totalCourses: 0,
  totalHours: 0,
  relatedSubjectCount: 0,
  subjects: []
})

const query = reactive({
  keyword: '',
  subjectId: undefined as number | undefined,
  source: undefined as number | undefined,
  page: 1,
  pageSize: 10
})

const dialogVisible = ref(false)
const dialogMode = ref<'create' | 'edit'>('create')
const editingCourse = ref<CourseItem | null>(null)
const saving = ref(false)
const formRef = ref<FormInstance>()
const form = reactive({
  name: '',
  bvid: '',
  coverUrl: '',
  link: '',
  source: 1,
  hours: 0,
  minutes: 0,
  subjectIds: [] as number[]
})

const coverErrors = ref<Set<number>>(new Set())

const importVisible = ref(false)
const importUploading = ref(false)
const importConfirming = ref(false)
const templateDownloading = ref(false)
const importFileName = ref('')
const preview = ref<CourseImportPreview | null>(null)
const importErrors = ref<FileErrorItem[]>([])
const uploadRef = ref<UploadInstance>()

let searchTimer: ReturnType<typeof setTimeout> | undefined

const subjectOptions = computed(() => [
  ...stats.value.subjects.map((subject) => ({ id: subject.id, name: subject.name })),
  { id: OTHER_SUBJECT_ID, name: '其他学科' }
])

const dialogTitle = computed(() => (dialogMode.value === 'create' ? '新增课程' : '编辑课程'))

const formRules: FormRules = {
  name: [
    { required: true, message: '请输入课程名称', trigger: 'blur' },
    { max: 100, message: '课程名称不能超过 100 位', trigger: 'blur' }
  ],
  bvid: [{ max: 20, message: 'BV号不能超过 20 位', trigger: 'blur' }],
  subjectIds: [
    {
      validator: (_rule, value: number[], callback) => {
        if (!value || value.length === 0) {
          callback(new Error('请选择所属学科'))
          return
        }
        callback()
      },
      trigger: 'change'
    }
  ]
}

const statCards = computed(() => [
  { label: '课程总数', value: String(stats.value.totalCourses), icon: '🎬', tone: 'blue' },
  {
    label: '总时长',
    value: `${Number(stats.value.totalHours || 0).toFixed(1)}h`,
    icon: '⏱️',
    tone: 'green'
  },
  {
    label: '关联学科',
    value: `${stats.value.relatedSubjectCount} 个`,
    icon: '📂',
    tone: 'orange'
  }
])

async function loadStats() {
  try {
    stats.value = await fetchCourseStats()
  } catch {
    // 错误提示由请求拦截器统一展示
  }
}

async function loadCourses() {
  loading.value = true
  coverErrors.value = new Set()
  try {
    const result = await fetchCourses({
      keyword: query.keyword.trim() || undefined,
      subjectId: typeof query.subjectId === 'number' ? query.subjectId : undefined,
      source: typeof query.source === 'number' ? query.source : undefined,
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

async function refreshAll() {
  await Promise.all([loadStats(), loadCourses()])
}

function handleSearch() {
  query.page = 1
  loadCourses()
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
  query.source = undefined
  query.page = 1
  loadCourses()
}

function handleSizeChange() {
  query.page = 1
  loadCourses()
}

function formatDuration(minutes: number) {
  const hours = Math.floor(minutes / 60)
  const rest = minutes % 60
  return `${hours}h ${rest}min`
}

function sourceText(source: number) {
  return source === 1 ? 'B站' : '其他'
}

function subjectText(subjectNames: string[]) {
  return subjectNames.length ? subjectNames.join('、') : '其他学科'
}

/** B 站封面常以 http 提供，页面若为 https 会触发混合内容拦截。 */
function normalizeCoverUrl(url: string | null) {
  if (!url) {
    return ''
  }
  return url.replace(/^http:\/\/(i\d+\.hdslb\.com\/)/i, 'https://$1')
}

function handleCoverError(courseId: number) {
  const next = new Set(coverErrors.value)
  next.add(courseId)
  coverErrors.value = next
}

function openCreate() {
  dialogMode.value = 'create'
  editingCourse.value = null
  form.name = ''
  form.bvid = ''
  form.coverUrl = ''
  form.link = ''
  form.source = 1
  form.hours = 0
  form.minutes = 0
  form.subjectIds = []
  dialogVisible.value = true
}

function openEdit(course: CourseItem) {
  dialogMode.value = 'edit'
  editingCourse.value = course
  form.name = course.name
  form.bvid = course.bvid ?? ''
  form.coverUrl = course.coverUrl ?? ''
  form.link = course.link ?? ''
  form.source = course.source
  form.hours = Math.floor(course.durationMinutes / 60)
  form.minutes = course.durationMinutes % 60
  form.subjectIds = course.subjectIds.length ? [...course.subjectIds] : [OTHER_SUBJECT_ID]
  dialogVisible.value = true
}

function handleSubjectsChange(value: number[]) {
  if (value.length > 1 && value.includes(OTHER_SUBJECT_ID)) {
    const last = value[value.length - 1]
    form.subjectIds = last === OTHER_SUBJECT_ID ? [OTHER_SUBJECT_ID] : value.filter((id) => id !== OTHER_SUBJECT_ID)
  }
}

async function handleSave() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) {
    return
  }
  const durationMinutes = form.hours * 60 + form.minutes
  if (durationMinutes <= 0) {
    ElMessage.warning('课程时长必须大于 0 分钟')
    return
  }

  const selected = form.subjectIds
  const isOther = selected.length === 1 && selected[0] === OTHER_SUBJECT_ID
  const subjectId = isOther ? null : selected[0]
  const subjectIds = isOther ? [] : selected.slice(1)

  const payload = {
    name: form.name.trim(),
    bvid: form.bvid.trim() || null,
    coverUrl: form.coverUrl.trim() || null,
    link: form.link.trim() || null,
    source: form.source,
    durationMinutes,
    subjectId,
    subjectIds
  }

  saving.value = true
  try {
    if (dialogMode.value === 'create') {
      await createCourse(payload)
      ElMessage.success('课程创建成功')
    } else if (editingCourse.value) {
      await updateCourse(editingCourse.value.id, payload)
      ElMessage.success('课程已更新')
    }
    dialogVisible.value = false
    await refreshAll()
  } catch {
    // 错误提示由请求拦截器统一展示
  } finally {
    saving.value = false
  }
}

async function handleDelete(course: CourseItem) {
  try {
    await ElMessageBox.confirm(`确定要删除课程「${course.name}」吗？`, '删除课程', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  try {
    await deleteCourse(course.id)
    ElMessage.success('课程已删除')
    await refreshAll()
  } catch {
    // 错误提示由请求拦截器统一展示
  }
}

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
    const result = await previewCourseImport(options.file)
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
    await downloadCourseTemplate()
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
    const result = await confirmCourseImport(preview.value.token)
    ElMessage.success(`导入完成：新增 ${result.createCount} 门，更新 ${result.updateCount} 门`)
    importVisible.value = false
    resetImportPreview()
    await refreshAll()
  } catch {
    // 错误提示由请求拦截器统一展示
  } finally {
    importConfirming.value = false
  }
}

function previewStatusType(status: string) {
  if (status === '新增') {
    return 'success'
  }
  if (status === '覆盖更新') {
    return 'primary'
  }
  return 'warning'
}

onMounted(refreshAll)

onBeforeUnmount(() => {
  if (searchTimer) {
    clearTimeout(searchTimer)
  }
})
</script>

<template>
  <PageContainer title="B站课程库" description="维护 B 站课程、所属学科与批量导入">
    <template #actions>
      <el-button :icon="Upload" v-permission="'course:add'" @click="openImport">批量导入</el-button>
      <el-button type="primary" :icon="Plus" v-permission="'course:add'" @click="openCreate">
        新增课程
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
        placeholder="搜索课程标题..."
        clearable
        @input="handleKeywordInput"
        @keyup.enter="handleSearch"
        @clear="handleSearch"
      >
        <template #prefix><el-icon><Search /></el-icon></template>
      </el-input>

      <el-select
        v-model="query.subjectId"
        class="filter-select"
        placeholder="全部学科"
        clearable
        @change="handleSearch"
        @clear="query.subjectId = undefined"
      >
        <el-option
          v-for="subject in subjectOptions"
          :key="subject.id"
          :label="subject.name"
          :value="subject.id"
        />
      </el-select>

      <el-select
        v-model="query.source"
        class="filter-select"
        placeholder="全部来源"
        clearable
        @change="handleSearch"
        @clear="query.source = undefined"
      >
        <el-option label="B站" :value="1" />
        <el-option label="其他" :value="2" />
      </el-select>

      <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
      <el-button :icon="Refresh" @click="handleReset">重置</el-button>
    </div>

    <el-table v-loading="loading" :data="rows" empty-text="暂无匹配的课程，试试调整筛选条件">
      <el-table-column label="序号" width="60" align="center">
        <template #default="{ $index }">
          {{ (query.page - 1) * query.pageSize + $index + 1 }}
        </template>
      </el-table-column>

      <el-table-column label="封面" width="112" align="center">
        <template #default="{ row }">
          <img
            v-if="row.coverUrl && !coverErrors.has(row.id)"
            :src="normalizeCoverUrl(row.coverUrl)"
            class="course-thumb"
            alt="课程封面"
            loading="lazy"
            referrerpolicy="no-referrer"
            @error="handleCoverError(row.id)"
          />
          <div v-else class="cover-placeholder">无封面</div>
        </template>
      </el-table-column>

      <el-table-column label="课程名称" min-width="200" show-overflow-tooltip>
        <template #default="{ row }">
          <a v-if="row.link" :href="row.link" target="_blank" rel="noopener noreferrer" class="course-name">
            {{ row.name }}
          </a>
          <span v-else class="course-name">{{ row.name }}</span>
        </template>
      </el-table-column>

      <el-table-column label="BV号" width="150" show-overflow-tooltip>
        <template #default="{ row }">{{ row.bvid || '-' }}</template>
      </el-table-column>

      <el-table-column label="时长" width="100">
        <template #default="{ row }">{{ formatDuration(row.durationMinutes) }}</template>
      </el-table-column>

      <el-table-column label="学科" min-width="180">
        <template #default="{ row }">
          <div class="subject-tags">
            <template v-if="row.subjectNames.length">
              <el-tag v-for="name in row.subjectNames" :key="name" size="small" effect="plain">
                {{ name }}
              </el-tag>
            </template>
            <el-tag v-else size="small" type="info" effect="plain">其他学科</el-tag>
          </div>
        </template>
      </el-table-column>

      <el-table-column label="来源" width="80" align="center">
        <template #default="{ row }">{{ sourceText(row.source) }}</template>
      </el-table-column>

      <el-table-column label="操作" width="120" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" v-permission="'course:edit'" @click="openEdit(row)">
            编辑
          </el-button>
          <el-button link type="danger" v-permission="'course:delete'" @click="handleDelete(row)">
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
        @current-change="loadCourses"
        @size-change="handleSizeChange"
      />
    </div>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="700px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="90px">
        <el-row :gutter="16">
          <el-col :span="14">
            <el-form-item label="课程名称" prop="name">
              <el-input v-model="form.name" maxlength="100" placeholder="请输入课程名称" />
            </el-form-item>
          </el-col>
          <el-col :span="10">
            <el-form-item label="BV号" prop="bvid">
              <el-input v-model="form.bvid" maxlength="20" placeholder="选填，全库唯一" />
            </el-form-item>
          </el-col>
        </el-row>

        <el-row :gutter="16">
          <el-col :span="14">
            <el-form-item label="封面地址">
              <el-input v-model="form.coverUrl" maxlength="500" placeholder="封面图片 URL（选填）" />
            </el-form-item>
          </el-col>
          <el-col :span="10">
            <el-form-item label="来源">
              <el-select v-model="form.source" class="full-width">
                <el-option label="B站" :value="1" />
                <el-option label="其他" :value="2" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>

        <el-form-item label="所属学科" prop="subjectIds">
          <el-select
            v-model="form.subjectIds"
            multiple
            filterable
            class="full-width"
            placeholder="选择学科（可多选，第一项为主学科）"
            @change="handleSubjectsChange"
          >
            <el-option
              v-for="subject in subjectOptions"
              :key="subject.id"
              :label="subject.name"
              :value="subject.id"
            />
          </el-select>
          <div class="field-hint">
            按选择顺序第一个为主学科，其余为关联学科；「其他学科」需单独选择
          </div>
        </el-form-item>

        <el-row :gutter="16">
          <el-col :span="14">
            <el-form-item label="课程时长" required>
              <div class="duration-input">
                <el-input-number v-model="form.hours" :min="0" :max="9999" controls-position="right" />
                <span class="duration-unit">小时</span>
                <el-input-number v-model="form.minutes" :min="0" :max="59" controls-position="right" />
                <span class="duration-unit">分钟</span>
              </div>
            </el-form-item>
          </el-col>
          <el-col :span="10">
            <el-form-item label="课程链接">
              <el-input v-model="form.link" maxlength="500" placeholder="B站视频链接（选填）" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSave">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="importVisible" title="批量导入课程" width="980px" destroy-on-close>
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
              支持 .xlsx/.xls，≤5MB，单次 ≤2000 行；必需列：课程名称、时长（分钟）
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
                <span>共 {{ preview.totalRows }} 门课程</span>
                <el-tag type="success" size="small">新增 {{ preview.createCount }}</el-tag>
                <el-tag type="warning" size="small">覆盖更新 {{ preview.updateCount }}</el-tag>
                <el-tag type="info" size="small">警告 {{ preview.warningCount }}</el-tag>
              </div>
            </div>
            <el-button size="small" @click="resetImportPreview">重新上传</el-button>
          </div>

          <el-alert
            v-if="preview.referencedCourseCount > 0"
            type="warning"
            :closable="false"
            show-icon
            :title="`其中 ${preview.referencedCourseCount} 门课程已被 ${preview.referencedRouteCount} 条学习路线引用`"
            class="route-alert"
          />

          <el-table :data="preview.rows" height="360" class="preview-table">
            <el-table-column prop="row" label="行号" width="70" />
            <el-table-column prop="name" label="课程名称" min-width="200" />
            <el-table-column label="学科" min-width="180">
              <template #default="{ row }">
                {{ row.subjectNames.length ? row.subjectNames.join('、') : '其他学科' }}
              </template>
            </el-table-column>
            <el-table-column label="时长" width="100">
              <template #default="{ row }">{{ formatDuration(row.durationMinutes) }}</template>
            </el-table-column>
            <el-table-column prop="bvid" label="BV号" width="140" />
            <el-table-column label="状态" width="100">
              <template #default="{ row }">
                <el-tag :type="previewStatusType(row.status)" size="small">{{ row.status }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="reason" label="说明" min-width="160" />
          </el-table>
          <div v-if="preview.truncated" class="truncated-hint">
            仅展示前 200 行，其余行同样会按文件内容导入。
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
  grid-template-columns: repeat(3, minmax(0, 1fr));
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
  width: 150px;
}

.course-thumb {
  width: 100px;
  height: 56px;
  border-radius: 6px;
  display: block;
  margin: 0 auto;
  background: #f5f7fa;
  cursor: zoom-in;
}

.cover-placeholder {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100px;
  height: 56px;
  margin: 0 auto;
  border-radius: 6px;
  background: #f5f7fa;
  color: var(--text-secondary);
  font-size: 12px;
}

.course-name {
  color: var(--text-primary);
  font-weight: 500;

  &:hover {
    color: var(--primary-color);
  }
}

.subject-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
}

.pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.full-width {
  width: 100%;
}

.duration-input {
  display: flex;
  align-items: center;
  gap: 8px;
}

.duration-unit {
  color: var(--text-secondary);
  font-size: 13px;
}

.field-hint {
  margin-top: 4px;
  color: var(--text-secondary);
  font-size: 12px;
  line-height: 1.6;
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

@media (max-width: 900px) {
  .stat-grid {
    grid-template-columns: 1fr;
  }
}
</style>
