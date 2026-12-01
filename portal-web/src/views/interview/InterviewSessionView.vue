<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { finishInterview, streamGrade } from '@/api/interview'
import type { GradeEvent, InterviewStartResult } from '@/types/interview'

const route = useRoute()
const router = useRouter()

const SESSION_KEY = 'yszx_portal_interview_session'

interface ChatMessage {
  role: 'ai' | 'user'
  text: string
  time: string
  score?: number
  degraded?: boolean
  referencePoints?: string[]
  pending?: boolean
}

interface AnswerRecord {
  order: number
  studentAnswer: string | null
  durationSeconds: number
  grade: GradeEvent | null
}

const questions = ref<InterviewStartResult['questions']>([])
const sessionId = ref('')
const messages = ref<ChatMessage[]>([])
const answers = ref<AnswerRecord[]>([])
const currentOrder = ref(1)
const inputText = ref('')
const sending = ref(false)
const ttsEnabled = ref(true)
const sidebarCollapsed = ref(false)
const online = ref(navigator.onLine)
const elapsed = ref(0)
const questionElapsed = ref(0)
let timerInterval: ReturnType<typeof setInterval> | null = null

const currentQuestion = computed(() =>
  questions.value.find((question) => question.order === currentOrder.value)
)
const answeredCount = computed(() => answers.value.filter((item) => item.grade).length)
const averageScore = computed(() => {
  const graded = answers.value.filter((item) => item.grade)
  if (graded.length === 0) return '—'
  const sum = graded.reduce((total, item) => total + (item.grade?.score ?? 0), 0)
  return (sum / graded.length).toFixed(1)
})

onMounted(() => {
  window.addEventListener('online', () => (online.value = true))
  window.addEventListener('offline', () => (online.value = false))

  const saved = readSession()
  if (route.query.fresh === '1' || !saved) {
    const pending = sessionStorage.getItem('interview_pending')
    if (!pending) {
      router.replace('/interview')
      return
    }
    const startResult = JSON.parse(pending) as InterviewStartResult
    initSession(startResult)
  } else {
    // 未完成会话恢复（需求 §3.8.2）
    ElMessageBox.confirm(
      `检测到未完成的面试（已完成 ${saved.answers.filter((a: AnswerRecord) => a.grade).length}/${saved.questions.length} 题 · 用时 ${formatTime(saved.elapsed)}），是否继续？`,
      '继续上次的面试？',
      { confirmButtonText: '继续', cancelButtonText: '重新开始' }
    ).then(() => {
      questions.value = saved.questions
      sessionId.value = saved.sessionId
      messages.value = saved.messages
      answers.value = saved.answers
      currentOrder.value = saved.currentOrder
      elapsed.value = saved.elapsed || 0
      startTimer()
    }).catch(() => {
      clearSession()
      router.replace('/interview')
    })
    return
  }
  startTimer()
})

onBeforeUnmount(() => {
  stopTimer()
  window.speechSynthesis?.cancel()
})

function initSession(startResult: InterviewStartResult) {
  sessionId.value = startResult.sessionId
  questions.value = startResult.questions
  answers.value = startResult.questions.map((question) => ({
    order: question.order,
    studentAnswer: null,
    durationSeconds: 0,
    grade: null
  }))
  currentOrder.value = 1
  messages.value = [
    {
      role: 'ai',
      text: '你好，我是你的 AI 面试官。本次面试共 ' + startResult.questionCount + ' 题，请放松心态，我们开始吧！',
      time: nowText()
    },
    { role: 'ai', text: `【第 1 题】${startResult.questions[0]?.content ?? ''}`, time: nowText() }
  ]
  questionElapsed.value = 0
  saveSession()
  speak(messages.value[1]?.text ?? '')
}

// ===================== 作答与 SSE 评分 =====================

