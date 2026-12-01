<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { submitPractice } from '@/api/practice'
import {
  getWrongStats,
  listWrongQuestions,
  markWrongMastered,
  removeWrong,
  startWrongRedo
} from '@/api/wrong'
import type { PracticeQuestion, PracticeResultItem } from '@/types/question'
import type { WrongQuestionItem, WrongStats } from '@/types/wrong'

const OPTION_KEYS = ['A', 'B', 'C', 'D', 'E', 'F']

// ===================== 浏览模式状态 =====================
const loading = ref(false)
const stats = ref<WrongStats | null>(null)
const items = ref<WrongQuestionItem[]>([])
const total = ref(0)
const page = ref(1)
const pageSize = 10
const selectedIds = ref(new Set<number>())

const filters = reactive({
  status: undefined as number | undefined,
  type: undefined as number | undefined,
  days: undefined as number | undefined,
  sort: 'recent' as 'recent' | 'count'
})

// ===================== 重做模式状态 =====================
const mode = ref<'browse' | 'retry'>('browse')
const retryQuestions = ref<PracticeQuestion[]>([])
const retryWrongItems = ref<WrongQuestionItem[]>([])
const retryPracticeId = ref('')
const retryIndex = ref(0)
const retrySelectedKeys = ref<string[]>([])
const retrySubmitted = ref(false)
const retryResult = ref<PracticeResultItem | null>(null)
const retrySubmitting = ref(false)
const retryEmpty = ref(false)

const currentRetryQuestion = computed(() => retryQuestions.value[retryIndex.value] ?? null)
const currentRetryWrong = computed(() => retryWrongItems.value[retryIndex.value] ?? null)

const typeLabel: Record<number, string> = { 1: '单选', 2: '多选', 3: '判断', 4: '简答' }

onMounted(refresh)

// ===================== 浏览：加载 =====================

async function refresh() {
  loading.value = true
  try {
    const [statsResult, listResult] = await Promise.all([
      getWrongStats(),
      listWrongQuestions({
        status: filters.status,
        type: filters.type,
        days: filters.days,
        sort: filters.sort,
        page: page.value,
        pageSize
      })
    ])
    stats.value = statsResult
    items.value = listResult.list
    total.value = listResult.total
  } finally {
    loading.value = false
  }
}

function applyFilter() {
  page.value = 1
  selectedIds.value = new Set()
  refresh()
}

function changePage(next: number) {
  const maxPage = Math.max(1, Math.ceil(total.value / pageSize))
  if (next < 1 || next > maxPage || next === page.value) return
  page.value = next
  selectedIds.value = new Set()
  refresh()
}

// ===================== 浏览：卡片操作 =====================

function toggleSelection(id: number, checked: boolean) {
  if (checked) {
    selectedIds.value.add(id)
  } else {
    selectedIds.value.delete(id)
  }
}

function clearSelection() {
  selectedIds.value = new Set()
}

