<script setup lang="ts">
import { computed, nextTick, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getRouteDetail, getRouteSubjects, markRouteCourseComplete } from '@/api/route'
import type { RouteCourseItem, RouteDetail, RouteSubject } from '@/types/route'

const loading = ref(true)
const detailLoading = ref(false)
const subjects = ref<RouteSubject[]>([])
const selectedSubjectId = ref<number | null>(null)
const currentRouteId = ref<number | null>(null)
const routeDetail = ref<RouteDetail | null>(null)
/** 封面加载失败回退占位图 */
const brokenCovers = ref(new Set<number>())
const completingIds = ref(new Set<number>())

const selectedSubject = computed(() =>
  subjects.value.find((item) => item.subjectId === selectedSubjectId.value) ?? null
)

/** 当前选中路线摘要（Tab 进度 / 头部进度共用） */
const currentRouteBrief = computed(() =>
  selectedSubject.value?.routes.find((route) => route.id === currentRouteId.value) ?? null
)

/** 路线总时长（分钟 → 「X 小时 Y 分钟」） */
const totalDurationText = computed(() => {
  const total = (routeDetail.value?.courses ?? []).reduce(
    (sum, course) => sum + (course.durationMinutes ?? 0),
    0
  )
  return formatMinutes(total)
})

onMounted(loadSubjects)

async function loadSubjects() {
  loading.value = true
  try {
    subjects.value = await getRouteSubjects()
  } finally {
    loading.value = false
  }
}

/** 选中学科：无路线给空态提示；有路线默认选「最近学习优先」的第一条（后端已排序） */
async function selectSubject(subject: RouteSubject, keepRouteId?: number) {
  selectedSubjectId.value = subject.subjectId
  routeDetail.value = null

  if (subject.routeCount === 0 || subject.routes.length === 0) {
    currentRouteId.value = null
    return
  }

  const target = subject.routes.find((route) => route.id === keepRouteId) ?? subject.routes[0]
  await openRoute(target.id)

  if (!keepRouteId) {
    await nextTick()
    document.getElementById('routeDetailArea')?.scrollIntoView({ behavior: 'smooth', block: 'start' })
  }
}

async function openRoute(routeId: number) {
  currentRouteId.value = routeId
  detailLoading.value = true
  try {
    routeDetail.value = await getRouteDetail(routeId)
    brokenCovers.value = new Set()
  } finally {
    detailLoading.value = false
  }
}

/** 标记已学完（P-R03，只标记不取消）：成功后同步刷新 Tab 与头部两处进度 */
async function handleMarkComplete(course: RouteCourseItem) {
  if (course.completed || completingIds.value.has(course.routeCourseId)) return
  completingIds.value.add(course.routeCourseId)
  try {
    const progress = await markRouteCourseComplete(course.routeCourseId, course.courseId)
    course.completed = true
    const brief = currentRouteBrief.value
    if (brief) {
      brief.courseCount = progress.courseCount
      brief.completedCourseCount = progress.completedCourseCount
      brief.progress = progress.progress
    }
    ElMessage.success('已标记为学完，进度已更新')
  } finally {
    completingIds.value.delete(course.routeCourseId)
  }
}

function markCoverBroken(routeCourseId: number) {
  brokenCovers.value.add(routeCourseId)
}

function formatMinutes(minutes: number): string {
  if (!minutes) return '0 分钟'
  const hours = Math.floor(minutes / 60)
  const rest = Math.round(minutes % 60)
  if (hours > 0 && rest > 0) return `${hours} 小时 ${rest} 分钟`
  if (hours > 0) return `${hours} 小时`
  return `${rest} 分钟`
}
</script>