async function sendAnswer() {
  const text = inputText.value.trim()
  if (!text || sending.value) return
  const order = currentOrder.value
  const record = answers.value.find((item) => item.order === order)
  if (!record || record.grade) return

  inputText.value = ''
  record.studentAnswer = text
  record.durationSeconds = questionElapsed.value
  messages.value.push({ role: 'user', text, time: nowText() })
  const pendingIndex = messages.value.length
  messages.value.push({ role: 'ai', text: 'AI面试官正在分析你的回答...', time: nowText(), pending: true })

  sending.value = true
  try {
    let streamed = ''
    await streamGrade(
      sessionId.value,
      [{ order, studentAnswer: text, durationSeconds: record.durationSeconds }],
      {
        onStatus: (_order, status) => {
          if (status === 'grading') {
            messages.value[pendingIndex].text = '思考中...'
          }
        },
        onToken: (_order, token) => {
          streamed += token
          messages.value[pendingIndex].text = streamed
        },
        onGrade: (grade) => {
          record.grade = grade
          messages.value[pendingIndex] = {
            role: 'ai',
            text: grade.feedback,
            time: nowText(),
            score: grade.score,
            degraded: grade.degraded,
            referencePoints: grade.referencePoints,
            pending: false
          }
        },
        onError: (code, message) => {
          messages.value[pendingIndex] = { role: 'ai', text: message, time: nowText(), pending: false }
          ElMessage.error(message + `（${code}）`)
        }
      }
    )
    saveSession()
    speak(messages.value[pendingIndex]?.text ?? '')
    await advanceOrFinish()
  } catch {
    messages.value[pendingIndex] = { role: 'ai', text: '评分服务连接失败，请重试', time: nowText(), pending: false }
  } finally {
    sending.value = false
  }
}

async function advanceOrFinish() {
  const nextOrder = currentOrder.value + 1
  const next = questions.value.find((question) => question.order === nextOrder)
  if (next) {
    currentOrder.value = nextOrder
    questionElapsed.value = 0
    messages.value.push({ role: 'ai', text: `【第 ${nextOrder} 题】${next.content}`, time: nowText() })
    speak(next.content)
    saveSession()
  } else {
    messages.value.push({
      role: 'ai',
      text: '面试到此结束，辛苦了！正在为你生成面试报告...',
      time: nowText()
    })
    stopTimer()
    await doFinish(true)
  }
}

// ===================== 结束面试 =====================

async function handleFinish() {
  try {
    await ElMessageBox.confirm('确定结束面试吗？结束后将保存进度并生成面试报告。', '结束面试', {
      confirmButtonText: '确定结束',
      cancelButtonText: '继续面试'
    })
  } catch {
    return
  }
  stopTimer()
  await doFinish(false)
}

async function doFinish(auto: boolean) {
  try {
    const result = await finishInterview(
      sessionId.value,
      answers.value.map((item) => ({
        order: item.order,
        studentAnswer: item.studentAnswer,
        durationSeconds: item.durationSeconds
      }))
    )
    clearSession()
    if (result.reportId != null) {
      if (auto) {
        ElMessageBox.confirm('面试已完成，是否查看面试报告？', '面试完成', {
          confirmButtonText: '查看报告',
          cancelButtonText: '稍后再看'
        }).then(() => router.replace(`/interview/report/${result.reportId}`))
          .catch(() => router.replace('/interview-history'))
      } else {
        ElMessage.success('面试已保存，报告已生成')
        router.replace(`/interview/report/${result.reportId}`)
      }
    } else {
      ElMessage.warning('报告生成失败，可稍后在面试记录中重新生成')
      router.replace('/interview-history')
    }
  } catch (error) {
    const code = (error as { code?: number }).code
    if (code === 20010) {
      ElMessage.error('AI 报告生成失败，可稍后重试结束面试')
      startTimer()
    } else if (code === 20008) {
      ElMessage.error('面试会话已过期，请重新开始')
      clearSession()
      router.replace('/interview')
    }
  }
}

// ===================== 语音输入 / 朗读 =====================

function toggleVoiceInput() {
  const Recognition = (window as unknown as { SpeechRecognition?: unknown; webkitSpeechRecognition?: unknown })
    .SpeechRecognition ?? (window as unknown as { webkitSpeechRecognition?: unknown }).webkitSpeechRecognition
  if (!Recognition) {
    // 降级为模拟识别并提示（需求 §3.8.2）
    ElMessage.warning('您的浏览器不支持语音输入，将模拟识别')
    inputText.value = (inputText.value ? inputText.value + ' ' : '') + '我认为这个问题需要从技术原理和工程实践两个方面来回答。'
    return
  }
  const recognition = new (Recognition as new () => {
    lang: string
    start: () => void
    onresult: (event: { results: { 0: { 0: { transcript: string } } } }) => void
    onerror: () => void
  })()
  recognition.lang = 'zh-CN'
  recognition.onresult = (event) => {
    inputText.value = (inputText.value ? inputText.value + ' ' : '') + event.results[0][0].transcript
  }
  recognition.onerror = () => ElMessage.warning('语音识别失败，请改用文字输入')
  recognition.start()
}

