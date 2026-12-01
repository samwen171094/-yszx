<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { ArrowDown, ArrowUp, Back, Delete, Edit, Plus, Search, View } from '@element-plus/icons-vue'
import PageContainer from '@/components/PageContainer.vue'
import {
  addRouteCourses,
  createRoute,
  deleteRoute,
  fetchRouteCourseCandidates,
  fetchRouteDetail,
  fetchRoutes,
  fetchRouteSubjectOptions,
  fetchSubjectCourses,
  removeRouteCourse,
  sortRouteCourses,
  updateRoute,
  updateRouteStatus
} from '@/api/routes'
import type {
  RouteCourseCandidateGroup,
  RouteCourseCandidates,
  RouteCourseDetail,
  RouteCoursePreview,
  RouteDetail,
  RouteItem,
  RoutePayload,
  SubjectOption
} from '@/types/content'

const route = useRoute()
const loading = ref(false)
const routes = ref<RouteItem[]>([])
const subjectOptions = ref<SubjectOption[]>([])

const viewMode = ref<'list' | 'detail'>('list')
const detail = ref<RouteDetail | null>(null)
const detailLoading = ref(false)

const dialogVisible = ref(false)
const dialogMode = ref<'create' | 'edit'>('create')
const editingRoute = ref<RouteItem | null>(null)
const saving = ref(false)
const formRef = ref<FormInstance>()
const form = reactive({
  name: '',
  subjectId: undefined as number | undefined,
  status: 1,
  icon: '',
  targetEducation: '',
  description: ''
})

const formRules: FormRules = {
  name: [
    { required: true, message: '请输入路线名称', trigger: 'blur' },
    { max: 100, message: '路线名称不能超过 100 位', trigger: 'blur' }
  ],
  subjectId: [{ required: true, message: '请选择关联学科', trigger: 'change' }]
}

// 弹窗「📚 路线课程」：勾选清单 + 已选有序列表（D4-12② 前端串联提交）
const subjectCourses = ref<RouteCoursePreview[]>([])
const subjectCoursesLoading = ref(false)
const selectedCourses = ref<RouteCoursePreview[]>([])
const originalCourseIds = ref<number[]>([])
const courseKeyword = ref('')

const addVisible = ref(false)
const addLoading = ref(false)
const adding = ref(false)
const candidates = ref<RouteCourseCandidates | null>(null)
const addKeyword = ref('')
const checkedAddIds = ref<number[]>([])

const previewVisible = ref(false)
const previewData = ref<RouteDetail | null>(null)

const dialogTitle = computed(() => (dialogMode.value === 'create' ? '新建路线' : '编辑路线'))

const filteredSubjectCourses = computed(() => {
  const keyword = courseKeyword.value.trim().toLowerCase()
  if (!keyword) {
    return subjectCourses.value
  }
  return subjectCourses.value.filter(
    (course) =>
      course.name.toLowerCase().includes(keyword) ||
      (course.bvid ?? '').toLowerCase().includes(keyword)
  )
})

/** 「从课程库添加」弹窗分组：本学科课程在前，其余归入「其他学科课程（跨学科补充）」。 */
const addGroups = computed(() => {
  const keyword = addKeyword.value.trim().toLowerCase()
  const match = (course: { name: string; bvid: string | null }) =>
    !keyword ||
    course.name.toLowerCase().includes(keyword) ||
    (course.bvid ?? '').toLowerCase().includes(keyword)

  const main = candidates.value?.groups.find((group) => group.mainSubject) ?? null
  const others = candidates.value?.groups.filter((group) => !group.mainSubject) ?? []
  const filterGroup = (group: RouteCourseCandidateGroup): RouteCourseCandidateGroup => ({
    ...group,
    courses: group.courses.filter(match)
  })
  return {
    main: main ? filterGroup(main) : null,
    others: others.map(filterGroup).filter((group) => group.courses.length > 0)
  }
})

const addSelectedCount = computed(() => checkedAddIds.value.length)

const cardGradients = [
  'linear-gradient(135deg, #667eea 0%, #764ba2 100%)',
  'linear-gradient(135deg, #43e97b 0%, #38f9d7 100%)',
  'linear-gradient(135deg, #fa709a 0%, #fee140 100%)',
  'linear-gradient(135deg, #a8edea 0%, #fed6e3 100%)',
  'linear-gradient(135deg, #4facfe 0%, #00f2fe 100%)',
  'linear-gradient(135deg, #f093fb 0%, #f5576c 100%)'
]

function gradientOf(index: number): string {
  return cardGradients[index % cardGradients.length]
}

function formatDuration(minutes: number | null | undefined): string {
  const total = minutes ?? 0
  if (total <= 0) {
    return '0 分钟'
  }
  const hours = Math.floor(total / 60)
  const rest = total % 60
  if (hours === 0) {
    return `${rest} 分钟`
  }
  return rest === 0 ? `${hours} 小时` : `${hours} 小时 ${rest} 分钟`
}