<template>
  <div class="routes-page" v-loading="loading">
    <!-- 页头 -->
    <div class="page-header">
      <div class="header-inner">
        <div>
          <h1 class="page-title">学习路线</h1>
          <p class="page-subtitle">系统化的学习路径，助你成为技术大牛</p>
        </div>
        <div class="breadcrumb">
          <router-link to="/">首页</router-link>
          <span>/</span>
          <span>学习路线</span>
        </div>
      </div>
    </div>

    <!-- 学科选择 -->
    <h2 class="section-heading">选择学科方向</h2>
    <p class="section-hint">选择一个学科，查看该学科的学习路线与学习进度</p>

    <div class="subject-grid">
      <div
        v-for="subject in subjects"
        :key="subject.subjectId"
        class="subject-card"
        :class="{
          active: subject.subjectId === selectedSubjectId,
          'no-route': subject.routeCount === 0
        }"
        @click="selectSubject(subject)"
      >
        <span class="subject-icon">{{ subject.subjectIcon }}</span>
        <div class="subject-name">{{ subject.subjectName }}</div>
        <div class="subject-route-count">
          {{ subject.routeCount > 0 ? `${subject.routeCount} 条路线` : '暂未开放' }}
        </div>
      </div>
    </div>

    <!-- 路线详情区 -->
    <div v-if="selectedSubject && currentRouteId && routeDetail" id="routeDetailArea" class="route-detail-area">
      <!-- 路线切换（多条路线时展示） -->
      <div v-if="selectedSubject.routes.length > 1" class="route-tabs">
        <span class="route-tabs-label">本学科共 {{ selectedSubject.routes.length }} 条路线：</span>
        <button
          v-for="route in selectedSubject.routes"
          :key="route.id"
          type="button"
          class="route-tab"
          :class="{ active: route.id === currentRouteId }"
          @click="openRoute(route.id)"
        >
          <span>{{ route.name }}</span>
          <span class="route-tab-progress">
            {{ route.completedCourseCount }}/{{ route.courseCount }}
          </span>
        </button>
      </div>

      <!-- 路线头部 -->
      <div class="route-header-card" v-loading="detailLoading">
        <div class="route-title-row">
          <span class="route-subject-icon">{{ selectedSubject.subjectIcon }}</span>
          <span class="route-name">{{ routeDetail.name }}</span>
          <span v-if="routeDetail.targetEducation" class="route-badge">{{ routeDetail.targetEducation }}</span>
        </div>
        <p v-if="routeDetail.description" class="route-desc">{{ routeDetail.description }}</p>
        <div class="route-stats">
          <span class="route-stat-item">📚 共 <span class="stat-val">{{ routeDetail.courses.length }}</span> 门课程</span>
          <span class="route-stat-item">⏱ 总计 <span class="stat-val">{{ totalDurationText }}</span></span>
          <span class="route-stat-item">🎯 <span class="stat-val">按列表顺序学习</span></span>
        </div>
        <div class="route-progress-row">
          <div class="progress-bar">
            <div class="progress-bar-inner" :style="{ width: `${currentRouteBrief?.progress ?? 0}%` }"></div>
          </div>
          <span class="route-progress-text">
            已完成 <span class="stat-val">{{ currentRouteBrief?.completedCourseCount ?? 0 }}/{{ currentRouteBrief?.courseCount ?? 0 }}</span> 门 · {{ currentRouteBrief?.progress ?? 0 }}%
          </span>
        </div>
      </div>

      <!-- 路线课程 -->
      <div class="route-courses-card">
        <div class="route-courses-header">
          <div class="route-courses-title">📚 路线课程</div>
          <div class="route-courses-tip">共 {{ routeDetail.courses.length }} 门课程，按顺序学习效果更佳</div>
        </div>

        <div v-if="routeDetail.courses.length" class="courses-list">
          <div
            v-for="(course, index) in routeDetail.courses"
            :key="course.routeCourseId"
            class="course-item"
            :class="{ completed: course.completed }"
          >
            <div class="course-order">{{ index + 1 }}</div>
            <div class="course-thumb">
              <img
                v-if="course.coverUrl && !brokenCovers.has(course.routeCourseId)"
                class="thumb-img"
                :src="course.coverUrl"
                alt=""
                referrerpolicy="no-referrer"
                @error="markCoverBroken(course.routeCourseId)"
              />
              <div v-else class="thumb-placeholder">🎬</div>
            </div>
            <div class="course-info">
              <div class="course-title">{{ course.name }}</div>
              <div class="course-meta">
                <span v-if="course.bvid" class="bvid-badge">{{ course.bvid }}</span>
                <span>⏱ {{ formatMinutes(course.durationMinutes ?? 0) }}</span>
              </div>
            </div>
            <div class="course-actions">
              <a
                v-if="course.bvid"
                class="btn-bilibili"
                :href="`https://www.bilibili.com/video/${course.bvid}`"
                target="_blank"
                rel="noopener noreferrer"
              >
                ▶ 去B站学习
              </a>
              <button
                v-if="course.completed"
                type="button"
                class="btn-complete done"
                disabled
              >
                ✓ 已学完
              </button>
              <button
                v-else
                type="button"
                class="btn-complete"
                :disabled="completingIds.has(course.routeCourseId)"
                @click="handleMarkComplete(course)"
              >
                {{ completingIds.has(course.routeCourseId) ? '标记中...' : '标记已学完' }}
              </button>
            </div>
          </div>
        </div>
        <div v-else class="courses-empty">📺 课程筹备中，敬请期待</div>
      </div>
    </div>

    <!-- 空态：未选学科 / 所选学科暂无路线 -->
    <div v-else class="route-empty-hint">
      {{
        selectedSubject && selectedSubject.routeCount === 0
          ? '😅 该学科暂无学习路线，敬请期待'
          : '👆 请选择一个学科方向，查看对应的系统化学习路线'
      }}
    </div>
  </div>