function speak(text: string) {
  if (!ttsEnabled.value || !window.speechSynthesis) return
  window.speechSynthesis.cancel()
  const utterance = new SpeechSynthesisUtterance(text.replace(/【[^】]*】/g, ''))
  utterance.lang = 'zh-CN'
  window.speechSynthesis.speak(utterance)
}

function toggleTts() {
  ttsEnabled.value = !ttsEnabled.value
  if (!ttsEnabled.value) {
    window.speechSynthesis?.cancel()
  }
}

// ===================== 计时 / 持久化 / 辅助 =====================

function startTimer() {
  stopTimer()
  timerInterval = setInterval(() => {
    elapsed.value++
    questionElapsed.value++
    if (elapsed.value % 5 === 0) {
      saveSession()
    }
  }, 1000)
}

function stopTimer() {
  if (timerInterval) {
    clearInterval(timerInterval)
    timerInterval = null
  }
}

function saveSession() {
  localStorage.setItem(
    SESSION_KEY,
    JSON.stringify({
      sessionId: sessionId.value,
      questions: questions.value,
      messages: messages.value,
      answers: answers.value,
      currentOrder: currentOrder.value,
      elapsed: elapsed.value
    })
  )
}

function readSession(): Record<string, never> & {
  questions: InterviewStartResult['questions']
  messages: ChatMessage[]
  answers: AnswerRecord[]
  currentOrder: number
  elapsed: number
  sessionId: string
} | null {
  try {
    const raw = localStorage.getItem(SESSION_KEY)
    return raw ? JSON.parse(raw) : null
  } catch {
    return null
  }
}

function clearSession() {
  localStorage.removeItem(SESSION_KEY)
  sessionStorage.removeItem('interview_pending')
}

function nowText(): string {
  return new Date().toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' })
}

function formatTime(seconds: number): string {
  const hours = String(Math.floor(seconds / 3600)).padStart(2, '0')
  const minutes = String(Math.floor((seconds % 3600) / 60)).padStart(2, '0')
  const secs = String(seconds % 60).padStart(2, '0')
  return `${hours}:${minutes}:${secs}`
}

function scoreClass(score: number): string {
  return score >= 8 ? 'score-high' : score >= 6 ? 'score-mid' : 'score-low'
}

function onInputKeydown(event: KeyboardEvent) {
  if (event.key === 'Enter' && !event.shiftKey) {
    event.preventDefault()
    sendAnswer()
  }
}
</script>