function routeIcon(route: RouteItem): string {
  return route.icon || route.subjectIcon || '🗺️'
}

async function loadRoutes() {
  loading.value = true
  try {
    routes.value = await fetchRoutes()
  } catch {
    // 错误提示由请求拦截器统一展示
  } finally {
    loading.value = false
  }
}

async function loadSubjectOptions() {
  try {
    subjectOptions.value = await fetchRouteSubjectOptions()
  } catch {
    // 错误提示由请求拦截器统一展示
  }
}

function resetForm() {
  form.name = ''
  form.subjectId = undefined
  form.status = 1
  form.icon = ''
  form.targetEducation = ''
  form.description = ''
  formRef.value?.clearValidate()
}

function openCreate() {
  dialogMode.value = 'create'
  editingRoute.value = null
  resetForm()
  subjectCourses.value = []
  selectedCourses.value = []
  originalCourseIds.value = []
  courseKeyword.value = ''
  dialogVisible.value = true
}

async function openEdit(route: RouteItem) {
  dialogMode.value = 'edit'
  editingRoute.value = route
  resetForm()
  courseKeyword.value = ''
  try {
    const data = await fetchRouteDetail(route.id)
    form.name = data.name
    form.subjectId = data.subjectId
    form.status = data.status
    form.icon = data.icon ?? ''
    form.targetEducation = data.targetEducation ?? ''
    form.description = data.description ?? ''
    selectedCourses.value = data.courses.map((course) => ({
      courseId: course.courseId,
      name: course.name,
      bvid: course.bvid,
      durationMinutes: course.durationMinutes
    }))
    originalCourseIds.value = data.courses.map((course) => course.courseId)
    dialogVisible.value = true
    if (form.subjectId) {
      await loadSubjectCourses(form.subjectId)
    }
  } catch {
    // 错误提示由请求拦截器统一展示
  }
}

async function loadSubjectCourses(subjectId: number) {
  subjectCoursesLoading.value = true
  try {
    subjectCourses.value = await fetchSubjectCourses(subjectId)
  } catch {
    // 错误提示由请求拦截器统一展示
  } finally {
    subjectCoursesLoading.value = false
  }
}

function onSubjectChange(subjectId?: number) {
  subjectCourses.value = []
  if (subjectId) {
    void loadSubjectCourses(subjectId)
  }
}

function isCourseSelected(courseId: number): boolean {
  return selectedCourses.value.some((course) => course.courseId === courseId)
}

function toggleCourseSelection(course: RouteCoursePreview, checked: boolean) {
  if (checked) {
    if (!isCourseSelected(course.courseId)) {
      selectedCourses.value.push(course)
    }
    return
  }
  selectedCourses.value = selectedCourses.value.filter((item) => item.courseId !== course.courseId)
}

function moveSelectedCourse(index: number, direction: -1 | 1) {
  const target = index + direction
  if (target < 0 || target >= selectedCourses.value.length) {
    return
  }
  const list = selectedCourses.value
  ;[list[index], list[target]] = [list[target], list[index]]
}

function removeSelectedCourse(courseId: number) {
  selectedCourses.value = selectedCourses.value.filter((course) => course.courseId !== courseId)
}

/** 弹窗保存：基本信息先落库，再串联 A-R07 / A-R08 / A-R09 同步课程（D4-12②）。 */
async function saveRoute() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) {
    return
  }
  if (selectedCourses.value.length === 0) {
    ElMessage.warning('请至少选择一门课程')
    return
  }
  saving.value = true
  try {
    const payload: RoutePayload = {
      name: form.name.trim(),
      subjectId: form.subjectId as number,
      targetEducation: form.targetEducation.trim() || null,
      icon: form.icon.trim() || null,
      description: form.description.trim() || null,
      status: form.status
    }
    let routeId: number
    if (dialogMode.value === 'create') {
      const created = await createRoute(payload)
      routeId = created.id
    } else {
      routeId = editingRoute.value!.id
      await updateRoute(routeId, payload)
    }
    try {
      await syncRouteCourses(routeId)
    } catch {
      ElMessage.error('路线已保存，课程同步失败，请在路线详情中调整课程')
    }
    dialogVisible.value = false
    await loadRoutes()
    if (viewMode.value === 'detail' && detail.value?.id === routeId) {
      await openDetail(routeId)
    }
  } catch {
    // 错误提示由请求拦截器统一展示；基本信息保存失败时保留弹窗内容便于重试
  } finally {
    saving.value = false
  }
}

