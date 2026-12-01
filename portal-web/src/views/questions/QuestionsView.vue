<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getQuestionDetail, listQuestions, listStages, listSubjects } from '@/api/question'
import type {
  QuestionBrowseDetail,
  QuestionBrowseItem,
  StageBrowseItem,
  SubjectBrowseItem
} from '@/types/question'
import { useUserStore } from '@/store/user'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const loading = ref(false)
const subjects = ref<SubjectBrowseItem[]>([])
const stages = ref<StageBrowseItem[]>([])
const questions = ref<QuestionBrowseItem[]>([])
const total = ref(0)

const currentSubjectId = ref<number | null>(null)
const currentStageId = ref<number | null>(null)

const currentSubject = computed(() =>
  subjects.value.find((subject) => subject.id === currentSubjectId.value) ?? null
)
const currentStage = computed(() =>
  stages.value.find((stage) => stage.id === currentStageId.value) ?? null
)

const filters = reactive({
  type: undefined as number | undefined,
  difficulty: undefined as number | undefined,
  keyword: ''
})
const page = ref(1)
const pageSize = 10

// 解析弹窗
const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<QuestionBrowseDetail | null>(null)
const detailLocked = ref(false)

const typeOptions = [
  { label: '全部', value: undefined },
  { label: '单选', value: 1 },
  { label: '多选', value: 2 },
  { label: '判断', value: 3 },
  { label: '简答', value: 4 }
]
const difficultyOptions = [
  { label: '简单', value: 1 },
  { label: '中等', value: 2 },
  { label: '困难', value: 3 }
]

const typeLabel: Record<number, string> = { 1: '单选', 2: '多选', 3: '判断', 4: '简答' }
const difficultyLabel: Record<number, string> = { 1: '简单', 2: '中等', 3: '困难' }
const difficultyClass: Record<number, string> = {
  1: 'difficulty-easy',
  2: 'difficulty-medium',
  3: 'difficulty-hard'
}

onMounted(async () => {
  loading.value = true
  try {
    subjects.value = await listSubjects()
    // 支持从首页热门阶段带参进入
    const querySubjectId = Number(route.query.subjectId) || null
    const queryStageId = Number(route.query.stageId) || null
    const first = subjects.value[0]
    if (querySubjectId) {
      await selectSubject(querySubjectId, queryStageId)
    } else if (first) {
      await selectSubject(first.id)
    }
  } finally {
    loading.value = false
  }
})

async function selectSubject(subjectId: number, enterStageId?: number | null) {
  currentSubjectId.value = subjectId
  currentStageId.value = null
  stages.value = await listStages(subjectId)
  if (enterStageId) {
    await viewStage(enterStageId)
  }
}

async function viewStage(stageId: number) {
  currentStageId.value = stageId
  page.value = 1
  await loadQuestions()
}

function backToStages() {
  currentStageId.value = null
}

async function loadQuestions() {
  if (currentStageId.value == null) return
  loading.value = true
  try {
    const result = await listQuestions({
      stageId: currentStageId.value,
      type: filters.type,
      difficulty: filters.difficulty,
      keyword: filters.keyword.trim() || undefined,
      page: page.value,
      pageSize
    })
    questions.value = result.list
    total.value = result.total
  } finally {
    loading.value = false
  }
}

function applyFilter() {
  page.value = 1
  loadQuestions()
}

function changePage(next: number) {
  const maxPage = Math.max(1, Math.ceil(total.value / pageSize))
  if (next < 1 || next > maxPage || next === page.value) return
  page.value = next
  loadQuestions()
}

function startStagePractice(stage: StageBrowseItem) {
  router.push({
    path: '/practice',
    query: { subjectId: currentSubjectId.value ?? undefined, stageId: stage.id }
  })
}

function startQuestionPractice(question: QuestionBrowseItem) {
  router.push({ path: '/practice', query: { questionId: question.id } })
}

/** 查看解析（P-B04）：登录后返回答案与解析，游客展示登录引导 */
async function viewAnalysis(question: QuestionBrowseItem) {
  detailVisible.value = true
  detailLoading.value = true
  detailLocked.value = false
  detail.value = null
  try {
    detail.value = await getQuestionDetail(question.id, true)
  } catch (error) {
    if ((error as { code?: number }).code === 10001) {
      detailLocked.value = true
    } else {
      detailVisible.value = false
      ElMessage.error('题目详情加载失败')
    }
  } finally {
    detailLoading.value = false
  }
}
</script>