<template>
  <div class="session-page">
    <!-- 顶栏 -->
    <div class="top-bar">
      <button class="exit-btn" @click="router.push('/interview')">← 退出面试</button>
      <div class="top-title">
        AI 模拟面试
        <span class="top-sub">· 第 {{ currentOrder }}/{{ questions.length }} 题</span>
      </div>
      <div class="top-right">
        <span class="net-status" :class="online ? 'online' : 'offline'">
          {{ online ? '● 在线' : '● 离线' }}
        </span>
        <span class="timer">⏱ {{ formatTime(elapsed) }}</span>
        <button class="icon-btn" :title="ttsEnabled ? '关闭语音播报' : '开启语音播报'" @click="toggleTts">
          {{ ttsEnabled ? '🔊' : '🔇' }}
        </button>
        <button class="finish-btn" @click="handleFinish">结束面试</button>
      </div>
    </div>

    <div class="session-body">
      <!-- 对话区 -->
      <div class="chat-main">
        <div class="chat-list">
          <div v-for="(message, index) in messages" :key="index" class="chat-row" :class="message.role">
            <div class="bubble" :class="message.role">
              <div class="bubble-text">{{ message.text }}</div>
              <div v-if="message.referencePoints?.length" class="ref-points">
                <span v-for="(point, pIndex) in message.referencePoints" :key="pIndex" class="ref-chip">
                  {{ point }}
                </span>
              </div>
              <div class="bubble-meta">
                <span class="bubble-time">{{ message.time }}</span>
                <span v-if="message.score != null" class="score-badge" :class="scoreClass(message.score)">
                  {{ message.score.toFixed(1) }} 分
                </span>
                <span v-if="message.degraded" class="degraded-tag">仅供参考</span>
                <button
                  v-if="message.role === 'ai' && !message.pending"
                  class="replay-btn"
                  title="重播朗读"
                  @click="speak(message.text)"
                >
                  🔊
                </button>
              </div>
            </div>
          </div>
        </div>

        <!-- 输入区 -->
        <div class="input-area">
          <textarea
            v-model="inputText"
            class="answer-input"
            rows="3"
            placeholder="输入你的回答...（Enter 发送，Shift+Enter 换行）"
            :disabled="sending"
            @keydown="onInputKeydown"
          ></textarea>
          <div class="input-actions">
            <button class="mic-btn" title="语音输入" @click="toggleVoiceInput">🎤</button>
            <button class="send-btn" :disabled="sending || !inputText.trim()" @click="sendAnswer">
              {{ sending ? '评分中...' : '发送' }}
            </button>
          </div>
        </div>
      </div>

      <!-- 侧边栏 -->
      <aside class="side-panel" :class="{ collapsed: sidebarCollapsed }">
        <button class="collapse-btn" @click="sidebarCollapsed = !sidebarCollapsed">
          {{ sidebarCollapsed ? '《' : '》' }}
        </button>
        <template v-if="!sidebarCollapsed">
          <div class="panel-card">
            <div class="panel-title">📋 面试题目</div>
            <div class="question-list">
              <div
                v-for="question in questions"
                :key="question.order"
                class="question-item"
                :class="{ active: question.order === currentOrder }"
              >
                <span class="q-order">{{ question.order }}</span>
                <span class="q-brief">{{ question.content.slice(0, 14) }}...</span>
                <span
                  v-if="answers.find((a) => a.order === question.order)?.grade"
                  class="q-score"
                  :class="scoreClass(answers.find((a) => a.order === question.order)!.grade!.score)"
                >
                  {{ answers.find((a) => a.order === question.order)!.grade!.score.toFixed(0) }}
                </span>
              </div>
            </div>
          </div>
          <div class="panel-card">
            <div class="panel-title">📊 面试统计</div>
            <div class="stat-row"><span>已回答</span><strong>{{ answeredCount }}/{{ questions.length }}</strong></div>
            <div class="stat-row"><span>平均分</span><strong>{{ averageScore }}</strong></div>
            <div class="stat-row"><span>已用时间</span><strong>{{ formatTime(elapsed) }}</strong></div>
            <div class="stat-row"><span>本题用时</span><strong>{{ formatTime(questionElapsed) }}</strong></div>
          </div>
        </template>
      </aside>
    </div>
  </div>
</template>

<style scoped lang="scss">
.session-page {
  display: flex;
  flex-direction: column;
  height: calc(100vh - 64px);
  background: var(--bg-color);
}

/* ===================== 顶栏 ===================== */
.top-bar {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 12px 24px;
  background: var(--bg-white);
  border-bottom: 1px solid var(--border-light);
}

.exit-btn {
  border: none;
  background: none;
  color: var(--text-secondary);
  cursor: pointer;
  font-size: 13px;

  &:hover {
    color: var(--primary-color);
  }
}

.top-title {
  flex: 1;
  font-size: 16px;
  font-weight: 700;
}

.top-sub {
  font-size: 13px;
  color: var(--text-secondary);
  font-weight: 400;
}

.top-right {
  display: flex;
  align-items: center;
  gap: 14px;
  font-size: 13px;
}

.net-status {
  &.online {
    color: #67c23a;
  }

  &.offline {
    color: var(--danger-color);
  }
}

.icon-btn {
  border: none;
  background: none;
  font-size: 18px;
  cursor: pointer;
}

.finish-btn {
  padding: 8px 18px;
  border: 1px solid var(--danger-color);
  border-radius: var(--radius-round);
  background: #fff;
  color: var(--danger-color);
  cursor: pointer;

  &:hover {
    background: var(--danger-color);
    color: #fff;
  }
}

/* ===================== 主体 ===================== */
.session-body {
  flex: 1;
  display: flex;
  gap: 20px;
  padding: 20px 24px;
  min-height: 0;
}

