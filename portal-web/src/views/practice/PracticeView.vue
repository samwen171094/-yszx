<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { startPractice, submitPractice } from '@/api/practice'
import type { PracticeQuestion, PracticeResultItem } from '@/types/question'

const route = useRoute()
const router = useRouter()

const SESSION_KEY = 'yszx_portal_practice_session'
const TYPE_LABEL: Record<number, string> = { 1: '单选题', 2: '多选题', 3: '判断题', 4: '简答题' }
const OPTION_KEYS = ['A', 'B', 'C', 'D', 'E', 'F']

/** 单题作答与批改状态 */
interface QuestionState {
  userAnswer: string | null
  selectedKeys: string[]
  graded: boolean
  result: PracticeResultItem | null
  duration: number
  analysisVisible: boolean
}

const loading = ref(true)
const practicing = ref(false)
const questions = ref<PracticeQuestion[]>([])
const practiceId = ref('')
const practiceTitle = ref('')
const practiceMode = ref(1)
const currentIndex = ref(0)
const states = ref<QuestionState[]>([])
const shortDraft = ref('')
const aiLoading = ref(false)
const submittingAll = ref(false)

const modePickerVisible = ref(false)
const continueToastVisible = ref(false)
const shortcutsVisible = ref(false)

const elapsed = ref(0)
let timerInterval: ReturnType<typeof setInterval> | null = null

const currentQuestion = computed(() => questions.value[currentIndex.value] ?? null)
const currentState = computed(() => states.value[currentIndex.value] ?? null)
const isShort = computed(() => currentQuestion.value?.type === 4)
const isLast = computed(() => currentIndex.value === questions.value.length - 1)

/** 当前题作答文本（判断题两个伪选项） */
const judgeOptions = ['正确', '错误']

onMounted(loadOrContinue)
onBeforeUnmount(stopTimer)

// ===================== 初始化 / 断点续练 =====================

async function loadOrContinue() {
  const saved = readSession()
  if (saved) {
    continueToastVisible.value = true
    // 「继续上次学习」入口直接提示续做；其余入口也提示（需求 §3.5 断点续练）
  }
  if (route.query.continue === 'true' && !saved) {
    ElMessage.info('未找到未完成的练习记录')
  }
  await fetchQuestions()
  if (!saved) {
    modePickerVisible.value = true
  }
}

async function fetchQuestions() {
  loading.value = true
  try {
    const questionId = Number(route.query.questionId) || undefined
    const stageId = Number(route.query.stageId) || undefined
    const subjectId = Number(route.query.subjectId) || undefined
    const count = Number(route.query.count) || undefined
    practiceId.value = crypto.randomUUID()
    const result = await startPractice({
      source: questionId ? 'question' : 'subject',
      questionId,
      stageId,
      subjectId,
      count,
      practiceId: practiceId.value
    })
    questions.value = result.questions
    practiceTitle.value = result.title
    practiceId.value = result.practiceId || practiceId.value
    states.value = result.questions.map(() => ({
      userAnswer: null,
      selectedKeys: [],
      graded: false,
      result: null,
      duration: 0,
      analysisVisible: false
    }))
  } finally {
    loading.value = false
  }
}

function readSession(): Record<string, unknown> | null {
  try {
    const raw = localStorage.getItem(SESSION_KEY)
    return raw ? JSON.parse(raw) : null
  } catch {
    return null
  }
}

function saveSession() {
  if (!practicing.value || !states.value.some((state) => state.userAnswer !== null)) return
  localStorage.setItem(
    SESSION_KEY,
    JSON.stringify({
      practiceId: practiceId.value,
      title: practiceTitle.value,
      questions: questions.value,
      states: states.value,
      currentIndex: currentIndex.value,
      mode: practiceMode.value,
      elapsed: elapsed.value
    })
  )
}

function clearSession() {
  localStorage.removeItem(SESSION_KEY)
}