<template>
  <div class="questions-page" v-loading="loading">
    <!-- 页头 -->
    <div class="page-header">
      <div class="header-inner">
        <div>
          <h1 class="page-title">题库中心</h1>
          <p class="page-subtitle">海量精选面试题，助你轻松备战</p>
        </div>
        <div class="breadcrumb">
          <router-link to="/">首页</router-link>
          <span>/</span>
          <span>题库</span>
        </div>
      </div>
    </div>

    <div class="layout-sidebar">
      <!-- 侧边栏：学科菜单 -->
      <aside class="sidebar">
        <div class="sidebar-card">
          <h3 class="sidebar-title">学科</h3>
          <div class="sidebar-menu">
            <div
              v-for="subject in subjects"
              :key="subject.id"
              class="sidebar-menu-item"
              :class="{ active: subject.id === currentSubjectId }"
              @click="selectSubject(subject.id)"
            >
              <span class="icon">{{ subject.name.slice(0, 1) }}</span>
              <span class="name">{{ subject.name }}</span>
              <span class="count">{{ subject.stageCount }}</span>
            </div>
          </div>
        </div>
      </aside>

      <!-- 主区域 -->
      <div class="main-area">
        <!-- 视图一：阶段列表 -->
        <template v-if="!currentStageId">
          <div v-if="currentSubject" class="view-header">
            <div class="view-head-left">
              <span class="view-icon">{{ currentSubject.name.slice(0, 1) }}</span>
              <div>
                <div class="view-title">{{ currentSubject.name }}</div>
                <div class="view-subtitle">{{ currentSubject.description || '' }}</div>
              </div>
            </div>
            <span class="view-count">共 {{ stages.length }} 个阶段</span>
          </div>

          <div v-if="stages.length" class="stage-list">
            <div v-for="stage in stages" :key="stage.id" class="stage-item">
              <div class="stage-info">
                <span class="stage-icon">📁</span>
                <div>
                  <div class="stage-name">{{ stage.name }}</div>
                  <div class="stage-count">共 {{ stage.questionCount }} 题</div>
                </div>
              </div>
              <div class="stage-actions">
                <button class="ghost-btn" @click="viewStage(stage.id)">查看题目</button>
                <button class="primary-btn" @click="startStagePractice(stage)">开始练习</button>
              </div>
            </div>
          </div>
          <div v-else class="empty-state">
            <div class="empty-icon">📭</div>
            <div class="empty-text">该学科暂无阶段，题目正在录入中</div>
          </div>
        </template>

        <!-- 视图二：题目列表 -->
        <template v-else>
          <div class="catalog-bar">
            <button class="back-btn" @click="backToStages">‹ 返回阶段列表</button>
            <span class="catalog-path">
              {{ currentSubject?.name }} / <strong>{{ currentStage?.name }}</strong>
            </span>
          </div>

          <!-- 工具栏 -->
          <div class="toolbar">
            <div class="filter-group">
              <button
                v-for="option in typeOptions"
                :key="option.label"
                class="filter-btn"
                :class="{ active: filters.type === option.value }"
                @click="filters.type = option.value; applyFilter()"
              >
                {{ option.label }}
              </button>
            </div>
            <div class="toolbar-right">
              <div class="filter-group">
                <button
                  v-for="option in difficultyOptions"
                  :key="option.label"
                  class="filter-btn"
                  :class="{ active: filters.difficulty === option.value }"
                  @click="filters.difficulty = filters.difficulty === option.value ? undefined : option.value; applyFilter()"
                >
                  {{ option.label }}
                </button>
              </div>
              <div class="search-box">
                <span class="search-icon">🔍</span>
                <input
                  v-model="filters.keyword"
                  type="text"
                  placeholder="搜索题目关键词..."
                  @keyup.enter="applyFilter"
                />
                <button class="search-action" @click="applyFilter">搜索</button>
              </div>
            </div>
          </div>

          <!-- 题目列表 -->
          <div v-if="questions.length" class="question-list">
            <div v-for="(question, index) in questions" :key="question.id" class="question-card">
              <div class="question-header">
                <div>
                  <div class="question-number">第 {{ (page - 1) * pageSize + index + 1 }} 题</div>
                  <div class="question-subject">{{ question.subjectName }}</div>
                </div>
                <div class="question-badges">
                  <span class="badge badge-primary">{{ typeLabel[question.type] }}</span>
                  <span class="badge" :class="difficultyClass[question.difficulty]">
                    {{ difficultyLabel[question.difficulty] }}
                  </span>
                </div>
              </div>
              <div class="question-content">{{ question.content }}</div>
              <div class="question-meta">
                <div class="meta-item">
                  <span class="icon">📁</span>
                  <span>{{ question.stageName }}</span>
                </div>
                <div class="meta-item">
                  <span class="icon">👥</span>
                  <span>{{ question.doneCount }} 人做过</span>
                </div>
                <div class="meta-item">
                  <span class="icon">✓</span>
                  <span>正确率 {{ question.accuracyRate == null ? '—' : `${question.accuracyRate}%` }}</span>
                </div>
                <div v-if="question.tags" class="question-tags">
                  <span v-for="tag in question.tags.split(',')" :key="tag" class="tag">{{ tag.trim() }}</span>
                </div>
              </div>
              <div class="question-actions">
                <button class="ghost-btn" @click="viewAnalysis(question)">查看解析</button>
                <button class="primary-btn" @click="startQuestionPractice(question)">开始练习</button>
              </div>
            </div>
          </div>
          <div v-else class="empty-state">
            <div class="empty-icon">📝</div>
            <div class="empty-text">该阶段暂无题目，题目正在录入中</div>
          </div>

          <!-- 分页 -->
          <div class="pagination-wrapper">
            <div class="pagination-info">共 {{ total }} 道题目</div>
            <div class="pagination">
              <button class="pagination-item" :disabled="page <= 1" @click="changePage(page - 1)">‹</button>
              <button class="pagination-item active">{{ page }}</button>
              <button
                class="pagination-item"
                :disabled="page >= Math.ceil(total / pageSize)"
                @click="changePage(page + 1)"
              >
                ›
              </button>
            </div>
          </div>
        </template>
      </div>
    </div>

    <!-- 解析弹窗 -->
    <el-dialog v-model="detailVisible" title="题目解析" width="640px">
      <div v-loading="detailLoading" class="detail-body">
        <template v-if="detail">
          <div class="detail-badges">
            <span class="badge badge-primary">{{ typeLabel[detail.type] }}</span>
            <span class="badge" :class="difficultyClass[detail.difficulty]">
              {{ difficultyLabel[detail.difficulty] }}
            </span>
          </div>
          <div class="detail-content">{{ detail.content }}</div>
          <div v-if="detail.options.length" class="detail-options">
            <div v-for="option in detail.options" :key="option.key" class="detail-option">
              <span class="option-key">{{ option.key }}</span>
              <span>{{ option.text }}</span>
            </div>
          </div>
          <template v-if="detail.answer != null">
            <div class="detail-section">
              <div class="detail-section-title">✅ 正确答案</div>
              <div class="detail-section-body">{{ detail.answer }}</div>
            </div>
            <div class="detail-section">
              <div class="detail-section-title">📝 答案解析</div>
              <div class="detail-section-body">{{ detail.analysis || '暂无解析' }}</div>
            </div>
          </template>
        </template>
        <div v-else-if="detailLocked" class="login-guide">
          <p>登录后可查看答案与解析</p>
          <el-button type="primary" round @click="router.push('/login')">去登录</el-button>
        </div>
      </div>
    </el-dialog>
  </div>