async function syncRouteCourses(routeId: number) {
  const selectedIds = selectedCourses.value.map((course) => course.courseId)
  // 已在路线中的课程幂等跳过，新课追加末尾
  await addRouteCourses(routeId, selectedIds)
  for (const courseId of originalCourseIds.value) {
    if (!selectedIds.includes(courseId)) {
      await removeRouteCourse(routeId, courseId)
    }
  }
  await sortRouteCourses(routeId, selectedIds)
}

async function openDetail(routeId: number) {
  detailLoading.value = true
  try {
    detail.value = await fetchRouteDetail(routeId)
    viewMode.value = 'detail'
  } catch {
    // 错误提示由请求拦截器统一展示
  } finally {
    detailLoading.value = false
  }
}

function backToList() {
  viewMode.value = 'list'
  detail.value = null
}

async function moveCourseRow(index: number, direction: -1 | 1) {
  if (!detail.value) {
    return
  }
  const list = detail.value.courses
  const target = index + direction
  if (target < 0 || target >= list.length) {
    return
  }
  ;[list[index], list[target]] = [list[target], list[index]]
  try {
    await sortRouteCourses(
      detail.value.id,
      list.map((course) => course.courseId)
    )
    detail.value = await fetchRouteDetail(detail.value.id)
    await loadRoutes()
  } catch {
    // 错误提示由请求拦截器统一展示
  }
}