function continueLastSession() {
  const saved = readSession()
  continueToastVisible.value = false
  if (!saved) {
    ElMessage.info('未找到练习记录')
    modePickerVisible.value = true
    return
  }
  questions.value = saved.questions as PracticeQuestion[]
  states.value = saved.states as QuestionState[]
  currentIndex.value = (saved.currentIndex as number) || 0
  practiceMode.value = (saved.mode as number) || 1
  elapsed.value = (saved.elapsed as number) || 0
  practiceId.value = (saved.practiceId as string) || practiceId.value
  practiceTitle.value = (saved.title as string) || practiceTitle.value
  shortDraft.value = ''
  modePickerVisible.value = false
  practicing.value = true
  ElMessage.success('已恢复练习进度')
  startTimer()
}

function restartSession() {
  continueToastVisible.value = false
  clearSession()
  modePickerVisible.value = true
}

// ===================== 模式选择 =====================

function pickMode(mode: number) {
  practiceMode.value = mode
  modePickerVisible.value = false
  continueToastVisible.value = false
  clearSession()
  if (mode === 2) {
    // 随机练习：前端打乱题序（mode 由前端持有，随 P-P02 回传）
    for (let i = questions.value.length - 1; i > 0; i--) {
      const j = Math.floor(Math.random() * (i + 1))
      ;[questions.value[i], questions.value[j]] = [questions.value[j], questions.value[i]]
      ;[states.value[i], states.value[j]] = [states.value[j], states.value[i]]
    }
  }
  currentIndex.value = 0
  elapsed.value = 0
  practicing.value = true
  startTimer()
}

function cancelPractice() {
  modePickerVisible.value = false
  router.push('/questions')
}

// ===================== 计时 =====================

function startTimer() {
  stopTimer()
  timerInterval = setInterval(() => {
    elapsed.value++
    const state = currentState.value
    if (state) {
      state.duration++
    }
    saveSession()
  }, 1000)
}

function stopTimer() {
  if (timerInterval) {
    clearInterval(timerInterval)
    timerInterval = null
  }
}

const timerText = computed(() => {
  const hours = String(Math.floor(elapsed.value / 3600)).padStart(2, '0')
  const minutes = String(Math.floor((elapsed.value % 3600) / 60)).padStart(2, '0')
  const seconds = String(elapsed.value % 60).padStart(2, '0')
  return `${hours}:${minutes}:${seconds}`
})

// ===================== 作答 =====================

function selectKey(key: string) {
  const question = currentQuestion.value
  const state = currentState.value
  if (!question || !state || state.graded) return

  if (question.type === 2) {
    const index = state.selectedKeys.indexOf(key)
    if (index >= 0) {
      state.selectedKeys.splice(index, 1)
    } else {
      state.selectedKeys.push(key)
    }
    state.selectedKeys.sort()
    state.userAnswer = state.selectedKeys.length ? state.selectedKeys.join('') : null
  } else {
    state.selectedKeys = [key]
    state.userAnswer = question.type === 3 ? key : key
  }
  saveSession()
}

function isKeySelected(key: string) {
  return currentState.value?.selectedKeys.includes(key) ?? false
}

function optionClass(key: string) {
  const state = currentState.value
  const question = currentQuestion.value
  if (!state || !question) return ''
  if (!state.graded) {
    return isKeySelected(key) ? 'selected' : ''
  }
  // 批改后：正确项绿色、误选项红色
  const correctKeys = state.result ? parseCorrectKeys(state.result.answer, question.type) : []
  if (correctKeys.includes(key)) return 'correct'
  return isKeySelected(key) ? 'wrong' : ''
}

function parseCorrectKeys(answerDisplay: string, type: number): string[] {
  if (type === 3) {
    return answerDisplay === '正确' ? ['正确'] : ['错误']
  }
  return answerDisplay.split('').filter((ch) => OPTION_KEYS.includes(ch.toUpperCase()))
}

// ===================== 简答提交（AI 评分） =====================

async function submitShort() {
  const question = currentQuestion.value
  const state = currentState.value
  if (!question || !state || state.graded) return
  const text = shortDraft.value.trim()
  if (!text) {
    ElMessage.warning('请输入你的回答')
    return
  }

  state.userAnswer = text
  aiLoading.value = true
  try {
    const result = await submitPractice(practiceId.value, {
      answers: [{ questionId: question.id, answer: text, durationSeconds: state.duration }],
      mode: practiceMode.value
    })
    const item = result.results[0]
    state.graded = true
    state.result = item
    state.analysisVisible = true
    if (item.degraded) {
      ElMessage.warning('AI 评分已降级为关键词判分，结果仅供参考，建议人工复核')
    }
    saveSession()
  } catch {
    state.userAnswer = null
  } finally {
    aiLoading.value = false
  }
}