</template>

<style scoped lang="scss">
.questions-page {
  max-width: 1200px;
  margin: 0 auto;
  padding: 0 24px 64px;
  min-height: 60vh;
}

.page-header {
  padding: 32px 0 20px;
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

/* ===================== 布局 ===================== */
.layout-sidebar {
  display: grid;
  grid-template-columns: 220px minmax(0, 1fr);
  gap: 24px;
  align-items: start;
}

.sidebar-card {
  background: var(--bg-white);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  padding: 16px;
  position: sticky;
  top: 88px;
}

.sidebar-title {
  margin: 0 0 12px;
  font-size: 15px;
}

.sidebar-menu {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.sidebar-menu-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 10px;
  border-radius: var(--radius-md);
  cursor: pointer;
  font-size: 13px;
  color: var(--text-regular);
  transition: var(--transition);

  &:hover {
    background: var(--bg-color);
    color: var(--primary-color);
  }

  &.active {
    background: #ecf5ff;
    color: var(--primary-color);
    font-weight: 600;
  }

  .icon {
    width: 24px;
    height: 24px;
    border-radius: 6px;
    background: var(--brand-gradient);
    color: #fff;
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 12px;
    flex-shrink: 0;
  }

  .name {
    flex: 1;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .count {
    font-size: 11px;
    color: var(--text-secondary);
    background: var(--bg-color);
    border-radius: var(--radius-round);
    padding: 1px 8px;
  }
}

.main-area {
  min-width: 0;
}

/* ===================== 阶段视图 ===================== */
.view-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  background: var(--bg-white);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  padding: 20px 24px;
  margin-bottom: 16px;
}

.view-head-left {
  display: flex;
  align-items: center;
  gap: 14px;
}

.view-icon {
  width: 52px;
  height: 52px;
  border-radius: 14px;
  background: var(--brand-gradient);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 22px;
  font-weight: 700;
}

.view-title {
  font-size: 18px;
  font-weight: 700;
}

.view-subtitle {
  font-size: 13px;
  color: var(--text-secondary);
  margin-top: 2px;
}

.view-count {
  font-size: 13px;
  color: var(--text-secondary);
  white-space: nowrap;
}

.stage-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.stage-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  background: var(--bg-white);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  padding: 18px 24px;
  transition: var(--transition);

  &:hover {
    box-shadow: var(--shadow-md);
  }
}