async function handleRemoveCourse(course: RouteCourseDetail) {
  if (!detail.value) {
    return
  }
  try {
    await ElMessageBox.confirm(
      `确认将「${course.name}」从该路线移除？移除后不影响课程库中的课程。`,
      '移除课程',
      { type: 'warning', confirmButtonText: '移除', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  try {
    await removeRouteCourse(detail.value.id, course.courseId)
    ElMessage.success('已从路线移除')
    detail.value = await fetchRouteDetail(detail.value.id)
    await loadRoutes()
  } catch {
    // 错误提示由请求拦截器统一展示
  }
}

async function openAddDialog() {
  if (!detail.value) {
    return
  }
  addVisible.value = true
  addKeyword.value = ''
  checkedAddIds.value = []
  addLoading.value = true
  try {
    candidates.value = await fetchRouteCourseCandidates(detail.value.id)
  } catch {
    // 错误提示由请求拦截器统一展示
  } finally {
    addLoading.value = false
  }
}

function toggleAddCheck(courseId: number, checked: boolean) {
  if (checked) {
    if (!checkedAddIds.value.includes(courseId)) {
      checkedAddIds.value.push(courseId)
    }
    return
  }
  checkedAddIds.value = checkedAddIds.value.filter((id) => id !== courseId)
}

/** 添加选中课程：调用 A-R07 后原地置灰「已添加」，可继续勾选添加。 */
async function handleAddSelected() {
  if (!detail.value) {
    return
  }
  if (checkedAddIds.value.length === 0) {
    ElMessage.warning('请先勾选要添加的课程')
    return
  }
  adding.value = true
  try {
    const result = await addRouteCourses(detail.value.id, checkedAddIds.value)
    const addedSet = new Set(checkedAddIds.value)
    for (const group of candidates.value?.groups ?? []) {
      for (const course of group.courses) {
        if (addedSet.has(course.courseId)) {
          course.added = true
        }
      }
    }
    checkedAddIds.value = []
    detail.value = await fetchRouteDetail(detail.value.id)
    await loadRoutes()
    ElMessage.success(`已添加 ${result.addedCount} 门课程`)
  } catch {
    // 错误提示由请求拦截器统一展示
  } finally {
    adding.value = false
  }
}

function finishAdd() {
  addVisible.value = false
}

async function toggleStatus(route: RouteItem) {
  try {
    await updateRouteStatus(route.id, route.status === 1 ? 0 : 1)
    ElMessage.success(route.status === 1 ? '已禁用' : '已启用')
    await loadRoutes()
    if (viewMode.value === 'detail' && detail.value?.id === route.id) {
      detail.value = await fetchRouteDetail(route.id)
    }
  } catch {
    // 错误提示由请求拦截器统一展示
  }
}

async function handleDelete(route: RouteItem) {
  try {
    await ElMessageBox.confirm(
      `确认删除学习路线「${route.name}」？删除后学员端将不可见，且不可恢复。`,
      '删除路线',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  try {
    await deleteRoute(route.id)
    ElMessage.success('删除成功')
    if (viewMode.value === 'detail' && detail.value?.id === route.id) {
      backToList()
    }
    await loadRoutes()
  } catch {
    // 错误提示由请求拦截器统一展示
  }
}

async function openPreview(route: RouteItem) {
  try {
    previewData.value = await fetchRouteDetail(route.id)
    previewVisible.value = true
  } catch {
    // 错误提示由请求拦截器统一展示
  }
}

onMounted(() => {
  void loadRoutes()
  void loadSubjectOptions()
  // 数据看板「创建新路线」快捷入口：带 ?new=1 自动打开新建弹窗
  if (route.query.new === '1') {
    openCreate()
  }
})
</script>

<template>
  <PageContainer
    title="学习路线"
    description="维护学习路线与路线内的课程编排"
  >
    <template #actions>
      <template v-if="viewMode === 'list'">
        <el-button type="primary" :icon="Plus" v-permission="'route:add'" @click="openCreate">
          新建路线
        </el-button>
      </template>
      <template v-else>
        <el-button :icon="Back" @click="backToList">返回列表</el-button>
        <el-button
          type="primary"
          :icon="Plus"
          v-permission="'route:edit'"
          :disabled="!detail"
          @click="openAddDialog"
        >
          从课程库添加
        </el-button>
      </template>
    </template>

    <!-- ============ 路线卡片列表 ============ -->
    <template v-if="viewMode === 'list'">
      <div v-loading="loading" class="routes-grid">
        <article
          v-for="(route, index) in routes"
          :key="route.id"
          class="route-card"
          :class="{ disabled: route.status !== 1 }"
        >
          <div class="route-header" :style="{ background: gradientOf(index) }">
            <div class="route-title-wrap" @click="openDetail(route.id)" title="点击查看详情">
              <span class="route-icon">{{ routeIcon(route) }}</span>
              <h3 class="route-title">{{ route.name }}</h3>
              <span class="route-status-badge" :class="route.status === 1 ? 'active' : 'disabled'">
                {{ route.statusLabel }}
              </span>
            </div>
            <div class="route-actions">
              <el-button
                link
                class="ghost-btn"
                title="预览"
                :icon="View"
                v-permission="'route:view'"
                @click="openPreview(route)"
              />
              <el-button
                link
                class="ghost-btn"
                title="编辑"
                :icon="Edit"
                v-permission="'route:edit'"
                @click="openEdit(route)"
              />
              <el-button
                link
                class="ghost-btn"
                title="删除"
                :icon="Delete"
                v-permission="'route:delete'"
                @click="handleDelete(route)"
              />
            </div>
          </div>

          <div class="route-body">
            <p class="route-desc">{{ route.description || '暂无路线描述' }}</p>

            <div class="route-meta-tags">
              <span class="tag">📚 {{ route.subjectName }}</span>
              <span class="tag tag-course">🎬 共 {{ route.courseCount }} 门 B站课程</span>
              <span class="tag tag-duration">⏱️ {{ formatDuration(route.totalDurationMinutes) }}</span>
              <span v-if="route.targetEducation" class="tag tag-education">
                🎓 {{ route.targetEducation }}
              </span>
            </div>

            <div class="courses-preview">
              <div
                v-for="(course, courseIndex) in route.coursePreview"
                :key="course.courseId"
                class="course-preview-item"
              >
                <span class="course-preview-num">{{ courseIndex + 1 }}</span>
                <span class="course-preview-name">{{ course.name }}</span>
                <span class="course-preview-duration">{{ formatDuration(course.durationMinutes) }}</span>
              </div>
              <div v-if="route.courseCount > route.coursePreview.length" class="course-preview-more">
                + {{ route.courseCount - route.coursePreview.length }} 门课程…
              </div>
              <div v-else-if="route.courseCount === 0" class="course-preview-more">
                课程筹备中，敬请期待
              </div>
            </div>

            <div class="route-footer">
              <button
                type="button"
                class="status-toggle"
                :class="route.status === 1 ? 'active' : 'disabled'"
                v-permission="'route:edit'"
                @click="toggleStatus(route)"
              >
                {{ route.status === 1 ? '🟢 已启用 · 点击禁用' : '⚪ 已禁用 · 点击启用' }}
              </button>
              <el-button link type="primary" @click="openDetail(route.id)">课程管理 →</el-button>
            </div>
          </div>
        </article>
      </div>

      <el-empty
        v-if="!loading && routes.length === 0"
        description="暂无学习路线，点击上方新建路线创建一条"
      />
    </template>

    <!-- ============ 路线详情（课程管理） ============ -->
    <template v-else>
      <div v-loading="detailLoading" class="detail-body">
        <template v-if="detail">
          <div class="detail-stats-bar">
            <div class="detail-stat-item">
              <div class="stat-icon blue">{{ routeIcon(detail) }}</div>
              <div class="stat-info">
                <div class="stat-number">{{ detail.name }}</div>
                <div class="stat-label">{{ detail.subjectName }} · {{ detail.statusLabel }}</div>
              </div>
            </div>
            <div class="detail-stat-item">
              <div class="stat-info">
                <div class="stat-number">{{ detail.courseCount }}</div>
                <div class="stat-label">课程数</div>
              </div>
            </div>
            <div class="detail-stat-item">
              <div class="stat-info">
                <div class="stat-number">{{ formatDuration(detail.totalDurationMinutes) }}</div>
                <div class="stat-label">总计时长</div>
              </div>
            </div>
            <div class="detail-stat-item">
              <div class="stat-info">
                <div class="stat-number">{{ detail.targetEducation || '-' }}</div>
                <div class="stat-label">适合学历</div>
              </div>
            </div>
          </div>

          <p class="detail-desc">{{ detail.description || '暂无路线描述' }}</p>

          <el-table :data="detail.courses" row-key="courseId">
            <el-table-column label="序号" width="70">
              <template #default="{ $index }">
                <span class="course-preview-num">{{ $index + 1 }}</span>
              </template>
            </el-table-column>
            <el-table-column label="BV号" width="130">
              <template #default="{ row }">
                <span v-if="row.bvid" class="bvid-badge">{{ row.bvid }}</span>
                <span v-else>-</span>
              </template>
            </el-table-column>
            <el-table-column label="课程名称" prop="name" min-width="220" show-overflow-tooltip />
            <el-table-column label="时长" width="120">
              <template #default="{ row }">
                {{ formatDuration(row.durationMinutes) }}
              </template>
            </el-table-column>
            <el-table-column label="排序" width="110">
              <template #default="{ $index }">
                <div class="stage-reorder">
                  <el-button
                    link
                    title="上移"
                    :icon="ArrowUp"
                    :disabled="$index === 0"
                    v-permission="'route:edit'"
                    @click="moveCourseRow($index, -1)"
                  />
                  <el-button
                    link
                    title="下移"
                    :icon="ArrowDown"
                    :disabled="$index === detail.courses.length - 1"
                    v-permission="'route:edit'"
                    @click="moveCourseRow($index, 1)"
                  />
                </div>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="100">
              <template #default="{ row }">
                <el-button
                  link
                  type="danger"
                  v-permission="'route:edit'"
                  @click="handleRemoveCourse(row)"
                >
                  移除
                </el-button>
              </template>
            </el-table-column>
          </el-table>

          <el-empty
            v-if="detail.courses.length === 0"
            description="暂无课程，点击右上角从课程库添加"
          />
        </template>
      </div>
    </template>
  </PageContainer>

  <!-- ============ 新建 / 编辑弹窗（📋 基本信息 + 📚 路线课程） ============ -->
  <el-dialog
    v-model="dialogVisible"
    :title="dialogTitle"
    width="780px"
    :close-on-click-modal="false"
    destroy-on-close
  >
    <div class="dialog-section-title">📋 基本信息</div>
    <el-form ref="formRef" :model="form" :rules="formRules" label-width="90px">
      <el-form-item label="路线名称" prop="name">
        <el-input
          v-model="form.name"
          maxlength="100"
          placeholder="例如：Java全栈开发工程师"
        />
      </el-form-item>
      <div class="form-row">
        <el-form-item label="关联学科" prop="subjectId" class="form-row-item">
          <el-select
            v-model="form.subjectId"
            placeholder="请选择关联学科"
            style="width: 100%"
            @change="onSubjectChange"
          >
            <el-option
              v-for="subject in subjectOptions"
              :key="subject.id"
              :label="subject.name"
              :value="subject.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="状态" class="form-row-item">
          <el-switch
            v-model="form.status"
            active-text="启用"
            inactive-text="禁用"
            :active-value="1"
            :inactive-value="0"
          />
        </el-form-item>
      </div>
      <el-form-item label="路线图标">
        <el-input
          v-model="form.icon"
          maxlength="50"
          placeholder="留空自动使用学科图标"
        />
      </el-form-item>
      <el-form-item label="适合学历">
        <el-input
          v-model="form.targetEducation"
          type="textarea"
          :rows="2"
          maxlength="100"
          placeholder="例如：大专及以上学历，具备编程基础更佳"
        />
      </el-form-item>
      <el-form-item label="路线描述">
        <el-input
          v-model="form.description"
          type="textarea"
          :rows="2"
          maxlength="1000"
          placeholder="请输入路线描述"
        />
      </el-form-item>
    </el-form>

    <div class="dialog-section-title">
      📚 路线课程
      <span class="dialog-section-tip">从学科课程中勾选本路线要学习的课程</span>
    </div>
    <el-input
      v-model="courseKeyword"
      :prefix-icon="Search"
      placeholder="输入课程名称或BV号筛选"
      clearable
      class="course-search"
    />
    <div v-loading="subjectCoursesLoading" class="subject-course-list">
      <div v-if="!form.subjectId" class="course-list-empty">
        请先选择关联学科，加载该学科下的B站课程
      </div>
      <div v-else-if="filteredSubjectCourses.length === 0" class="course-list-empty">
        {{ subjectCourses.length === 0 ? '该学科暂无课程' : '没有符合条件的课程' }}
      </div>
      <label
        v-for="course in filteredSubjectCourses"
        :key="course.courseId"
        class="subject-course-item"
      >
        <el-checkbox
          :model-value="isCourseSelected(course.courseId)"
          @change="(checked: boolean | string | number) => toggleCourseSelection(course, Boolean(checked))"
        />
        <span v-if="course.bvid" class="bvid-badge">{{ course.bvid }}</span>
        <span class="subject-course-name">{{ course.name }}</span>
        <span class="subject-course-duration">{{ formatDuration(course.durationMinutes) }}</span>
      </label>
    </div>

    <div class="selected-courses-panel">
      <div class="selected-courses-head">
        <span>📚 已选课程 <strong>{{ selectedCourses.length }}</strong> 门</span>
        <span class="selected-courses-tip">↑↓ 调整学习顺序</span>
      </div>
      <div v-if="selectedCourses.length === 0" class="course-list-empty">
        还未选择课程，请在上方勾选
      </div>
      <div
        v-for="(course, index) in selectedCourses"
        :key="course.courseId"
        class="sel-course-item"
      >
        <span class="course-preview-num">{{ index + 1 }}</span>
        <span class="bvid-badge" v-if="course.bvid">{{ course.bvid }}</span>
        <span class="sel-course-title">{{ course.name }}</span>
        <span class="sel-course-meta">{{ formatDuration(course.durationMinutes) }}</span>
        <span class="sel-course-actions">
          <el-button
            link
            title="上移"
            :icon="ArrowUp"
            :disabled="index === 0"
            @click="moveSelectedCourse(index, -1)"
          />
          <el-button
            link
            title="下移"
            :icon="ArrowDown"
            :disabled="index === selectedCourses.length - 1"
            @click="moveSelectedCourse(index, 1)"
          />
          <el-button
            link
            type="danger"
            title="移除"
            :icon="Delete"
            @click="removeSelectedCourse(course.courseId)"
          />
        </span>
      </div>
    </div>

    <template #footer>
      <el-button @click="dialogVisible = false">取消</el-button>
      <el-button
        type="primary"
        :loading="saving"
        v-permission="dialogMode === 'create' ? 'route:add' : 'route:edit'"
        @click="saveRoute"
      >
        {{ dialogMode === 'create' ? '创建路线' : '保存修改' }}
      </el-button>
    </template>
  </el-dialog>

  <!-- ============ 从课程库添加弹窗 ============ -->
  <el-dialog v-model="addVisible" title="从课程库添加" width="720px" destroy-on-close>
    <el-input
      v-model="addKeyword"
      :prefix-icon="Search"
      placeholder="输入课程名称或BV号筛选"
      clearable
      class="course-search"
    />
    <div v-loading="addLoading" class="candidate-list">
      <template v-if="addGroups.main && addGroups.main.courses.length > 0">
        <div class="candidate-group-title">
          {{ addGroups.main.subjectName }} 学科课程（{{ addGroups.main.courses.length }}）
        </div>
        <label
          v-for="course in addGroups.main.courses"
          :key="course.courseId"
          class="subject-course-item"
        >
          <el-checkbox
            :model-value="checkedAddIds.includes(course.courseId)"
            :disabled="course.added"
            @change="(checked: boolean | string | number) => toggleAddCheck(course.courseId, Boolean(checked))"
          />
          <span v-if="course.bvid" class="bvid-badge">{{ course.bvid }}</span>
          <span class="subject-course-name">{{ course.name }}</span>
          <span class="subject-course-duration">{{ formatDuration(course.durationMinutes) }}</span>
          <span v-if="course.added" class="added-tip">已添加</span>
        </label>
      </template>

      <template v-if="addGroups.others.length > 0">
        <div class="candidate-group-title">
          📌 其他学科课程（跨学科补充）
        </div>
        <div v-for="group in addGroups.others" :key="group.subjectId ?? 'other'">
          <div class="candidate-subgroup-title">{{ group.subjectName }}（{{ group.courses.length }}）</div>
          <label
            v-for="course in group.courses"
            :key="course.courseId"
            class="subject-course-item"
          >
            <el-checkbox
              :model-value="checkedAddIds.includes(course.courseId)"
              :disabled="course.added"
              @change="(checked: boolean | string | number) => toggleAddCheck(course.courseId, Boolean(checked))"
            />
            <span v-if="course.bvid" class="bvid-badge">{{ course.bvid }}</span>
            <span class="subject-course-name">{{ course.name }}</span>
            <span class="subject-course-duration">{{ formatDuration(course.durationMinutes) }}</span>
            <span v-if="course.added" class="added-tip">已添加</span>
          </label>
        </div>
      </template>

      <div
        v-if="!addLoading && !addGroups.main && addGroups.others.length === 0"
        class="course-list-empty"
      >
        没有符合条件的课程
      </div>
      <div v-else-if="!addLoading && addGroups.main && addGroups.main.courses.length === 0 && addGroups.others.length === 0" class="course-list-empty">
        没有符合条件的课程
      </div>
    </div>
    <div class="add-dialog-tip">已添加 {{ addSelectedCount }} 门待提交，已添加过的课程不可重复选择</div>

    <template #footer>
      <el-button @click="finishAdd">完成添加</el-button>
      <el-button type="primary" :loading="adding" v-permission="'route:edit'" @click="handleAddSelected">
        + 添加选中课程
      </el-button>
    </template>
  </el-dialog>

  <!-- ============ 学员视角预览 ============ -->
  <el-dialog v-model="previewVisible" title="学员视角预览" width="640px" destroy-on-close>
    <template v-if="previewData">
      <h3 class="preview-title">{{ routeIcon(previewData) }} {{ previewData.name }}</h3>
      <p class="preview-desc">{{ previewData.description || '暂无路线描述' }}</p>
      <div class="route-meta-tags">
        <span class="tag">📚 {{ previewData.subjectName }}</span>
        <span class="tag tag-course">🎬 共 {{ previewData.courseCount }} 门 B站课程</span>
        <span class="tag tag-duration">⏱️ {{ formatDuration(previewData.totalDurationMinutes) }}</span>
        <span v-if="previewData.targetEducation" class="tag tag-education">
          🎓 {{ previewData.targetEducation }}
        </span>
        <span class="tag">{{ previewData.statusLabel }}</span>
      </div>
      <div class="preview-course-list">
        <div
          v-for="(course, index) in previewData.courses"
          :key="course.courseId"
          class="course-preview-item"
        >
          <span class="course-preview-num">{{ index + 1 }}</span>
          <span class="course-preview-name">{{ course.name }}</span>
          <span v-if="course.bvid" class="bvid-badge">{{ course.bvid }}</span>
          <span class="subject-course-duration">{{ formatDuration(course.durationMinutes) }}</span>
        </div>
        <div v-if="previewData.courses.length === 0" class="course-list-empty">
          课程筹备中，敬请期待
        </div>
      </div>
    </template>
    <template #footer>
      <el-button @click="previewVisible = false">关闭预览</el-button>
    </template>
  </el-dialog>
</template>

<style scoped lang="scss">
.routes-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 20px;

  @media (max-width: 1100px) {
    grid-template-columns: 1fr;
  }
}

.route-card {
  background: var(--el-bg-color);
  border-radius: 12px;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.06);
  overflow: hidden;
  transition: box-shadow 0.3s;

  &:hover {
    box-shadow: 0 8px 24px rgba(0, 0, 0, 0.1);
  }

  &.disabled {
    opacity: 0.65;
  }
}

.route-header {
  padding: 18px 20px;
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.route-title-wrap {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
  cursor: pointer;

  &:hover .route-title {
    opacity: 0.85;
  }
}

.route-icon {
  font-size: 22px;
  flex-shrink: 0;
}

.route-title {
  margin: 0;
  font-size: 17px;
  font-weight: 600;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  transition: opacity 0.2s;
}

.route-status-badge {
  padding: 2px 10px;
  border-radius: 10px;
  font-size: 12px;
  flex-shrink: 0;

  &.active {
    background: rgba(103, 194, 58, 0.3);
    color: #fff;
  }

  &.disabled {
    background: rgba(144, 147, 153, 0.35);
    color: #fff;
  }
}

.route-actions {
  display: flex;
  gap: 4px;
  flex-shrink: 0;

  .ghost-btn {
    width: 30px;
    height: 30px;
    border: none;
    border-radius: 6px;
    color: #fff;
    background: rgba(255, 255, 255, 0.2);

    &:hover {
      background: rgba(255, 255, 255, 0.32);
      color: #fff;
    }
  }
}

.route-body {
  padding: 18px 20px;
}

.route-desc {
  margin: 0 0 14px;
  font-size: 13px;
  color: var(--el-text-color-regular);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  min-height: 38px;
}

.route-meta-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 12px;

  .tag {
    display: inline-flex;
    align-items: center;
    gap: 4px;
    font-size: 12px;
    padding: 3px 10px;
    border-radius: 12px;
    background: #f0f9eb;
    color: #67c23a;
  }

  .tag-course {
    background: #ecf5ff;
    color: #409eff;
  }

  .tag-duration {
    background: #fdf6ec;
    color: #e6a23c;
  }

  .tag-education {
    background: #fef0f0;
    color: #f56c6c;
  }
}

.courses-preview {
  margin-top: 10px;
  border-top: 1px dashed var(--el-border-color);
  padding-top: 10px;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.course-preview-item {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12px;
  color: var(--el-text-color-regular);
}

.course-preview-num {
  width: 18px;
  height: 18px;
  border-radius: 4px;
  background: #ecf5ff;
  color: #409eff;
  font-size: 11px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.course-preview-name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.course-preview-duration {
  color: var(--el-text-color-secondary);
  flex-shrink: 0;
}

.course-preview-more {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  padding-left: 26px;
}

.route-footer {
  margin-top: 14px;
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.status-toggle {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  cursor: pointer;
  padding: 4px 12px;
  border-radius: 12px;
  border: none;
  transition: opacity 0.2s;

  &.active {
    background: rgba(103, 194, 58, 0.15);
    color: #67c23a;
  }

  &.disabled {
    background: rgba(144, 147, 153, 0.15);
    color: var(--el-text-color-secondary);
  }

  &:hover {
    opacity: 0.8;
  }
}

.detail-body {
  min-height: 200px;
}

.detail-stats-bar {
  display: flex;
  gap: 32px;
  padding: 16px 24px;
  background: var(--el-fill-color-light);
  border-radius: 8px;
  margin-bottom: 16px;
  flex-wrap: wrap;
}

.detail-stat-item {
  display: flex;
  align-items: center;
  gap: 10px;

  .stat-icon {
    width: 40px;
    height: 40px;
    border-radius: 8px;
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 20px;

    &.blue {
      background: #ecf5ff;
    }
  }

  .stat-number {
    font-size: 18px;
    font-weight: 700;
    color: var(--el-text-color-primary);
    line-height: 1.3;
  }

  .stat-label {
    font-size: 12px;
    color: var(--el-text-color-secondary);
  }
}

.detail-desc {
  margin: 0 0 16px;
  font-size: 13px;
  color: var(--el-text-color-regular);
}

.bvid-badge {
  display: inline-block;
  font-family: monospace;
  font-size: 11px;
  background: #fb7299;
  color: #fff;
  padding: 2px 6px;
  border-radius: 4px;
  font-weight: 600;
  white-space: nowrap;
}

.stage-reorder {
  display: flex;
  gap: 2px;
}

.dialog-section-title {
  background: var(--el-fill-color-light);
  border-radius: 8px;
  padding: 8px 14px;
  margin-bottom: 16px;
  font-weight: 600;
  font-size: 14px;
  color: var(--el-text-color-primary);
}

.dialog-section-tip {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  font-weight: 400;
  margin-left: 8px;
}

.form-row {
  display: flex;
  gap: 16px;

  .form-row-item {
    flex: 1;
  }
}

.course-search {
  margin-bottom: 10px;
}

.subject-course-list,
.candidate-list {
  border: 1px solid var(--el-border-color);
  border-radius: 8px;
  padding: 10px 12px;
  max-height: 220px;
  overflow-y: auto;
}

.subject-course-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 6px 8px;
  border-radius: 6px;
  cursor: pointer;
  transition: background 0.2s;

  &:hover {
    background: var(--el-fill-color-light);
  }

  .subject-course-name {
    flex: 1;
    min-width: 0;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
    font-size: 13px;
    color: var(--el-text-color-primary);
  }

  .subject-course-duration {
    font-size: 12px;
    color: var(--el-text-color-secondary);
    flex-shrink: 0;
  }
}

.course-list-empty {
  text-align: center;
  color: var(--el-text-color-secondary);
  font-size: 13px;
  padding: 18px 0;
}

.selected-courses-panel {
  margin-top: 12px;
  background: #f0f9eb;
  border-radius: 8px;
  padding: 12px;
}

.selected-courses-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 8px;
  font-size: 13px;
  font-weight: 500;
  color: var(--el-text-color-primary);
}

.selected-courses-tip {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  font-weight: 400;
}

.sel-course-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 6px 8px;
  background: var(--el-bg-color);
  border-radius: 6px;
  margin-bottom: 6px;

  .sel-course-title {
    flex: 1;
    min-width: 0;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
    font-size: 13px;
  }

  .sel-course-meta {
    font-size: 12px;
    color: var(--el-text-color-secondary);
  }

  .sel-course-actions {
    display: flex;
    gap: 2px;
  }
}

.candidate-group-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-primary);
  margin: 10px 0 4px;
}

.candidate-subgroup-title {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  margin: 6px 0 2px 8px;
}

.added-tip {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  flex-shrink: 0;
}

.add-dialog-tip {
  margin-top: 8px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.preview-title {
  margin: 0 0 8px;
  font-size: 18px;
}

.preview-desc {
  margin: 0 0 12px;
  font-size: 13px;
  color: var(--el-text-color-regular);
}

.preview-course-list {
  margin-top: 12px;
  border-top: 1px dashed var(--el-border-color);
  padding-top: 10px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}
</style>