// ===================== 查看解析 / 判分 =====================

async function toggleAnalysis() {
  const question = currentQuestion.value
  const state = currentState.value
  if (!question || !state) return

  if (question.type === 4) {
    if (!state.graded) {
      ElMessage.warning('请先提交答案')
      return
    }
    state.analysisVisible = true
    return
  }

  if (state.graded) {
    state.analysisVisible = !state.analysisVisible
    return
  }
  if (state.userAnswer == null) {
    // 未作答：仅展示「未作答」状态，不判分不落库（P-P02 空作答不上报）
    state.analysisVisible = true
    return
  }

  // 已作答未批改：提交判分（客观题服务端判定）
  try {
    const result = await submitPractice(practiceId.value, {
      answers: [{ questionId: question.id, answer: state.userAnswer, durationSeconds: state.duration }],
      mode: practiceMode.value
    })
    state.graded = true
    state.result = result.results[0]
    state.analysisVisible = true
    saveSession()
  } catch {
    // 错误提示由请求层给出
  }
}

// ===================== 导航 =====================

function prevQuestion() {
  if (currentIndex.value > 0) {
    currentIndex.value--
    onQuestionChanged()
  }
}

function nextQuestion() {
  const question = currentQuestion.value
  const state = currentState.value
  if (question && state && question.type === 4 && !state.graded) {
    ElMessage.warning('请先提交答案')
    return
  }
  if (!isLast.value) {
    currentIndex.value++
    onQuestionChanged()
  } else {
    finishPractice()
  }
}

function jumpTo(index: number) {
  currentIndex.value = index
  onQuestionChanged()
}

function onQuestionChanged() {
  shortDraft.value = currentState.value?.userAnswer && isShort.value && !currentState.value?.graded
    ? currentState.value.userAnswer
    : ''
  saveSession()
}

// ===================== 结束练习 =====================

async function finishPractice() {
  // 未作答简答优先拦截（自动跳题）
  const shortIndex = states.value.findIndex(
    (state, index) => questions.value[index]?.type === 4 && !state.graded
  )
  if (shortIndex >= 0) {
    ElMessage.warning('还有简答题未作答，请完成所有题目')
    jumpTo(shortIndex)
    return
  }

  const unanswered = states.value.filter((state) => state.userAnswer == null).length
  const message = unanswered > 0 ? `还有${unanswered}道题未完成，确定要结束练习吗？` : '确定要结束练习吗？'
  try {
    await ElMessageBox.confirm(message, '结束练习', {
      confirmButtonText: '确定',
      cancelButtonText: '继续答题'
    })
  } catch {
    return
  }

  // 已作答未批改的题目批量补交（只上报已作答，落库留痕）
  const pending = states.value
    .map((state, index) => ({ state, question: questions.value[index] }))
    .filter(({ state, question }) => state.userAnswer != null && !state.graded && question)
  if (pending.length > 0) {
    submittingAll.value = true
    try {
      await submitPractice(practiceId.value, {
        answers: pending.map(({ state, question }) => ({
          questionId: question.id,
          answer: state.userAnswer as string,
          durationSeconds: state.duration
        })),
        mode: practiceMode.value
      })
    } catch {
      // 落库失败不阻塞结束流程，提示后仍结束
      ElMessage.warning('部分作答记录提交失败')
    } finally {
      submittingAll.value = false
    }
  }

  stopTimer()
  clearSession()
  ElMessage.success('练习已结束！')
  router.push('/questions')
}

// ===================== 快捷键 =====================

function onKeydown(event: KeyboardEvent) {
  const inTextarea = document.activeElement?.tagName === 'TEXTAREA'

  if (event.key === '?' && !inTextarea) {
    shortcutsVisible.value = !shortcutsVisible.value
    return
  }
  if (event.key === 'Escape') {
    shortcutsVisible.value = false
    if (modePickerVisible.value) {
      cancelPractice()
    }
    return
  }
  if (!practicing.value) return

  if (event.key === 'ArrowLeft') {
    event.preventDefault()
    prevQuestion()
  } else if (event.key === 'ArrowRight') {
    event.preventDefault()
    nextQuestion()
  } else if (event.key === 'Enter' && !inTextarea) {
    event.preventDefault()
    if (isShort.value && !currentState.value?.graded) {
      submitShort()
    } else {
      nextQuestion()
    }
  }
}