.stage-info {
  display: flex;
  align-items: center;
  gap: 14px;
  min-width: 0;
}

.stage-icon {
  width: 44px;
  height: 44px;
  border-radius: 12px;
  background: #ecf5ff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 20px;
  flex-shrink: 0;
}

.stage-name {
  font-size: 15px;
  font-weight: 600;
}

.stage-count {
  font-size: 12px;
  color: var(--text-secondary);
  margin-top: 2px;
}

.stage-actions {
  display: flex;
  gap: 8px;
  flex-shrink: 0;
}

/* ===================== 工具栏 ===================== */
.catalog-bar {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 14px;
}

.back-btn {
  border: none;
  background: var(--bg-white);
  box-shadow: var(--shadow-sm);
  border-radius: var(--radius-round);
  padding: 8px 16px;
  font-size: 13px;
  color: var(--text-regular);
  cursor: pointer;

  &:hover {
    color: var(--primary-color);
  }
}

.catalog-path {
  font-size: 13px;
  color: var(--text-secondary);
}

.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  background: var(--bg-white);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  padding: 12px 16px;
  margin-bottom: 16px;
}

.toolbar-right {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.filter-group {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
}

.filter-btn {
  border: 1px solid var(--border-light);
  background: var(--bg-white);
  border-radius: var(--radius-round);
  padding: 6px 14px;
  font-size: 12px;
  color: var(--text-regular);
  cursor: pointer;
  transition: var(--transition);

  &:hover {
    color: var(--primary-color);
    border-color: var(--primary-color);
  }

  &.active {
    background: var(--primary-color);
    border-color: var(--primary-color);
    color: #fff;
  }
}

.search-box {
  display: flex;
  align-items: center;
  gap: 6px;
  border: 1px solid var(--border-light);
  border-radius: var(--radius-round);
  padding: 4px 6px 4px 12px;
  background: var(--bg-white);

  input {
    border: none;
    outline: none;
    font-size: 12px;
    width: 150px;
    background: transparent;
  }
}

.search-icon {
  font-size: 12px;
}

.search-action {
  border: none;
  background: var(--primary-color);
  color: #fff;
  border-radius: var(--radius-round);
  padding: 5px 12px;
  font-size: 12px;
  cursor: pointer;
}

/* ===================== 题目卡 ===================== */
.question-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.question-card {
  background: var(--bg-white);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  padding: 20px 24px;
  transition: var(--transition);

  &:hover {
    box-shadow: var(--shadow-md);
  }
}

.question-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 10px;
}

.question-number {
  font-size: 13px;
  font-weight: 700;
  color: var(--primary-color);
}

.question-subject {
  font-size: 12px;
  color: var(--text-secondary);
  margin-top: 2px;
}

.question-badges {
  display: flex;
  gap: 6px;
}