</template>

<style scoped lang="scss">
.routes-page {
  max-width: 1200px;
  margin: 0 auto;
  padding: 0 24px 64px;
  min-height: 60vh;
}

/* ===================== 页头 ===================== */
.page-header {
  padding: 32px 0 8px;
}

.header-inner {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
}

.page-title {
  margin: 0 0 6px;
  font-size: 26px;
}

.page-subtitle {
  margin: 0;
  color: var(--text-secondary);
}

.breadcrumb {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  color: var(--text-secondary);

  a {
    color: var(--text-regular);

    &:hover {
      color: var(--primary-color);
    }
  }
}

.section-heading {
  margin: 24px 0 6px;
  font-size: 18px;
  font-weight: 700;
}

.section-hint {
  margin: 0 0 20px;
  font-size: 13px;
  color: var(--text-secondary);
}

/* ===================== 学科卡片（一排 5 个，R11②） ===================== */
.subject-grid {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 16px;
  margin-bottom: 32px;
}

.subject-card {
  background: var(--bg-white);
  border: 2px solid var(--border-light);
  border-radius: var(--radius-lg);
  padding: 20px 16px;
  cursor: pointer;
  transition: var(--transition);
  text-align: center;

  &:hover {
    border-color: var(--primary-color);
    box-shadow: var(--shadow-sm);
    transform: translateY(-2px);
  }

  &.active {
    border-color: var(--primary-color);
    background: rgba(64, 158, 255, 0.04);
    box-shadow: 0 0 0 3px rgba(64, 158, 255, 0.15);
  }

  /* 无启用路线：弱化展示，仍可点击查看空态（P-R01②） */
  &.no-route {
    opacity: 0.68;
    background: var(--bg-color);
  }
}

.subject-icon {
  font-size: 36px;
  display: block;
  margin-bottom: 8px;
}

.subject-name {
  font-size: 15px;
  font-weight: 600;
  color: var(--text-primary);
  margin-bottom: 4px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.subject-route-count {
  font-size: 12px;
  color: var(--text-secondary);
}

/* ===================== 路线切换 ===================== */
.route-tabs {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 16px;
}

.route-tabs-label {
  font-size: 13px;
  color: var(--text-secondary);
}

.route-tab {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 7px 14px;
  font-size: 13px;
  font-weight: 500;
  color: var(--text-regular);
  background: var(--bg-white);
  border: 1px solid var(--border-light);
  border-radius: var(--radius-round);
  cursor: pointer;
  transition: var(--transition);

  &:hover {
    color: var(--primary-color);
    border-color: var(--primary-color);
  }

  &.active {
    color: #fff;
    background: var(--primary-color);
    border-color: var(--primary-color);
  }
}

.route-tab-progress {
  padding: 1px 8px;
  font-size: 11px;
  border-radius: var(--radius-round);
  background: rgba(64, 158, 255, 0.12);
  color: var(--primary-color);
}

.route-tab.active .route-tab-progress {
  background: rgba(255, 255, 255, 0.25);
  color: #fff;
}

/* ===================== 路线头部 ===================== */
.route-header-card {
  background: var(--bg-white);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  padding: 28px 32px;
  margin-bottom: 28px;
}

.route-title-row {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-bottom: 12px;
  flex-wrap: wrap;
}

.route-subject-icon {
  font-size: 28px;
}

.route-name {
  font-size: 24px;
  font-weight: 700;
  color: var(--text-primary);
}

.route-badge {
  display: inline-flex;
  align-items: center;
  padding: 4px 12px;
  font-size: 13px;
  font-weight: 500;
  background: rgba(64, 158, 255, 0.1);
  color: var(--primary-color);
  border-radius: var(--radius-round);
  white-space: nowrap;
}

.route-desc {
  font-size: 14px;
  color: var(--text-regular);
  line-height: 1.6;
  margin: 0 0 16px;
}

.route-stats {
  display: flex;
  gap: 24px;
  flex-wrap: wrap;
}

.route-stat-item {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  color: var(--text-secondary);

  .stat-val {
    font-weight: 600;
    color: var(--text-primary);
  }
}

.route-progress-row {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 18px;
  padding-top: 16px;
  border-top: 1px solid var(--border-light);
}

.progress-bar {
  flex: 1;
  max-width: 420px;
  height: 8px;
  background: #eef1f5;
  border-radius: var(--radius-round);
  overflow: hidden;
}

.progress-bar-inner {
  height: 100%;
  background: linear-gradient(135deg, var(--primary-color), #79bbff);
  border-radius: inherit;
  transition: width 0.3s ease;
}

.route-progress-text {
  font-size: 13px;
  color: var(--text-secondary);
  white-space: nowrap;

  .stat-val {
    font-weight: 600;
    color: var(--primary-color);
  }
}

/* ===================== 路线课程 ===================== */
.route-courses-card {
  background: var(--bg-white);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  padding: 20px 24px;
  transition: var(--transition);

  &:hover {
    box-shadow: var(--shadow-md);
  }
}

.route-courses-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 4px;
}

.route-courses-title {
  font-size: 16px;
  font-weight: 600;
  color: var(--text-primary);
}

.route-courses-tip {
  font-size: 12px;
  color: var(--text-secondary);
}

.courses-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin-top: 12px;
  padding-top: 12px;
  border-top: 1px solid var(--border-light);
}