.chat-main {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.chat-list {
  flex: 1;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 16px;
  padding-right: 6px;
}

.chat-row {
  display: flex;

  &.ai {
    justify-content: flex-start;
  }

  &.user {
    justify-content: flex-end;
  }
}

.bubble {
  max-width: 72%;
  padding: 14px 18px;
  border-radius: 16px;
  font-size: 14px;
  line-height: 1.8;

  &.ai {
    background: var(--bg-white);
    border: 1px solid var(--border-light);
    border-bottom-left-radius: 4px;
  }

  &.user {
    background: var(--primary-color);
    color: #fff;
    border-bottom-right-radius: 4px;
  }
}

.bubble-meta {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 8px;
  font-size: 11px;
  opacity: 0.85;
}

.score-badge {
  padding: 2px 10px;
  border-radius: var(--radius-round);
  font-weight: 700;

  &.score-high {
    background: rgba(103, 194, 58, 0.18);
    color: #67c23a;
  }

  &.score-mid {
    background: rgba(230, 162, 60, 0.18);
    color: #e6a23c;
  }

  &.score-low {
    background: rgba(245, 108, 108, 0.18);
    color: #f56c6c;
  }
}

.degraded-tag {
  padding: 2px 8px;
  border-radius: var(--radius-round);
  background: rgba(230, 162, 60, 0.15);
  color: #e6a23c;
}

.replay-btn {
  border: none;
  background: none;
  cursor: pointer;
  font-size: 13px;
  opacity: 0.6;

  &:hover {
    opacity: 1;
  }
}

.ref-points {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 10px;
}

.ref-chip {
  padding: 3px 10px;
  border-radius: var(--radius-round);
  background: rgba(255, 255, 255, 0.12);
  font-size: 11px;
}

.bubble.ai .ref-chip {
  background: var(--bg-color);
}

/* ===================== 输入区 ===================== */
.input-area {
  margin-top: 16px;
  background: var(--bg-white);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  padding: 14px;
}

.answer-input {
  width: 100%;
  border: none;
  resize: none;
  font-size: 14px;
  line-height: 1.8;
  outline: none;
  box-sizing: border-box;
}

.input-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 8px;
}

.mic-btn {
  width: 42px;
  height: 42px;
  border-radius: 50%;
  border: 1px solid var(--border-color);
  background: #fff;
  font-size: 18px;
  cursor: pointer;

  &:hover {
    border-color: var(--primary-color);
  }
}

.send-btn {
  padding: 0 26px;
  border: none;
  border-radius: var(--radius-round);
  background: var(--primary-color);
  color: #fff;
  font-size: 14px;
  cursor: pointer;

  &:disabled {
    opacity: 0.55;
    cursor: not-allowed;
  }
}

/* ===================== 侧边栏 ===================== */
.side-panel {
  width: 300px;
  flex-shrink: 0;
  position: relative;

  &.collapsed {
    width: 40px;
  }
}

.collapse-btn {
  position: absolute;
  left: -14px;
  top: 12px;
  z-index: 2;
  width: 28px;
  height: 28px;
  border-radius: 50%;
  border: 1px solid var(--border-light);
  background: var(--bg-white);
  cursor: pointer;
  font-size: 12px;
}

.panel-card {
  background: var(--bg-white);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  padding: 18px;
  margin-bottom: 16px;
}

.panel-title {
  font-size: 14px;
  font-weight: 700;
  margin-bottom: 12px;
}

.question-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  max-height: 320px;
  overflow-y: auto;
}

.question-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 10px;
  border-radius: var(--radius-md);
  font-size: 12px;
  cursor: pointer;

  &:hover {
    background: var(--bg-color);
  }

  &.active {
    background: rgba(64, 158, 255, 0.1);
  }
}

.q-order {
  width: 22px;
  height: 22px;
  border-radius: 50%;
  background: var(--bg-color);
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: 700;
  flex-shrink: 0;
}

.q-brief {
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: var(--text-regular);
}

.q-score {
  font-weight: 700;

  &.score-high {
    color: #67c23a;
  }

  &.score-mid {
    color: #e6a23c;
  }

  &.score-low {
    color: #f56c6c;
  }
}

.stat-row {
  display: flex;
  justify-content: space-between;
  font-size: 13px;
  color: var(--text-secondary);
  padding: 6px 0;

  strong {
    color: var(--text-primary);
  }
}

@media (max-width: 900px) {
  .side-panel {
    display: none;
  }
}
</style>