onMounted(() => document.addEventListener('keydown', onKeydown))
onBeforeUnmount(() => document.removeEventListener('keydown', onKeydown))
</script>

<template>
  <div class="practice-page" v-loading="loading">
    <div class="practice-container" :class="{ idle: !practicing }">
      <!-- 左侧面板 -->
      <aside class="practice-sidebar">
        <div class="sidebar-header">
          <div class="back-btn" @click="router.push('/questions')">← 返回题库</div>
          <div class="practice-info">
            <h2>{{ practiceTitle || '练习' }}</h2>
            <div class="practice-progress">
              <div class="progress-bar">
                <div
                  class="progress-fill"
                  :style="{ width: `${((currentIndex + 1) / Math.max(questions.length, 1)) * 100}%` }"
                ></div>
              </div>
              <span>{{ currentIndex + 1 }}/{{ questions.length }}</span>
            </div>
          </div>
        </div>

        <div class="sidebar-content">
          <div class="timer">⏱️ <span>{{ timerText }}</span></div>
          <h4 class="nav-title">答题卡</h4>
          <div class="question-nav">
            <div
              v-for="(question, index) in questions"
              :key="question.id"
              class="nav-item"
              :class="{
                active: index === currentIndex,
                answered: states[index] && states[index].userAnswer != null && states[index].graded !== true || states[index]?.result?.isCorrect === true,
                wrong: states[index]?.result?.isCorrect === false
              }"
              @click="jumpTo(index)"
            >
              {{ index + 1 }}
            </div>
          </div>
        </div>

        <div class="sidebar-footer">
          <button class="submit-btn" :disabled="submittingAll" @click="finishPractice">
            {{ submittingAll ? '提交中...' : '结束练习' }}
          </button>
        </div>
      </aside>

      <!-- 右侧答题区 -->
      <main class="practice-main">
        <template v-if="currentQuestion">
          <div class="question-card">
            <span class="question-type">{{ TYPE_LABEL[currentQuestion.type] }}</span>
            <div class="question-content">{{ currentQuestion.content }}</div>

            <!-- 选择/判断题 -->
            <div v-if="currentQuestion.type !== 4" class="options-list">
              <template v-if="currentQuestion.type === 3">
                <div
                  v-for="key in judgeOptions"
                  :key="key"
                  class="option-item"
                  :class="optionClass(key)"
                  @click="selectKey(key)"
                >
                  <div class="option-label">{{ key === '正确' ? '✓' : '✕' }}</div>
                  <div class="option-content">{{ key }}</div>
                </div>
              </template>
              <template v-else>
                <div
                  v-for="(option, index) in currentQuestion.options"
                  :key="option.key"
                  class="option-item"
                  :class="optionClass(option.key)"
                  @click="selectKey(option.key)"
                >
                  <div class="option-label">{{ OPTION_KEYS[index] }}</div>
                  <div class="option-content">{{ option.text }}</div>
                </div>
              </template>
            </div>

            <!-- 简答题 -->
            <div v-else class="short-answer-area">
              <textarea
                v-model="shortDraft"
                class="short-answer-textarea"
                rows="6"
                placeholder="请输入你的回答..."
                :disabled="currentState?.graded"
              ></textarea>
              <button
                v-if="!currentState?.graded"
                class="submit-short-btn"
                :disabled="aiLoading"
                @click="submitShort"
              >
                {{ aiLoading ? '评分中...' : '提交答案' }}
              </button>
            </div>

            <!-- AI 评分中动画 -->
            <div v-if="aiLoading" class="ai-loading">
              <div class="ai-loading-spinner"></div>
              <span>AI评分中<span class="ai-loading-dots">...</span></span>
            </div>

            <!-- AI 评分结果（简答） -->
            <div v-if="isShort && currentState?.result?.aiFeedback" class="ai-grading">
              <div class="ai-grading-header">
                <span class="ai-grading-icon">🤖</span>
                <span class="ai-grading-title">AI 评分结果</span>
                <span
                  class="ai-grading-badge"
                  :class="currentState.result.score >= 8 ? 'high' : currentState.result.score >= 6 ? 'medium' : 'low'"
                >
                  {{ currentState.result.score }}/10分
                </span>
              </div>
              <div v-if="currentState.result.degraded" class="ai-degraded-tip">
                仅供参考，建议人工复核（关键词判分）
              </div>
              <div class="ai-grading-section">
                <div class="ai-section-title">💬 评语</div>
                <div class="ai-section-body">{{ currentState.result.aiFeedback.feedback }}</div>
              </div>
              <div class="ai-grading-section">
                <div class="ai-section-title">🎯 关键点</div>
                <div class="ai-key-points">
                  <span
                    v-for="(point, index) in currentState.result.aiFeedback.keyPoints"
                    :key="index"
                    class="ai-key-point"
                  >
                    {{ point }}
                  </span>
                </div>
              </div>
              <div class="ai-grading-section">
                <div class="ai-section-title">📖 参考答案</div>
                <div class="ai-section-body">{{ currentState.result.aiFeedback.reference }}</div>
              </div>
            </div>
          </div>

          <!-- 答案解析（客观题） -->
          <div
            v-if="currentQuestion.type !== 4 && currentState?.analysisVisible"
            class="analysis-card"
          >
            <div class="analysis-header">
              <span class="analysis-icon">📝</span>
              <span class="analysis-title">答案解析</span>
              <span
                v-if="currentState.graded && currentState.result"
                class="analysis-result"
                :class="currentState.result.isCorrect ? 'correct' : 'wrong'"
              >
                {{ currentState.result.isCorrect ? '✓ 回答正确' : '✕ 回答错误' }}
              </span>
              <span v-else class="analysis-result wrong">— 未作答</span>
            </div>
            <template v-if="currentState.graded && currentState.result">
              <div class="analysis-correct">
                正确答案：{{ currentState.result.answer }}
              </div>
              <div class="analysis-explanation">{{ currentState.result.analysis || '暂无解析' }}</div>
            </template>
            <div v-else class="analysis-explanation">
              未作答题目不判分；提交作答后可查看答案与解析。
            </div>
          </div>

          <!-- 底部操作 -->
          <div class="practice-footer">
            <button class="ghost-btn" :disabled="currentIndex === 0" @click="prevQuestion">上一题</button>
            <div class="footer-right">
              <button class="ghost-btn" @click="toggleAnalysis">查看解析</button>
              <button class="primary-btn" @click="nextQuestion">
                {{ isLast ? '完成' : '下一题' }}
              </button>
            </div>
          </div>
        </template>
      </main>
    </div>

    <!-- 键盘快捷键 -->
    <div class="keyboard-help">
      <div v-if="shortcutsVisible" class="keyboard-shortcuts-panel">
        <div class="keyboard-shortcuts-title">⌨️ 键盘快捷键</div>
        <div class="shortcut-row"><span class="key">←</span><span>上一题</span></div>
        <div class="shortcut-row"><span class="key">→</span><span>下一题</span></div>
        <div class="shortcut-row"><span class="key">Enter</span><span>提交答案 / 下一题</span></div>
        <div class="shortcut-row"><span class="key">?</span><span>显示快捷键</span></div>
      </div>
      <button class="keyboard-help-btn" @click="shortcutsVisible = !shortcutsVisible" title="键盘快捷键">⌨️</button>
    </div>

    <!-- 练习模式选择弹窗 -->
    <div v-if="modePickerVisible" class="mode-picker-overlay">
      <div class="mode-picker-modal">
        <div class="mode-picker-header">
          <div class="mode-picker-title">选择练习模式</div>
          <div class="mode-picker-subtitle">共 <strong>{{ questions.length }}</strong> 道题</div>
          <button class="mode-picker-close" title="取消，返回题库" @click="cancelPractice">✕</button>
        </div>
        <div class="mode-picker-body">
          <button class="mode-card" @click="pickMode(1)">
            <span class="mode-card-icon">📝</span>
            <span class="mode-card-name">顺序练习</span>
            <span class="mode-card-desc">按题库顺序逐题作答</span>
          </button>
          <button class="mode-card" @click="pickMode(2)">
            <span class="mode-card-icon">🔀</span>
            <span class="mode-card-name">随机练习</span>
            <span class="mode-card-desc">打乱题目顺序作答</span>
          </button>
        </div>
      </div>
    </div>

    <!-- 继续练习提示 -->
    <div v-if="continueToastVisible" class="continue-toast">
      <span class="continue-toast-icon">📌</span>
      <span class="continue-toast-text">检测到未完成的练习，是否继续？</span>
      <div class="continue-toast-actions">
        <button class="primary-btn sm" @click="continueLastSession">继续</button>
        <button class="ghost-btn sm" @click="restartSession">重新开始</button>
      </div>
    </div>
  </div>