.course-item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 12px;
  background: var(--bg-color);
  border-radius: var(--radius-md);
  transition: var(--transition);

  &:hover {
    background: rgba(64, 158, 255, 0.05);
  }

  &.completed {
    background: rgba(103, 194, 58, 0.07);

    .course-order {
      background: rgba(103, 194, 58, 0.15);
      color: #67c23a;
    }

    .course-title {
      color: var(--text-secondary);
    }
  }
}

.course-order {
  width: 26px;
  height: 26px;
  border-radius: 50%;
  background: rgba(64, 158, 255, 0.1);
  color: var(--primary-color);
  font-size: 12px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.course-thumb {
  width: 120px;
  height: 68px;
  border-radius: 6px;
  flex-shrink: 0;
  overflow: hidden;
  background: #e8ecf1;
  display: flex;
  align-items: center;
  justify-content: center;
}

.thumb-img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.thumb-placeholder {
  font-size: 24px;
  color: #c0c4cc;
}

.course-info {
  flex: 1;
  min-width: 0;
}

.course-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--text-primary);
  margin-bottom: 6px;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  line-height: 1.4;
}

.course-meta {
  display: flex;
  align-items: center;
  gap: 12px;
  font-size: 12px;
  color: var(--text-secondary);
  flex-wrap: wrap;
}

.bvid-badge {
  display: inline-block;
  padding: 2px 8px;
  background: rgba(230, 162, 60, 0.1);
  color: #e6a23c;
  border-radius: 4px;
  font-size: 11px;
  font-family: monospace;
}

.course-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}

.btn-bilibili {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 6px 14px;
  font-size: 12px;
  font-weight: 500;
  background: linear-gradient(135deg, #fb7299, #f5728b);
  color: #fff;
  border: none;
  border-radius: var(--radius-round);
  cursor: pointer;
  transition: var(--transition);
  white-space: nowrap;
  text-decoration: none;

  &:hover {
    transform: translateY(-2px);
    box-shadow: 0 4px 12px rgba(251, 114, 153, 0.4);
  }
}

.btn-complete {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 6px 14px;
  font-size: 12px;
  font-weight: 500;
  background: #fff;
  color: var(--primary-color);
  border: 1px solid var(--primary-color);
  border-radius: var(--radius-round);
  cursor: pointer;
  transition: var(--transition);
  white-space: nowrap;

  &:hover:not(:disabled) {
    background: rgba(64, 158, 255, 0.08);
  }

  &.done {
    background: #f4f6f9;
    color: #67c23a;
    border-color: #d9e6c8;
    cursor: default;
  }

  &:disabled:not(.done) {
    opacity: 0.6;
    cursor: not-allowed;
  }
}

.courses-empty {
  padding: 16px;
  text-align: center;
  font-size: 14px;
  color: var(--text-secondary);
  background: var(--bg-color);
  border-radius: var(--radius-md);
  margin-top: 12px;
}

/* ===================== 空态 ===================== */
.route-empty-hint {
  padding: 20px;
  text-align: center;
  font-size: 14px;
  color: var(--text-secondary);
  background: var(--bg-white);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
}

/* ===================== 响应式 ===================== */
@media (max-width: 1200px) {
  .subject-grid {
    grid-template-columns: repeat(4, 1fr);
  }
}

@media (max-width: 1024px) {
  .subject-grid {
    grid-template-columns: repeat(3, 1fr);
  }
}

@media (max-width: 768px) {
  .subject-grid {
    grid-template-columns: repeat(2, 1fr);
    gap: 12px;
  }

  .subject-card {
    padding: 16px 12px;
  }

  .subject-icon {
    font-size: 28px;
  }

  .route-header-card {
    padding: 20px;
  }

  .route-progress-row {
    flex-wrap: wrap;
  }

  .course-item {
    flex-wrap: wrap;
  }

  .course-thumb {
    width: 80px;
    height: 46px;
  }

  .course-actions {
    width: 100%;
    justify-content: flex-end;
  }
}
</style>