.badge {
  display: inline-block;
  padding: 2px 10px;
  border-radius: var(--radius-round);
  font-size: 11px;

  &.badge-primary {
    background: #ecf5ff;
    color: var(--primary-color);
  }

  &.difficulty-easy {
    background: rgba(103, 194, 58, 0.12);
    color: #67c23a;
  }

  &.difficulty-medium {
    background: rgba(230, 162, 60, 0.12);
    color: #e6a23c;
  }

  &.difficulty-hard {
    background: rgba(245, 108, 108, 0.12);
    color: #f56c6c;
  }
}

.question-content {
  font-size: 14px;
  line-height: 1.7;
  color: var(--text-primary);
  margin-bottom: 12px;
  display: -webkit-box;
  -webkit-line-clamp: 3;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.question-meta {
  display: flex;
  align-items: center;
  gap: 16px;
  flex-wrap: wrap;
  font-size: 12px;
  color: var(--text-secondary);
  margin-bottom: 14px;
}

.meta-item {
  display: flex;
  align-items: center;
  gap: 4px;
}

.question-tags {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
}

.tag {
  background: var(--bg-color);
  border-radius: var(--radius-round);
  padding: 2px 10px;
  font-size: 11px;
  color: var(--text-secondary);
}

.question-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}

/* ===================== 按钮 ===================== */
.primary-btn {
  padding: 8px 20px;
  border: none;
  border-radius: var(--radius-md);
  background: var(--primary-color);
  color: #fff;
  font-size: 13px;
  cursor: pointer;
  transition: var(--transition);

  &:hover {
    background: var(--primary-dark);
  }
}

.ghost-btn {
  padding: 8px 20px;
  border: 1px solid var(--border-color);
  border-radius: var(--radius-md);
  background: #fff;
  color: var(--text-regular);
  font-size: 13px;
  cursor: pointer;
  transition: var(--transition);

  &:hover {
    color: var(--primary-color);
    border-color: var(--primary-color);
  }
}

/* ===================== 空态 / 分页 ===================== */
.empty-state {
  text-align: center;
  padding: 56px 0;
  color: var(--text-secondary);
  background: var(--bg-white);
  border-radius: var(--radius-lg);
}

.empty-icon {
  font-size: 42px;
  margin-bottom: 10px;
}

.empty-text {
  font-size: 14px;
}

.pagination-wrapper {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 18px;
}

.pagination-info {
  font-size: 13px;
  color: var(--text-secondary);
}

.pagination {
  display: flex;
  gap: 6px;
}

.pagination-item {
  min-width: 32px;
  height: 32px;
  border: 1px solid var(--border-light);
  border-radius: var(--radius-md);
  background: var(--bg-white);
  color: var(--text-regular);
  font-size: 13px;
  cursor: pointer;

  &.active {
    background: var(--primary-color);
    border-color: var(--primary-color);
    color: #fff;
  }

  &:disabled {
    opacity: 0.5;
    cursor: not-allowed;
  }
}

/* ===================== 解析弹窗 ===================== */
.detail-body {
  min-height: 120px;
}

.detail-badges {
  display: flex;
  gap: 6px;
  margin-bottom: 12px;
}

.detail-content {
  font-size: 15px;
  line-height: 1.8;
  margin-bottom: 14px;
}

.detail-options {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-bottom: 14px;
}

.detail-option {
  display: flex;
  gap: 10px;
  padding: 10px 12px;
  background: var(--bg-color);
  border-radius: var(--radius-md);
  font-size: 14px;
}

.option-key {
  font-weight: 700;
  color: var(--primary-color);
}

.detail-section {
  margin-top: 12px;
  padding-top: 12px;
  border-top: 1px solid var(--border-light);
}

.detail-section-title {
  font-size: 13px;
  font-weight: 600;
  margin-bottom: 6px;
}

.detail-section-body {
  font-size: 14px;
  color: var(--text-regular);
  line-height: 1.8;
  white-space: pre-wrap;
}

.login-guide {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 14px;
  padding: 32px 0;
  color: var(--text-secondary);

  p {
    margin: 0;
  }
}

/* ===================== 响应式 ===================== */
@media (max-width: 900px) {
  .layout-sidebar {
    grid-template-columns: 1fr;
  }

  .sidebar-card {
    position: static;
  }

  .sidebar-menu {
    flex-direction: row;
    overflow-x: auto;
    gap: 8px;
  }

  .sidebar-menu-item {
    white-space: nowrap;
  }
}
</style>