async function markMastered(item: WrongQuestionItem) {
  try {
    await ElMessageBox.confirm('确定将该错题标记为已掌握吗？', '标记已掌握', {
      confirmButtonText: '确定',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  await markWrongMastered(item.id)
  ElMessage.success('已标记为已掌握')
  refresh()
}

async function removeItem(item: WrongQuestionItem) {
  try {
    await ElMessageBox.confirm('确定移除该错题吗？移除后不再出现在错题本。', '移除错题', {
      confirmButtonText: '确定',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  await removeWrong(item.id)
  ElMessage.success('已移除')
  refresh()
}

async function batchMastered() {
  const ids = [...selectedIds.value]
  if (ids.length === 0) return
  try {
    await ElMessageBox.confirm(`确定批量标记已掌握这 ${ids.length} 道错题吗？`, '批量标记已掌握', {
      confirmButtonText: '确定',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  await Promise.all(ids.map((id) => markWrongMastered(id)))
  ElMessage.success('批量标记完成')
  clearSelection()
  refresh()
}

async function batchRemove() {
  const ids = [...selectedIds.value]
  if (ids.length === 0) return
  try {
    await ElMessageBox.confirm(`确定批量移除这 ${ids.length} 道错题吗？`, '批量移除', {
      confirmButtonText: '确定',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  await Promise.all(ids.map((id) => removeWrong(id)))
  ElMessage.success('批量移除完成')
  clearSelection()
  refresh()
}

// ===================== 重做模式 =====================

/** 错题对照表（跨页取「你的答案/正确答案」展示数据） */
async function loadWrongLookup(): Promise<Map<number, WrongQuestionItem>> {
  const pool = await listWrongQuestions({ pageSize: 100, sort: 'recent' })
  return new Map(pool.list.map((item) => [item.questionId, item]))
}

/** Top3 点入：定位该题的错题记录后单题重做 */
async function redoByQuestion(questionId: number) {
  const lookup = await loadWrongLookup()
  const wrong = lookup.get(questionId)
  if (wrong) {
    await enterRetry([wrong.id], lookup)
  } else {
    await enterRetry([])
  }
}

/** 进入重做：ids 为空 = 全部待复习；单题重做传 [id] */
async function enterRetry(ids: number[], lookup?: Map<number, WrongQuestionItem>) {
  try {
    const result = await startWrongRedo(ids)
    const map = lookup ?? (await loadWrongLookup())
    retryQuestions.value = result.questions
    retryWrongItems.value = result.questions.map(
      (question) =>
        map.get(question.id) ??
        ({
          id: 0,
          questionId: question.id,
          type: question.type,
          content: question.content,
          options: question.options,
          correctAnswer: null,
          userAnswer: null,
          analysis: null,
          errorCount: 0,
          correctedCount: 0,
          status: 1,
          lastWrongAt: null,
          subjectName: null,
          stageName: null
        } as WrongQuestionItem)
    )
    retryPracticeId.value = result.practiceId || crypto.randomUUID()
    retryIndex.value = 0
    retryEmpty.value = retryQuestions.value.length === 0
    resetRetryQuestion()
    mode.value = 'retry'
    clearSelection()
  } catch (error) {
    if ((error as { code?: number }).code === 20009) {
      retryQuestions.value = []
      retryEmpty.value = true
      mode.value = 'retry'
    }
  }
}

function exitRetry() {
  mode.value = 'browse'
  refresh()
}

function resetRetryQuestion() {
  retrySelectedKeys.value = []
  retrySubmitted.value = false
  retryResult.value = null
}

function navigateRetry(step: number) {
  const next = retryIndex.value + step
  if (next < 0 || next >= retryQuestions.value.length) return
  retryIndex.value = next
  resetRetryQuestion()
}

function selectRetryKey(key: string) {
  const question = currentRetryQuestion.value
  if (!question || retrySubmitted.value) return
  if (question.type === 2) {
    const index = retrySelectedKeys.value.indexOf(key)
    if (index >= 0) {
      retrySelectedKeys.value.splice(index, 1)
    } else {
      retrySelectedKeys.value.push(key)
    }
    retrySelectedKeys.value.sort()
  } else {
    retrySelectedKeys.value = [key]
  }
}

const isRetryShort = computed(() => currentRetryQuestion.value?.type === 4)

/** 无选项可答题：简答（原型口径：请自行复习）与选项缺失的客观题 */
const retryReadonly = computed(() => {
  const question = currentRetryQuestion.value
  if (!question) return true
  if (question.type === 4) return true
  return question.type !== 3 && question.options.length === 0
})

async function submitRetryAnswer() {
  const question = currentRetryQuestion.value
  if (!question || retrySubmitted.value || retrySubmitting.value) return
  if (retrySelectedKeys.value.length === 0) {
    ElMessage.warning('请先选择一个答案')
    return
  }

  retrySubmitting.value = true
  try {
    const answer =
      question.type === 3 ? retrySelectedKeys.value[0] : retrySelectedKeys.value.join('')
    const result = await submitPractice(retryPracticeId.value, {
      answers: [{ questionId: question.id, answer }],
      mode: 1
    })
    retryResult.value = result.results[0]
    retrySubmitted.value = true

    // 本地镜像服务端的错题记账（P-P02 upsert），刷新浏览态即与服务端一致
    const wrong = currentRetryWrong.value
    if (wrong && retryResult.value) {
      if (retryResult.value.isCorrect) {
        wrong.correctedCount += 1
        if (wrong.correctedCount >= 3) {
          wrong.status = 2
          ElMessage.success('连续纠正 3 次，已自动标记为已掌握！')
        }
      } else {
        wrong.errorCount += 1
        wrong.correctedCount = 0
      }
    }
  } finally {
    retrySubmitting.value = false
  }
}

// ===================== 展示辅助 =====================

function levelOf(item: WrongQuestionItem): 'high' | 'medium' | 'low' {
  return item.errorCount >= 3 ? 'high' : item.errorCount >= 2 ? 'medium' : 'low'
}

function levelLabel(item: WrongQuestionItem): string {
  return item.errorCount >= 3 ? '高频易错' : item.errorCount >= 2 ? '多次错误' : '偶尔错误'
}

function formatAnswer(value: string | null, type: number): string {
  if (value == null || value === '') return '—'
  if (type === 2) {
    return value
      .split('')
      .filter((ch) => OPTION_KEYS.includes(ch.toUpperCase()))
      .join('、')
  }
  return value
}

function optionKeyText(key: string, question: PracticeQuestion): string {
  const option = question.options.find((item) => item.key === key)
  return option ? `${key}. ${option.text}` : key
}

function retryCorrectKeys(): string[] {
  const result = retryResult.value
  const question = currentRetryQuestion.value
  if (!result || !question) return []
  if (question.type === 3) {
    return result.answer === '正确' ? ['正确'] : ['错误']
  }
  return result.answer.split('').filter((ch) => OPTION_KEYS.includes(ch.toUpperCase()))
}

function retryOptionClass(key: string): string {
  if (!retrySubmitted.value) {
    return retrySelectedKeys.value.includes(key) ? 'selected' : ''
  }
  const correctKeys = retryCorrectKeys()
  if (correctKeys.includes(key)) return 'correct'
  return retrySelectedKeys.value.includes(key) ? 'wrong' : ''
}

function formatDate(value: string | null): string {
  return value ? value.slice(0, 10) : '—'
}
</script>

<template>
  <div class="wrongbook-page" v-loading="loading">
    <!-- 页头 -->
    <div class="page-header">
      <div class="header-inner">
        <div>
          <h1 class="page-title">我的错题本</h1>
          <p class="page-subtitle">记录错题，针对性复习，攻克薄弱点</p>
        </div>
        <div class="breadcrumb">
          <router-link to="/">首页</router-link>
          <span>/</span>
          <span>错题本</span>
        </div>
      </div>
    </div>

    <!-- 模式切换 -->
    <div class="segmented-control">
      <button class="seg-option" :class="{ active: mode === 'browse' }" @click="exitRetry()">浏览模式</button>
      <button class="seg-option" :class="{ active: mode === 'retry' }" @click="enterRetry([])">重做模式</button>
    </div>

    <!-- ===================== 浏览模式 ===================== -->
    <template v-if="mode === 'browse'">
      <!-- 统计卡 -->
      <div v-if="stats" class="stats-grid">
        <div class="stat-card">
          <div class="stat-value">{{ stats.total }}</div>
          <div class="stat-label">错题总数</div>
        </div>
        <div class="stat-card">
          <div class="stat-value warn">{{ stats.toReviewCount }}</div>
          <div class="stat-label">待复习</div>
        </div>
        <div class="stat-card">
          <div class="stat-value ok">{{ stats.masteredCount }}</div>
          <div class="stat-label">已掌握</div>
        </div>
        <div class="stat-card">
          <div class="stat-value primary">{{ stats.masteryRate }}%</div>
          <div class="stat-label">掌握率</div>
        </div>
      </div>

      <!-- 高频错题 Top3 -->
      <div v-if="stats?.top3.length" class="top3-card">
        <div class="top3-title">🔥 高频错题 Top3</div>
        <div class="top3-list">
          <div
            v-for="item in stats.top3"
            :key="item.questionId"
            class="top3-item"
            @click="redoByQuestion(item.questionId)"
          >
            <span class="top3-rank">❌</span>
            <span class="top3-content">{{ item.content }}</span>
            <span class="top3-count">{{ item.errorCount }} 次</span>
          </div>
        </div>
      </div>

      <!-- 筛选栏 -->
      <div class="filter-bar">
        <div class="filter-group">
          <span class="filter-label">状态</span>
          <select v-model="filters.status" @change="applyFilter">
            <option :value="undefined">全部</option>
            <option :value="1">待复习</option>
            <option :value="2">已掌握</option>
          </select>
        </div>
        <div class="filter-group">
          <span class="filter-label">分类</span>
          <select v-model="filters.type" @change="applyFilter">
            <option :value="undefined">全部</option>
            <option :value="1">单选</option>
            <option :value="2">多选</option>
            <option :value="3">判断</option>
            <option :value="4">简答</option>
          </select>
        </div>
        <div class="filter-group">
          <span class="filter-label">时间</span>
          <select v-model="filters.days" @change="applyFilter">
            <option :value="undefined">全部</option>
            <option :value="7">近 7 天</option>
            <option :value="30">近 30 天</option>
          </select>
        </div>
        <div class="filter-group">
          <span class="filter-label">排序</span>
          <select v-model="filters.sort" @change="applyFilter">
            <option value="recent">最近答错</option>
            <option value="count">错误次数</option>
          </select>
        </div>
      </div>

      <!-- 错题列表 -->
      <div v-if="items.length" class="wrong-list">
        <div
          v-for="item in items"
          :key="item.id"
          class="wrong-card"
          :class="{ 'mastered-card': item.status === 2 }"
        >
          <div class="checkbox-wrapper">
            <input
              type="checkbox"
              :checked="selectedIds.has(item.id)"
              @change="toggleSelection(item.id, ($event.target as HTMLInputElement).checked)"
            />
          </div>
          <div class="card-body">
            <!-- 错误等级 + 纠正进度 -->
            <div class="progress-indicator">
              <span class="wrong-count-badge" :class="`badge-${levelOf(item)}`">
                ❌ {{ item.errorCount }}次 · {{ levelLabel(item) }}
              </span>
              <div class="progress-bar-track">
                <div
                  class="progress-bar-fill"
                  :class="`fill-${levelOf(item)}`"
                  :style="{ width: `${(Math.min(item.correctedCount, 3) / 3) * 100}%` }"
                ></div>
              </div>
              <span class="progress-text">已纠正 {{ Math.min(item.correctedCount, 3) }}/3 次</span>
            </div>

            <div class="wrong-question">
              <span v-if="item.status === 2">✅ </span>{{ item.content }}
            </div>
            <div class="wrong-meta">
              <span v-if="item.stageName">📁 {{ item.stageName }}</span>
              <span v-else-if="item.subjectName">📁 {{ item.subjectName }}</span>
              <span>📅 {{ formatDate(item.lastWrongAt) }}</span>
              <span class="type-tag">{{ typeLabel[item.type] }}</span>
            </div>

            <div class="wrong-answer">
              <div class="answer-label">你的答案</div>
              <div class="answer-content your">{{ formatAnswer(item.userAnswer, item.type) }}</div>
            </div>
            <div class="wrong-answer">
              <div class="answer-label">正确答案</div>
              <div class="answer-content correct">{{ formatAnswer(item.correctAnswer, item.type) }}</div>
            </div>

            <div class="wrong-actions">
              <button class="primary-btn sm" @click="enterRetry([item.id])">重新做题</button>
              <button
                v-if="item.status === 1"
                class="ghost-btn sm"
                @click="markMastered(item)"
              >
                标记已掌握
              </button>
              <button class="ghost-btn sm" @click="removeItem(item)">移除错题</button>
            </div>
          </div>
        </div>
      </div>
      <div v-else class="empty-state">
        <div class="empty-icon">🎉</div>
        <p class="empty-title">暂无错题</p>
        <p class="empty-text">继续加油，目前没有符合条件的错题记录</p>
      </div>

      <!-- 分页 -->
      <div v-if="total > pageSize" class="pagination-wrapper">
        <div class="pagination-info">共 {{ total }} 道错题</div>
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

    <!-- ===================== 重做模式 ===================== -->
    <template v-else>
      <div class="retry-panel">
        <!-- 空态 -->
        <div v-if="retryEmpty" class="empty-state">
          <div class="empty-icon">🎉</div>
          <p class="empty-title">没有待复习的错题</p>
          <p class="empty-text">所有错题都已完成复习，真棒！</p>
          <button class="primary-btn" @click="exitRetry">返回浏览</button>
        </div>

        <template v-else-if="currentRetryQuestion">
          <div class="retry-progress-header">
            <div class="retry-progress-label">错题重做练习</div>
            <div class="retry-counter">第 {{ retryIndex + 1 }}/{{ retryQuestions.length }} 题</div>
          </div>

          <div class="retry-question">
            <span class="type-tag">{{ typeLabel[currentRetryQuestion.type] }}</span>
            {{ currentRetryQuestion.content }}
          </div>

          <!-- 可答题：选项 -->
          <div v-if="!retryReadonly" class="retry-options">
            <template v-if="currentRetryQuestion.type === 3">
              <div
                v-for="key in ['正确', '错误']"
                :key="key"
                class="retry-option"
                :class="retryOptionClass(key)"
                @click="selectRetryKey(key)"
              >
                <div class="option-marker">{{ key === '正确' ? '✓' : '✕' }}</div>
                <div class="option-content">{{ key }}</div>
              </div>
            </template>
            <template v-else>
              <div
                v-for="(option, index) in currentRetryQuestion.options"
                :key="option.key"
                class="retry-option"
                :class="retryOptionClass(option.key)"
                @click="selectRetryKey(option.key)"
              >
                <div class="option-marker">{{ OPTION_KEYS[index] }}</div>
                <div class="option-content">{{ option.text }}</div>
              </div>
            </template>
          </div>

          <!-- 无选项题：自行复习（原型口径） -->
          <div v-else class="retry-readonly">
            <p>此题暂无可选的答题选项，请自行复习</p>
            <div class="readonly-answer">
              <div class="answer-label">正确答案：</div>
              <div class="answer-content correct">
                {{ currentRetryWrong?.correctAnswer ?? currentRetryWrong?.userAnswer ?? '—' }}
              </div>
            </div>
          </div>

          <!-- 提交反馈 -->
          <div
            v-if="retrySubmitted && retryResult"
            class="retry-feedback"
            :class="retryResult.isCorrect ? 'feedback-correct' : 'feedback-wrong'"
          >
            <div class="feedback-title">
              {{ retryResult.isCorrect ? '✅ 回答正确！' : '✕ 回答错误' }}
            </div>
            <div v-if="!retryResult.isCorrect" class="feedback-answer">
              正确答案：
              <template v-if="currentRetryQuestion.type !== 3">
                <span v-for="key in retryCorrectKeys()" :key="key" class="answer-chip">
                  {{ optionKeyText(key, currentRetryQuestion) }}
                </span>
              </template>
              <template v-else>{{ retryResult.answer }}</template>
            </div>
            <div v-if="retryResult.analysis" class="feedback-analysis">💡 {{ retryResult.analysis }}</div>
          </div>

          <div class="retry-navigation">
            <button class="exit-btn" @click="exitRetry">退出练习</button>
            <div class="nav-buttons">
              <button class="ghost-btn" :disabled="retryIndex === 0" @click="navigateRetry(-1)">上一题</button>
              <button
                v-if="!retryReadonly && !retrySubmitted"
                class="primary-btn"
                :disabled="retrySubmitting"
                @click="submitRetryAnswer"
              >
                {{ retrySubmitting ? '提交中...' : '提交答案' }}
              </button>
              <button
                v-if="retryIndex < retryQuestions.length - 1"
                class="primary-btn"
                @click="navigateRetry(1)"
              >
                下一题
              </button>
              <button v-else class="primary-btn" @click="exitRetry">完成</button>
            </div>
          </div>
        </template>
      </div>
    </template>

    <!-- 批量操作栏 -->
    <div v-if="mode === 'browse' && selectedIds.size > 0" class="batch-bar">
      <div class="batch-info">已选择 <span class="batch-count">{{ selectedIds.size }}</span> 项</div>
      <div class="batch-actions">
        <button class="primary-btn sm" @click="batchMastered">批量标记已掌握</button>
        <button class="danger-btn sm" @click="batchRemove">批量移除</button>
        <button class="ghost-btn sm" @click="clearSelection">取消选择</button>
      </div>
    </div>
  </div>
</template>

<style scoped lang="scss">
.wrongbook-page {
  max-width: 1080px;
  margin: 0 auto;
  padding: 0 24px 96px;
  min-height: 60vh;
}

/* ===================== 页头 ===================== */
.page-header {
  padding: 32px 0 16px;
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

/* ===================== 模式切换 ===================== */
.segmented-control {
  display: inline-flex;
  background: var(--bg-white);
  border-radius: var(--radius-round);
  box-shadow: var(--shadow-sm);
  padding: 4px;
  margin-bottom: 24px;
}

.seg-option {
  border: none;
  background: transparent;
  padding: 8px 22px;
  border-radius: var(--radius-round);
  font-size: 14px;
  color: var(--text-secondary);
  cursor: pointer;
  transition: var(--transition);

  &.active {
    background: var(--primary-color);
    color: #fff;
    font-weight: 600;
  }
}

/* ===================== 统计卡 ===================== */
.stats-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 16px;
  margin-bottom: 20px;
}

.stat-card {
  background: var(--bg-white);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  padding: 20px;
  text-align: center;
}

.stat-value {
  font-size: 28px;
  font-weight: 700;

  &.warn {
    color: #e6a23c;
  }

  &.ok {
    color: #67c23a;
  }

  &.primary {
    color: var(--primary-color);
  }
}

.stat-label {
  margin-top: 4px;
  font-size: 13px;
  color: var(--text-secondary);
}

/* ===================== Top3 ===================== */
.top3-card {
  background: var(--bg-white);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  padding: 18px 22px;
  margin-bottom: 20px;
}

.top3-title {
  font-size: 15px;
  font-weight: 700;
  margin-bottom: 12px;
}

.top3-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.top3-item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 14px;
  background: var(--bg-color);
  border-radius: var(--radius-md);
  cursor: pointer;
  transition: var(--transition);

  &:hover {
    background: rgba(64, 158, 255, 0.08);
  }
}

.top3-content {
  flex: 1;
  font-size: 13px;
  color: var(--text-primary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.top3-count {
  font-size: 12px;
  color: var(--danger-color);
  font-weight: 600;
  white-space: nowrap;
}

/* ===================== 筛选栏 ===================== */
.filter-bar {
  display: flex;
  gap: 20px;
  flex-wrap: wrap;
  background: var(--bg-white);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  padding: 12px 18px;
  margin-bottom: 18px;
}

.filter-group {
  display: flex;
  align-items: center;
  gap: 8px;
}

.filter-label {
  font-size: 13px;
  color: var(--text-secondary);
}

.filter-group select {
  border: 1px solid var(--border-light);
  border-radius: var(--radius-md);
  padding: 6px 10px;
  font-size: 13px;
  color: var(--text-primary);
  background: #fff;
  cursor: pointer;

  &:focus {
    outline: none;
    border-color: var(--primary-color);
  }
}

/* ===================== 错题卡 ===================== */
.wrong-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.wrong-card {
  display: flex;
  gap: 14px;
  background: var(--bg-white);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  padding: 20px 22px;
  border-left: 4px solid transparent;
  transition: var(--transition);

  &.level-high {
    border-left-color: #f56c6c;
  }

  &.mastered-card {
    opacity: 0.68;
    background: var(--bg-color);
    border-left-color: #67c23a;
  }
}

.checkbox-wrapper {
  padding-top: 4px;

  input {
    width: 16px;
    height: 16px;
    accent-color: var(--primary-color);
    cursor: pointer;
  }
}

.card-body {
  flex: 1;
  min-width: 0;
}

.progress-indicator {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 10px;
}

.wrong-count-badge {
  padding: 2px 10px;
  border-radius: var(--radius-round);
  font-size: 11px;
  font-weight: 600;
  white-space: nowrap;

  &.badge-high {
    background: rgba(245, 108, 108, 0.12);
    color: #f56c6c;
  }

  &.badge-medium {
    background: rgba(230, 162, 60, 0.12);
    color: #e6a23c;
  }

  &.badge-low {
    background: rgba(144, 147, 153, 0.12);
    color: var(--text-secondary);
  }
}

.progress-bar-track {
  flex: 1;
  max-width: 180px;
  height: 6px;
  background: #eef1f5;
  border-radius: var(--radius-round);
  overflow: hidden;
}

.progress-bar-fill {
  height: 100%;
  border-radius: inherit;

  &.fill-high {
    background: #f56c6c;
  }

  &.fill-medium {
    background: #e6a23c;
  }

  &.fill-low {
    background: var(--primary-color);
  }
}

.progress-text {
  font-size: 12px;
  color: var(--text-secondary);
  white-space: nowrap;
}

.wrong-question {
  font-size: 15px;
  font-weight: 600;
  line-height: 1.7;
  margin-bottom: 8px;
}

.wrong-meta {
  display: flex;
  gap: 14px;
  flex-wrap: wrap;
  font-size: 12px;
  color: var(--text-secondary);
  margin-bottom: 12px;
}

.type-tag {
  display: inline-block;
  padding: 2px 10px;
  border-radius: var(--radius-round);
  background: #ecf5ff;
  color: var(--primary-color);
  font-size: 11px;
  margin-right: 8px;
}

.wrong-answer {
  display: flex;
  gap: 10px;
  margin-bottom: 6px;
  font-size: 13px;
}

.answer-label {
  color: var(--text-secondary);
  flex-shrink: 0;
}

.answer-content {
  &.your {
    color: #f56c6c;
  }

  &.correct {
    color: #67c23a;
    font-weight: 500;
    white-space: pre-wrap;
  }
}

.wrong-actions {
  display: flex;
  gap: 8px;
  margin-top: 12px;
}

/* ===================== 按钮 ===================== */
.primary-btn,
.ghost-btn,
.danger-btn {
  padding: 8px 18px;
  border-radius: var(--radius-md);
  font-size: 13px;
  cursor: pointer;
  transition: var(--transition);

  &.sm {
    padding: 6px 14px;
    font-size: 12px;
  }

  &:disabled {
    opacity: 0.5;
    cursor: not-allowed;
  }
}

.primary-btn {
  border: none;
  background: var(--primary-color);
  color: #fff;

  &:hover:not(:disabled) {
    background: var(--primary-dark);
  }
}

.ghost-btn {
  border: 1px solid var(--border-color);
  background: var(--bg-white);
  color: var(--text-regular);

  &:hover:not(:disabled) {
    color: var(--primary-color);
    border-color: var(--primary-color);
  }
}

.danger-btn {
  border: none;
  background: var(--danger-color);
  color: #fff;

  &:hover:not(:disabled) {
    opacity: 0.85;
  }
}

/* ===================== 空态 / 分页 ===================== */
.empty-state {
  text-align: center;
  padding: 56px 20px;
  background: var(--bg-white);
  border-radius: var(--radius-lg);

  .primary-btn {
    margin-top: 16px;
  }
}

.empty-icon {
  font-size: 44px;
  margin-bottom: 10px;
}

.empty-title {
  font-size: 16px;
  font-weight: 500;
  color: var(--text-primary);
  margin: 0 0 6px;
}

.empty-text {
  font-size: 13px;
  color: var(--text-secondary);
  margin: 0;
}

.pagination-wrapper {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 20px;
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

/* ===================== 重做模式 ===================== */
.retry-panel {
  background: var(--bg-white);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  padding: 28px 32px;
}

.retry-progress-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 18px;
}

.retry-progress-label {
  font-size: 17px;
  font-weight: 700;
}

.retry-counter {
  font-size: 13px;
  color: var(--text-secondary);
}

.retry-question {
  font-size: 16px;
  font-weight: 600;
  line-height: 1.8;
  margin-bottom: 18px;
}

.retry-options {
  display: flex;
  flex-direction: column;
  gap: 12px;
  margin-bottom: 18px;
}

.retry-option {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 13px 16px;
  border: 2px solid var(--border-light);
  border-radius: var(--radius-md);
  cursor: pointer;
  transition: var(--transition);

  &:hover {
    border-color: var(--primary-light);
  }

  &.selected {
    border-color: var(--primary-color);
    background: rgba(64, 158, 255, 0.08);
  }

  &.correct {
    border-color: #67c23a;
    background: rgba(103, 194, 58, 0.08);
  }

  &.wrong {
    border-color: #f56c6c;
    background: rgba(245, 108, 108, 0.08);
  }
}

.option-marker {
  width: 30px;
  height: 30px;
  border-radius: 50%;
  background: var(--bg-color);
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: 700;
  flex-shrink: 0;
}

.option-content {
  font-size: 14px;
}

.retry-readonly {
  text-align: center;
  padding: 20px;
  color: var(--text-secondary);
  font-size: 14px;

  p {
    margin: 0 0 14px;
  }
}

.readonly-answer {
  background: var(--bg-color);
  padding: 16px;
  border-radius: var(--radius-md);
  text-align: left;
  font-size: 13px;
}

.retry-feedback {
  border-radius: var(--radius-md);
  padding: 16px 18px;
  margin-bottom: 18px;
  font-size: 14px;
  line-height: 1.8;

  &.feedback-correct {
    background: rgba(103, 194, 58, 0.08);
    border: 1px solid rgba(103, 194, 58, 0.3);
  }

  &.feedback-wrong {
    background: rgba(245, 108, 108, 0.06);
    border: 1px solid rgba(245, 108, 108, 0.3);
  }
}

.feedback-title {
  font-weight: 700;
  margin-bottom: 6px;
}

.feedback-answer {
  font-size: 13px;
  margin-bottom: 6px;
}

.answer-chip {
  display: inline-block;
  margin-right: 8px;
  padding: 2px 10px;
  border-radius: var(--radius-round);
  background: rgba(103, 194, 58, 0.12);
  color: #67c23a;
  font-size: 12px;
}

.feedback-analysis {
  font-size: 13px;
  color: var(--text-regular);
}

.retry-navigation {
  display: flex;
  align-items: center;
  justify-content: space-between;
  border-top: 1px solid var(--border-light);
  padding-top: 18px;
}

.exit-btn {
  border: none;
  background: none;
  color: var(--text-secondary);
  font-size: 13px;
  cursor: pointer;
  text-decoration: underline;

  &:hover {
    color: var(--danger-color);
  }
}

.nav-buttons {
  display: flex;
  gap: 10px;
}

/* ===================== 批量操作栏 ===================== */
.batch-bar {
  position: fixed;
  left: 50%;
  bottom: 24px;
  transform: translateX(-50%);
  z-index: 30;
  display: flex;
  align-items: center;
  gap: 24px;
  background: var(--bg-white);
  border-radius: var(--radius-round);
  box-shadow: var(--shadow-lg);
  padding: 12px 24px;
}

.batch-info {
  font-size: 14px;
  color: var(--text-regular);
}

.batch-count {
  color: var(--primary-color);
  font-weight: 700;
}

.batch-actions {
  display: flex;
  gap: 8px;
}

/* ===================== 响应式 ===================== */
@media (max-width: 900px) {
  .stats-grid {
    grid-template-columns: repeat(2, 1fr);
  }

  .header-inner {
    flex-direction: column;
    align-items: flex-start;
  }
}
</style>