</template>

<style scoped lang="scss">
.practice-page {
  min-height: calc(100vh - 64px);
  background: var(--bg-color);
}

.practice-container {
  display: grid;
  grid-template-columns: 300px minmax(0, 1fr);
  gap: 24px;
  max-width: 1200px;
  margin: 0 auto;
  padding: 24px;
  align-items: start;

  &.idle .practice-main {
    opacity: 0.35;
    pointer-events: none;
  }
}

/* ===================== 左侧面板 ===================== */
.practice-sidebar {
  background: var(--bg-white);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  padding: 20px;
  position: sticky;
  top: 88px;
}

.back-btn {
  font-size: 13px;
  color: var(--text-secondary);
  cursor: pointer;
  margin-bottom: 14px;

  &:hover {
    color: var(--primary-color);
  }
}

.practice-info h2 {
  margin: 0 0 10px;
  font-size: 17px;
  line-height: 1.4;
}

.practice-progress {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 12px;
  color: var(--text-secondary);
}

.progress-bar {
  flex: 1;
  height: 6px;
  background: #eef1f5;
  border-radius: var(--radius-round);
  overflow: hidden;
}

.progress-fill {
  height: 100%;
  background: linear-gradient(135deg, var(--primary-color), #79bbff);
  transition: width 0.3s ease;
}

.timer {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 15px;
  font-weight: 600;
  margin: 18px 0;
  padding: 12px;
  background: var(--bg-color);
  border-radius: var(--radius-md);
}

.nav-title {
  margin: 0 0 12px;
  font-size: 14px;
  color: var(--text-secondary);
  font-weight: 500;
}

.question-nav {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 8px;
  max-height: 360px;
  overflow-y: auto;
}

.nav-item {
  aspect-ratio: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  border: 1px solid var(--border-light);
  border-radius: var(--radius-md);
  font-size: 13px;
  cursor: pointer;
  background: var(--bg-white);
  color: var(--text-regular);
  transition: var(--transition);

  &.active {
    background: var(--primary-color);
    border-color: var(--primary-color);
    color: #fff;
    font-weight: 700;
  }

  &.answered {
    background: rgba(103, 194, 58, 0.12);
    border-color: rgba(103, 194, 58, 0.4);
    color: #67c23a;
  }

  &.wrong {
    background: rgba(245, 108, 108, 0.12);
    border-color: rgba(245, 108, 108, 0.4);
    color: #f56c6c;
  }

  &.active.answered,
  &.active.wrong {
    background: var(--primary-color);
    color: #fff;
  }
}

.submit-btn {
  width: 100%;
  padding: 12px;
  border: none;
  border-radius: var(--radius-md);
  background: var(--primary-color);
  color: #fff;
  font-size: 15px;
  cursor: pointer;
  transition: var(--transition);

  &:hover:not(:disabled) {
    background: var(--primary-dark);
  }

  &:disabled {
    opacity: 0.6;
    cursor: not-allowed;
  }
}

/* ===================== 答题区 ===================== */
.question-card {
  background: var(--bg-white);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  padding: 28px 32px;
}

.question-type {
  display: inline-block;
  padding: 3px 12px;
  border-radius: var(--radius-round);
  background: #ecf5ff;
  color: var(--primary-color);
  font-size: 12px;
  margin-bottom: 14px;
}

.question-content {
  font-size: 17px;
  font-weight: 600;
  line-height: 1.8;
  margin-bottom: 20px;
}

.options-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.option-item {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 14px 16px;
  border: 2px solid var(--border-light);
  border-radius: var(--radius-md);
  cursor: pointer;
  transition: var(--transition);

  &:hover {
    border-color: var(--primary-light);
    background: rgba(64, 158, 255, 0.04);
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

.option-label {
  width: 32px;
  height: 32px;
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
  line-height: 1.6;
}

/* 简答 */
.short-answer-area {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.short-answer-textarea {
  width: 100%;
  padding: 14px;
  border: 2px solid var(--border-light);
  border-radius: var(--radius-md);
  font-size: 14px;
  line-height: 1.8;
  resize: vertical;
  box-sizing: border-box;

  &:focus {
    outline: none;
    border-color: var(--primary-color);
  }

  &:disabled {
    background: var(--bg-color);
    color: var(--text-regular);
  }
}

.submit-short-btn {
  align-self: flex-end;
  padding: 10px 28px;
  border: none;
  border-radius: var(--radius-md);
  background: var(--primary-color);
  color: #fff;
  font-size: 14px;
  cursor: pointer;

  &:hover:not(:disabled) {
    background: var(--primary-dark);
  }

  &:disabled {
    opacity: 0.6;
    cursor: not-allowed;
  }
}

/* AI 评分中 */
.ai-loading {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 18px;
  padding: 16px;
  background: rgba(64, 158, 255, 0.06);
  border-radius: var(--radius-md);
  font-size: 14px;
  color: var(--primary-color);
}

.ai-loading-spinner {
  width: 20px;
  height: 20px;
  border: 3px solid rgba(64, 158, 255, 0.25);
  border-top-color: var(--primary-color);
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}

@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}

/* AI 评分结果卡 */
.ai-grading {
  margin-top: 18px;
  border: 1px solid rgba(103, 194, 58, 0.35);
  background: rgba(103, 194, 58, 0.05);
  border-radius: var(--radius-md);
  padding: 18px 20px;
}

.ai-grading-header {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 12px;
}

.ai-grading-icon {
  font-size: 20px;
}

.ai-grading-title {
  font-weight: 700;
  font-size: 15px;
  flex: 1;
}

.ai-grading-badge {
  padding: 3px 12px;
  border-radius: var(--radius-round);
  font-size: 12px;
  font-weight: 700;

  &.high {
    background: rgba(103, 194, 58, 0.16);
    color: #67c23a;
  }

  &.medium {
    background: rgba(230, 162, 60, 0.16);
    color: #e6a23c;
  }

  &.low {
    background: rgba(245, 108, 108, 0.16);
    color: #f56c6c;
  }
}

.ai-degraded-tip {
  margin-bottom: 12px;
  padding: 8px 12px;
  border-radius: var(--radius-md);
  background: rgba(230, 162, 60, 0.12);
  color: #e6a23c;
  font-size: 12px;
}

.ai-grading-section {
  margin-top: 10px;
}

.ai-section-title {
  font-size: 13px;
  font-weight: 600;
  margin-bottom: 6px;
}

.ai-section-body {
  font-size: 13px;
  color: var(--text-regular);
  line-height: 1.8;
  white-space: pre-wrap;
}

.ai-key-points {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.ai-key-point {
  padding: 4px 12px;
  border-radius: var(--radius-round);
  background: var(--bg-white);
  border: 1px solid var(--border-light);
  font-size: 12px;
}

/* 解析卡 */
.analysis-card {
  margin-top: 20px;
  background: var(--bg-white);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  padding: 20px 24px;
}

.analysis-header {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 12px;
}

.analysis-icon {
  font-size: 18px;
}

.analysis-title {
  font-weight: 700;
  font-size: 15px;
  flex: 1;
}

.analysis-result {
  padding: 3px 12px;
  border-radius: var(--radius-round);
  font-size: 12px;
  font-weight: 600;

  &.correct {
    background: rgba(103, 194, 58, 0.14);
    color: #67c23a;
  }

  &.wrong {
    background: rgba(245, 108, 108, 0.14);
    color: #f56c6c;
  }
}

.analysis-correct {
  font-size: 14px;
  font-weight: 600;
  margin-bottom: 10px;
}

.analysis-explanation {
  font-size: 13px;
  color: var(--text-regular);
  line-height: 1.8;
  white-space: pre-wrap;
}

/* 底部操作 */
.practice-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 20px;
}

.footer-right {
  display: flex;
  gap: 10px;
}

.primary-btn,
.ghost-btn {
  padding: 10px 24px;
  border-radius: var(--radius-md);
  font-size: 14px;
  cursor: pointer;
  transition: var(--transition);

  &.sm {
    padding: 6px 16px;
    font-size: 13px;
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

/* ===================== 快捷键 ===================== */
.keyboard-help {
  position: fixed;
  right: 24px;
  bottom: 24px;
  z-index: 30;
}

.keyboard-help-btn {
  width: 44px;
  height: 44px;
  border-radius: 50%;
  border: none;
  background: var(--bg-white);
  box-shadow: var(--shadow-md);
  font-size: 18px;
  cursor: pointer;
}

.keyboard-shortcuts-panel {
  position: absolute;
  right: 0;
  bottom: 54px;
  width: 220px;
  background: var(--bg-white);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-lg);
  padding: 16px;
}

.keyboard-shortcuts-title {
  font-size: 14px;
  font-weight: 700;
  margin-bottom: 12px;
}

.shortcut-row {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 12px;
  color: var(--text-secondary);
  margin-bottom: 8px;

  .key {
    min-width: 52px;
    text-align: center;
    padding: 2px 8px;
    border: 1px solid var(--border-light);
    border-radius: 6px;
    background: var(--bg-color);
    color: var(--text-regular);
    font-family: monospace;
  }
}

/* ===================== 模式弹窗 ===================== */
.mode-picker-overlay {
  position: fixed;
  inset: 0;
  background: rgba(0, 0, 0, 0.55);
  z-index: 40;
  display: flex;
  align-items: center;
  justify-content: center;
}

.mode-picker-modal {
  width: min(560px, 92vw);
  background: var(--bg-white);
  border-radius: 16px;
  padding: 28px 32px;
  animation: fade-in-up 0.25s ease;
}

@keyframes fade-in-up {
  from {
    opacity: 0;
    transform: translateY(16px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

.mode-picker-header {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 22px;
}

.mode-picker-title {
  font-size: 19px;
  font-weight: 700;
  flex: 1;
}

.mode-picker-subtitle {
  font-size: 13px;
  color: var(--text-secondary);
}

.mode-picker-close {
  border: none;
  background: var(--bg-color);
  width: 30px;
  height: 30px;
  border-radius: 50%;
  cursor: pointer;
  font-size: 13px;
  color: var(--text-secondary);

  &:hover {
    color: var(--danger-color);
  }
}

.mode-picker-body {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 16px;
}

.mode-card {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 28px 20px;
  border: 2px solid var(--border-light);
  border-radius: 14px;
  background: var(--bg-white);
  cursor: pointer;
  transition: var(--transition);

  &:hover {
    border-color: var(--primary-color);
    transform: translateY(-3px);
    box-shadow: var(--shadow-md);
  }
}

.mode-card-icon {
  font-size: 34px;
}

.mode-card-name {
  font-size: 16px;
  font-weight: 700;
}

.mode-card-desc {
  font-size: 12px;
  color: var(--text-secondary);
}

/* ===================== 继续练习提示 ===================== */
.continue-toast {
  position: fixed;
  top: 84px;
  left: 50%;
  transform: translateX(-50%);
  z-index: 35;
  display: flex;
  align-items: center;
  gap: 12px;
  background: var(--bg-white);
  border-radius: var(--radius-round);
  box-shadow: var(--shadow-lg);
  padding: 12px 20px;
  font-size: 14px;
}

.continue-toast-icon {
  font-size: 18px;
}

.continue-toast-actions {
  display: flex;
  gap: 8px;
}

/* ===================== 响应式 ===================== */
@media (max-width: 900px) {
  .practice-container {
    grid-template-columns: 1fr;
  }

  .practice-sidebar {
    position: static;
  }

  .question-nav {
    grid-template-columns: repeat(8, 1fr);
    max-height: none;
  }

  .mode-picker-body {
    grid-template-columns: 1fr;
  }
}
</style>
