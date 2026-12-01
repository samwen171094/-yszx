<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { getHotStages, getLearningOverview, getPlatformStats } from '@/api/home'
import type { HotStage, LearningOverview } from '@/types/home'
import { useUserStore } from '@/store/user'
import { useSiteStore } from '@/store/site'

const router = useRouter()
const userStore = useUserStore()
const siteStore = useSiteStore()

/** 引导完成记录的本地持久化键（P-M04 接口就绪后同步服务端，此前按原型 localStorage 口径） */
const GUIDE_DISMISS_KEY = 'yszx_portal_guide_dismissed'

// ===================== Hero 平台数据（P-H01） =====================
const statDisplay = reactive({
  questionCount: 0,
  studentCount: 0,
  interviewCount: 0,
  goodRate: 0
})

const heroStats = computed(() => [
  { key: 'questionCount' as const, value: statDisplay.questionCount, label: '精选面试题', suffix: '' },
  { key: 'studentCount' as const, value: statDisplay.studentCount, label: '注册学员', suffix: '' },
  { key: 'interviewCount' as const, value: statDisplay.interviewCount, label: 'AI面试次数', suffix: '' },
  { key: 'goodRate' as const, value: statDisplay.goodRate, label: '好评率', suffix: '%' }
])

/** 数字递增动画（ease-out cubic，1200ms，同原型） */
function animateCountUp(targets: Record<keyof typeof statDisplay, number>) {
  const duration = 1200
  const startTime = performance.now()

  function step(now: number) {
    const progress = Math.min((now - startTime) / duration, 1)
    const eased = 1 - Math.pow(1 - progress, 3)
    for (const key of Object.keys(targets) as Array<keyof typeof statDisplay>) {
      const target = targets[key]
      statDisplay[key] = progress < 1 ? Math.floor(eased * target) : target
    }
    if (progress < 1) requestAnimationFrame(step)
  }

  requestAnimationFrame(step)
}

// ===================== 热门阶段（P-H02） =====================
const hotStages = ref<HotStage[]>([])
const hotStagesLoading = ref(true)

// 阶段卡片图标与配色（阶段无图标字段，按序取色贴合原型视觉）
const stageEmojis = ['📚', '🧩', '🚀', '💡', '🛠️', '📊', '🎯', '⭐']
const stageColors = ['#667eea', '#f093fb', '#4facfe', '#43e97b', '#fa709a', '#fee140', '#a8edea', '#d299c2']

function stageVisual(index: number) {
  return {
    emoji: stageEmojis[index % stageEmojis.length],
    background: `linear-gradient(135deg, ${stageColors[index % stageColors.length]}20 0%, ${stageColors[index % stageColors.length]}10 100%)`
  }
}

function goStage(stage: HotStage) {
  router.push({ path: '/questions', query: { subjectId: stage.subjectId, stageId: stage.stageId } })
}

// ===================== 学习概览（P-H03，登录后展示） =====================
const overview = ref<LearningOverview | null>(null)
const overviewLoading = ref(false)

const weekBars = computed(() => {
  const trend = overview.value?.weekTrend ?? []
  const maxCount = Math.max(1, ...trend.map((item) => item.count))
  return trend.map((item, index) => ({
    label: item.date.slice(5),
    count: item.count,
    isToday: index === trend.length - 1,
    height: Math.max((item.count / maxCount) * 100, 6)
  }))
})

// ===================== 新手引导（三步引导弹层） =====================
const guideVisible = ref(false)

function dismissGuide() {
  guideVisible.value = false
  localStorage.setItem(GUIDE_DISMISS_KEY, '1')
  // TODO：P-M04 新手引导完成记录接口就绪后，此处上报服务端（guideFinished）
}

// ===================== 初始化 =====================
onMounted(async () => {
  const [stats, stages] = await Promise.all([getPlatformStats(), getHotStages()])
  animateCountUp({
    questionCount: stats.questionCount,
    studentCount: stats.studentCount,
    interviewCount: stats.interviewCount,
    goodRate: stats.goodRate
  })
  hotStages.value = stages
  hotStagesLoading.value = false

  if (userStore.isLoggedIn) {
    overviewLoading.value = true
    overview.value = await getLearningOverview()
    overviewLoading.value = false
  }

  // 服务端记录优先，其次本地记录；均未记录时展示引导
  const dismissed = localStorage.getItem(GUIDE_DISMISS_KEY)
  guideVisible.value = !overview.value?.guideFinished && !dismissed
})
</script>

<template>
  <div class="home">
    <!-- ===================== Hero 首屏 ===================== -->
    <section class="hero-section">
      <div class="hero-inner">
        <h1 class="hero-title">AI赋能的智能面试训练平台</h1>
        <p class="hero-subtitle">海量题库 × AI面试官 × 智能分析，助你轻松拿Offer</p>

        <div class="hero-actions">
          <el-button size="large" round class="hero-btn hero-btn-secondary" @click="router.push('/questions')">
            海量题库
          </el-button>
          <el-button size="large" round class="hero-btn hero-btn-primary" @click="router.push('/interview')">
            开始AI面试
          </el-button>
        </div>

        <div class="hero-stats">
          <div v-for="stat in heroStats" :key="stat.key" class="stat-item">
            <div class="stat-number">
              {{ stat.value.toLocaleString() }}{{ stat.suffix }}
            </div>
            <div class="stat-label">{{ stat.label }}</div>
          </div>
        </div>
      </div>
    </section>

    <!-- ===================== 快速开始 ===================== -->
    <section class="quick-start-section">
      <div class="container">
        <div class="quick-start-bar">
          <div class="quick-start-card qs-card-random" @click="router.push({ path: '/practice', query: { mode: 'random' } })">
            <div class="qs-icon">🎲</div>
            <div class="qs-info">
              <h4>随机练习10题</h4>
              <p>随机抽取题目，检验知识储备</p>
            </div>
          </div>
          <div class="quick-start-card qs-card-ai" @click="router.push('/interview')">
            <div class="qs-icon">🤖</div>
            <div class="qs-info">
              <h4>开始AI面试</h4>
              <p>AI面试官模拟真实面试场景</p>
            </div>
          </div>
          <div class="quick-start-card qs-card-continue" @click="router.push({ path: '/practice', query: { continue: 'true' } })">
            <div class="qs-icon">▶️</div>
            <div class="qs-info">
              <h4>继续上次学习</h4>
              <p>回到上次练习的位置继续刷题</p>
            </div>
          </div>
          <div class="quick-start-card qs-card-route" @click="router.push('/routes')">
            <div class="qs-icon">🗺️</div>
            <div class="qs-info">
              <h4>规划学习路线</h4>
              <p>根据方向定制专属学习路径</p>
            </div>
          </div>
        </div>
      </div>
    </section>

    <!-- ===================== 核心功能 ===================== -->
    <section class="section">
      <div class="container">
        <div class="section-title">
          <h2>核心功能</h2>
          <p>全方位助力你的面试准备</p>
        </div>

        <div class="feature-grid">
          <div class="feature-card" @click="router.push('/questions')">
            <div class="feature-icon">📚</div>
            <h3>海量题库</h3>
            <p>覆盖Java、Python、前端、数据库等主流技术栈，持续更新</p>
          </div>
          <div class="feature-card" @click="router.push('/interview')">
            <div class="feature-icon">🤖</div>
            <h3>AI模拟面试</h3>
            <p>真实模拟面试场景，AI面试官实时评分点评</p>
          </div>
          <div class="feature-card" @click="router.push('/practice')">
            <div class="feature-icon">✏️</div>
            <h3>刷题练习</h3>
            <p>顺序刷题、随机刷题、模拟考试，多种模式</p>
          </div>
          <div class="feature-card" @click="router.push('/routes')">
            <div class="feature-icon">🗺️</div>
            <h3>学习路线</h3>
            <p>9大学科方向，精选B站核心课程，从入门到就业体系化学习</p>
          </div>
        </div>
      </div>
    </section>

    <!-- ===================== 继续学习（学习统计 + 近 7 天练习） ===================== -->
    <section class="continue-section">
      <div class="container">
        <div class="section-title">
          <h2>继续学习</h2>
          <p>坚持每日练习，持续进步</p>
        </div>

        <div class="continue-grid">
          <!-- 学习统计 -->
          <div class="continue-card" v-loading="overviewLoading">
            <div class="card-header-custom">
              <h3>📊 学习统计</h3>
              <span class="card-link" @click="router.push('/profile')">查看全部 →</span>
            </div>

            <div v-if="userStore.isLoggedIn && overview" class="stats-badges">
              <div class="stat-badge-item">
                <div class="badge-icon">🔥</div>
                <div class="badge-value streak-value">{{ overview.learningStats.consecutiveDays }}</div>
                <div class="badge-label">天连续学习</div>
              </div>
              <div class="stat-badge-item">
                <div class="badge-icon">🎯</div>
                <div class="badge-value accuracy-value">{{ overview.learningStats.accuracyRate }}</div>
                <div class="badge-label">% 正确率</div>
              </div>
              <div class="stat-badge-item">
                <div class="badge-icon">📝</div>
                <div class="badge-value total-value">{{ overview.learningStats.totalPracticeCount }}</div>
                <div class="badge-label">总练习数</div>
              </div>
            </div>
            <div v-else class="login-guide">
              <p>登录后查看你的学习统计数据</p>
              <el-button type="primary" round @click="router.push('/login')">去登录</el-button>
            </div>
          </div>

          <!-- 近 7 天练习 -->
          <div class="continue-card" v-loading="overviewLoading">
            <div class="card-header-custom">
              <h3>📈 近7天练习</h3>
              <span v-if="userStore.isLoggedIn && overview" class="today-count">
                今日已刷 <strong>{{ overview.todayCount }}</strong> 题
              </span>
            </div>

            <div v-if="userStore.isLoggedIn && overview" class="chart-container">
              <div class="bar-chart">
                <div
                  v-for="bar in weekBars"
                  :key="bar.label"
                  class="bar-item"
                  :class="{ today: bar.isToday }"
                >
                  <div class="bar-wrapper">
                    <span class="bar-value">{{ bar.count }}</span>
                    <div class="bar" :style="{ height: `${bar.height}%` }"></div>
                    <span class="bar-label">{{ bar.label }}</span>
                  </div>
                </div>
              </div>
            </div>
            <div v-else class="login-guide">
              <p>登录后查看近 7 天练习趋势</p>
              <el-button type="primary" round @click="router.push('/login')">去登录</el-button>
            </div>
          </div>
        </div>
      </div>
    </section>

    <!-- ===================== 热门阶段 ===================== -->
    <section class="section hot-stage-section">
      <div class="container">
        <div class="section-title">
          <h2>热门阶段</h2>
          <p>选择你的技术方向，开始学习</p>
        </div>

        <div v-if="hotStages.length" v-loading="hotStagesLoading" class="category-grid">
          <div
            v-for="(stage, index) in hotStages"
            :key="stage.stageId"
            class="category-card"
            @click="goStage(stage)"
          >
            <div class="category-icon" :style="{ background: stageVisual(index).background }">
              {{ stageVisual(index).emoji }}
            </div>
            <div class="category-info">
              <h4>{{ stage.stageName }}</h4>
              <p>{{ stage.questionCount }} 道题目</p>
            </div>
          </div>
        </div>
        <el-empty v-else v-loading="hotStagesLoading" description="题目筹备中，敬请期待" />
      </div>
    </section>

    <!-- ===================== AI 面试介绍 ===================== -->
    <section class="ai-section">
      <div class="container">
        <div class="ai-content">
          <div class="ai-info">
            <span class="ai-badge">🤖 AI驱动</span>
            <h2>AI模拟面试官</h2>
            <p>
              基于RAG知识库和大语言模型，打造真实的面试体验。AI面试官会根据你的回答实时调整问题难度，
              并给出专业的评分和建议。
            </p>

            <div class="ai-features">
              <div class="ai-feature-item"><span>✓</span><span>智能出题，千人千面</span></div>
              <div class="ai-feature-item"><span>✓</span><span>实时评分，即时反馈</span></div>
              <div class="ai-feature-item"><span>✓</span><span>面试报告，精准分析</span></div>
              <div class="ai-feature-item"><span>✓</span><span>海量知识，持续更新</span></div>
            </div>

            <el-button size="large" round class="hero-btn hero-btn-primary" @click="router.push('/interview')">
              立即体验
            </el-button>
          </div>

          <!-- 演示对话（静态展示，同原型） -->
          <div class="ai-demo">
            <div class="demo-header">
              <div class="demo-avatar">🤖</div>
              <div class="demo-title">
                <h4>AI面试官</h4>
                <p>正在面试中...</p>
              </div>
            </div>

            <div class="demo-chat">
              <div class="chat-message ai">
                你好，我是你的AI面试官。今天我们来进行一场AI应用开发的面试，请问你有多少年的AI应用开发经验？
              </div>
              <div class="chat-message user">
                我有2年的AI应用开发经验，主要做RAG检索增强和Agent智能体项目。
              </div>
              <div class="chat-message ai">
                很好。那请问你对Spring的IoC和DI有什么理解？能举例说明吗？
              </div>
            </div>

            <div class="demo-input">
              <input type="text" placeholder="输入你的回答..." disabled />
              <button disabled>➤</button>
            </div>
          </div>
        </div>
      </div>
    </section>

    <!-- ===================== 新手引导 ===================== -->
    <div v-if="guideVisible" class="onboarding-overlay">
      <div class="onboarding-modal">
        <div class="ob-welcome-icon">🚀</div>
        <h2>欢迎来到{{ siteStore.siteName }}</h2>
        <p class="ob-subtitle">三步开启你的面试备战之旅</p>

        <div class="ob-dots">
          <span class="ob-dot active"></span>
          <span class="ob-dot"></span>
          <span class="ob-dot"></span>
        </div>

        <div class="ob-steps">
          <div class="ob-step">
            <span class="ob-step-num">1</span>
            <span class="ob-step-icon">📂</span>
            <div class="ob-step-info">
              <h5>选择技术方向</h5>
              <p>在热门阶段中选择你要准备的技术栈，Java、前端、Python等任你挑选</p>
            </div>
          </div>
          <div class="ob-step">
            <span class="ob-step-num">2</span>
            <span class="ob-step-icon">✏️</span>
            <div class="ob-step-info">
              <h5>开始刷题练习</h5>
              <p>顺序刷题、随机刷题、模拟考试多种模式，AI智能推荐提升效率</p>
            </div>
          </div>
          <div class="ob-step">
            <span class="ob-step-num">3</span>
            <span class="ob-step-icon">🤖</span>
            <div class="ob-step-info">
              <h5>AI面试检验</h5>
              <p>AI面试官模拟真实面试，智能评分点评，精准定位知识薄弱点</p>
            </div>
          </div>
        </div>

        <button class="ob-start-btn" @click="dismissGuide">开始学习</button>
        <button class="ob-skip" @click="dismissGuide">跳过引导</button>
      </div>
    </div>
  </div>
</template>

<style scoped lang="scss">
.container {
  max-width: 1200px;
  margin: 0 auto;
  padding: 0 24px;
}

/* ===================== Hero 首屏 ===================== */
.hero-section {
  background: var(--brand-gradient);
  padding: 80px 0;
  color: #fff;
  text-align: center;
  position: relative;
  overflow: hidden;

  &::before {
    content: '';
    position: absolute;
    top: -50%;
    left: -50%;
    width: 200%;
    height: 200%;
    background: radial-gradient(circle, rgba(255, 255, 255, 0.1) 0%, transparent 60%);
    animation: hero-pulse 8s ease-in-out infinite;
  }
}

@keyframes hero-pulse {
  0%,
  100% {
    transform: scale(1);
  }
  50% {
    transform: scale(1.1);
  }
}

.hero-inner {
  position: relative;
  z-index: 1;
  max-width: 1200px;
  margin: 0 auto;
  padding: 0 24px;
}

.hero-title {
  font-size: 48px;
  font-weight: 700;
  margin: 0 0 16px;
  animation: fade-in-up 0.8s ease;
}

.hero-subtitle {
  font-size: 20px;
  opacity: 0.9;
  margin: 0 0 40px;
  animation: fade-in-up 0.8s ease 0.2s backwards;
}

@keyframes fade-in-up {
  from {
    opacity: 0;
    transform: translateY(30px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

.hero-actions {
  display: flex;
  gap: 16px;
  justify-content: center;
  animation: fade-in-up 0.8s ease 0.4s backwards;
}

.hero-btn {
  padding: 16px 32px;
  font-size: 16px;
  border-radius: 30px;
}

/* 覆盖 element-plus 相邻按钮默认左边距（容器已用 gap 控制间距） */
.hero-actions .hero-btn {
  margin: 0;
}

.hero-btn-primary {
  background: #fff;
  color: #667eea;
  border-color: #fff;

  &:hover,
  &:focus {
    background: #fff;
    color: #667eea;
    border-color: #fff;
    transform: translateY(-3px);
    box-shadow: 0 8px 24px rgba(0, 0, 0, 0.2);
  }
}

.hero-btn-secondary {
  background: rgba(255, 255, 255, 0.2);
  color: #fff;
  border: 2px solid #fff;

  &:hover,
  &:focus {
    background: rgba(255, 255, 255, 0.3);
    color: #fff;
    border-color: #fff;
  }
}

.hero-stats {
  display: flex;
  justify-content: center;
  gap: 60px;
  margin-top: 60px;
  animation: fade-in-up 0.8s ease 0.6s backwards;
}

.stat-item {
  text-align: center;
}

.stat-number {
  font-size: 42px;
  font-weight: 700;
  margin-bottom: 8px;
}

.stat-label {
  font-size: 14px;
  opacity: 0.8;
}

/* ===================== 快速开始 ===================== */
.quick-start-section {
  background: #fff;
  padding: 40px 0;
  border-bottom: 1px solid var(--border-light);
}

.quick-start-bar {
  display: flex;
  gap: 20px;
  justify-content: center;
}

.quick-start-card {
  flex: 1;
  max-width: 360px;
  border-radius: 16px;
  padding: 28px 24px;
  display: flex;
  align-items: center;
  gap: 20px;
  cursor: pointer;
  transition: var(--transition);
  position: relative;
  overflow: hidden;
  color: #fff;

  &::after {
    content: '';
    position: absolute;
    top: 0;
    left: -100%;
    width: 100%;
    height: 100%;
    background: linear-gradient(90deg, rgba(255, 255, 255, 0.15), transparent);
    transition: left 0.5s ease;
  }

  &:hover {
    transform: translateY(-4px);
    box-shadow: 0 12px 32px rgba(0, 0, 0, 0.18);

    &::after {
      left: 100%;
    }
  }

  .qs-icon {
    width: 56px;
    height: 56px;
    background: rgba(255, 255, 255, 0.2);
    border-radius: 14px;
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 28px;
    flex-shrink: 0;
  }

  .qs-info {
    flex: 1;

    h4 {
      font-size: 17px;
      font-weight: 600;
      margin: 0 0 4px;
    }

    p {
      font-size: 13px;
      opacity: 0.85;
      margin: 0;
    }
  }
}

.qs-card-random {
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
}

.qs-card-ai {
  background: linear-gradient(135deg, #f093fb 0%, #f5576c 100%);
}

.qs-card-continue {
  background: linear-gradient(135deg, #4facfe 0%, #00f2fe 100%);
}

.qs-card-route {
  background: linear-gradient(135deg, #43e97b 0%, #38f9d7 100%);
}

/* ===================== 通用区块 ===================== */
.section {
  padding: 80px 0;
}

.section-title {
  text-align: center;
  margin-bottom: 48px;

  h2 {
    font-size: 32px;
    font-weight: 700;
    color: var(--text-primary);
    margin: 0 0 12px;
  }

  p {
    color: var(--text-secondary);
    font-size: 16px;
    margin: 0;
  }
}

/* ===================== 核心功能 ===================== */
.feature-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 24px;
}

.feature-card {
  background: #fff;
  border-radius: 16px;
  padding: 32px 24px;
  text-align: center;
  transition: var(--transition);
  cursor: pointer;

  &:hover {
    transform: translateY(-8px);
    box-shadow: 0 12px 32px rgba(0, 0, 0, 0.1);
  }

  h3 {
    font-size: 18px;
    font-weight: 600;
    margin: 0 0 10px;
    color: var(--text-primary);
  }

  p {
    font-size: 14px;
    color: var(--text-secondary);
    line-height: 1.6;
    margin: 0;
  }
}

.feature-icon {
  width: 72px;
  height: 72px;
  margin: 0 auto 20px;
  background: var(--brand-gradient);
  border-radius: 20px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 36px;
}

/* ===================== 继续学习 ===================== */
.continue-section {
  background: var(--bg-color);
  padding: 60px 0;
}

.continue-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 24px;
}

.continue-card {
  background: #fff;
  border-radius: 16px;
  padding: 28px;
  transition: var(--transition);
  min-height: 240px;

  &:hover {
    box-shadow: var(--shadow-md);
  }
}

.card-header-custom {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 20px;

  h3 {
    font-size: 18px;
    font-weight: 600;
    color: var(--text-primary);
    margin: 0;
  }
}

.card-link {
  font-size: 13px;
  color: var(--primary-color);
  cursor: pointer;

  &:hover {
    text-decoration: underline;
  }
}

.today-count {
  font-size: 13px;
  color: var(--text-secondary);

  strong {
    color: var(--primary-color);
  }
}

.stats-badges {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 16px;
}

.stat-badge-item {
  text-align: center;
  padding: 20px 12px;
  background: var(--bg-color);
  border-radius: 12px;

  .badge-icon {
    font-size: 28px;
    margin-bottom: 8px;
  }

  .badge-value {
    font-size: 24px;
    font-weight: 700;
    color: var(--text-primary);

    &.streak-value {
      color: #f5576c;
    }

    &.accuracy-value {
      color: var(--success-color);
    }

    &.total-value {
      color: var(--primary-color);
    }
  }

  .badge-label {
    font-size: 12px;
    color: var(--text-secondary);
    margin-top: 4px;
  }
}

.login-guide {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 16px;
  min-height: 160px;
  color: var(--text-secondary);
  font-size: 14px;

  p {
    margin: 0;
  }
}

/* 近 7 天柱状图（纯 CSS，同原型） */
.chart-container {
  padding-top: 8px;
}

.bar-chart {
  display: flex;
  align-items: flex-end;
  gap: 12px;
  height: 140px;
  padding-bottom: 28px;
  position: relative;
  border-bottom: 1px solid var(--border-light);
}

.bar-item {
  flex: 1;

  .bar-wrapper {
    position: relative;
    display: flex;
    flex-direction: column;
    align-items: center;
    width: 100%;
    height: 100%;
    justify-content: flex-end;
    gap: 6px;
  }

  .bar {
    width: 100%;
    max-width: 36px;
    border-radius: 6px 6px 0 0;
    background: linear-gradient(180deg, #667eea 0%, #764ba2 100%);
    transition: height 0.8s cubic-bezier(0.4, 0, 0.2, 1);
    min-height: 4px;
  }

  .bar-value {
    font-size: 11px;
    font-weight: 600;
    color: var(--text-secondary);
  }

  .bar-label {
    font-size: 11px;
    color: var(--text-secondary);
    position: absolute;
    bottom: -24px;
    white-space: nowrap;
  }

  &.today {
    .bar {
      background: linear-gradient(180deg, #f093fb 0%, #f5576c 100%);
    }

    .bar-value {
      color: #f5576c;
    }
  }
}

/* ===================== 热门阶段 ===================== */
.hot-stage-section {
  background: #f8f9fe;
}

.category-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 20px;
}

.category-card {
  background: #fff;
  border-radius: 12px;
  padding: 24px;
  display: flex;
  align-items: center;
  gap: 16px;
  transition: var(--transition);
  cursor: pointer;

  &:hover {
    transform: translateX(8px);
    box-shadow: var(--shadow-md);
  }
}

.category-icon {
  width: 56px;
  height: 56px;
  border-radius: 14px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 28px;
  flex-shrink: 0;
}

.category-info {
  min-width: 0;

  h4 {
    font-size: 16px;
    font-weight: 600;
    color: var(--text-primary);
    margin: 0 0 4px;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  p {
    font-size: 13px;
    color: var(--text-secondary);
    margin: 0;
  }
}

/* ===================== AI 面试介绍 ===================== */
.ai-section {
  background: linear-gradient(135deg, #1a1a2e 0%, #16213e 100%);
  padding: 80px 0;
  color: #fff;
}

.ai-content {
  display: flex;
  align-items: center;
  gap: 60px;
}

.ai-info {
  flex: 1;
}

.ai-badge {
  display: inline-block;
  padding: 6px 16px;
  background: rgba(255, 255, 255, 0.1);
  border-radius: 20px;
  font-size: 13px;
  margin-bottom: 20px;
}

.ai-info h2 {
  font-size: 36px;
  font-weight: 700;
  margin: 0 0 16px;
}

.ai-info > p {
  font-size: 16px;
  opacity: 0.8;
  margin: 0 0 32px;
  line-height: 1.8;
}

.ai-features {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 16px;
  margin-bottom: 32px;
}

.ai-feature-item {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 14px;

  span:first-child {
    width: 24px;
    height: 24px;
    background: rgba(103, 194, 58, 0.2);
    border-radius: 50%;
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 12px;
    flex-shrink: 0;
  }
}

.ai-demo {
  flex: 1;
  background: rgba(255, 255, 255, 0.05);
  border-radius: 20px;
  padding: 32px;
  border: 1px solid rgba(255, 255, 255, 0.1);
}

.demo-header {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 24px;
}

.demo-avatar {
  width: 48px;
  height: 48px;
  background: var(--brand-gradient);
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 24px;
}

.demo-title {
  h4 {
    font-size: 16px;
    font-weight: 600;
    margin: 0;
  }

  p {
    font-size: 12px;
    opacity: 0.7;
    margin: 0;
  }
}

.demo-chat {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.chat-message {
  max-width: 80%;
  padding: 12px 16px;
  border-radius: 16px;
  font-size: 14px;
  line-height: 1.6;

  &.ai {
    background: rgba(103, 194, 58, 0.2);
    border-bottom-left-radius: 4px;
  }

  &.user {
    background: rgba(64, 158, 255, 0.3);
    align-self: flex-end;
    border-bottom-right-radius: 4px;
  }
}

.demo-input {
  margin-top: 20px;
  display: flex;
  gap: 12px;

  input {
    flex: 1;
    padding: 12px 16px;
    border-radius: 24px;
    border: none;
    background: rgba(255, 255, 255, 0.1);
    color: #fff;
    font-size: 14px;

    &::placeholder {
      color: rgba(255, 255, 255, 0.5);
    }
  }

  button {
    width: 44px;
    height: 44px;
    border-radius: 50%;
    border: none;
    background: var(--primary-color);
    color: #fff;
    font-size: 18px;
    opacity: 0.6;
  }
}

/* ===================== 新手引导 ===================== */
.onboarding-overlay {
  position: fixed;
  top: 0;
  left: 0;
  width: 100%;
  height: 100%;
  background: rgba(0, 0, 0, 0.65);
  z-index: 9999;
  display: flex;
  align-items: center;
  justify-content: center;
  animation: guide-fade-in 0.4s ease;
}

@keyframes guide-fade-in {
  from {
    opacity: 0;
  }
  to {
    opacity: 1;
  }
}

.onboarding-modal {
  background: #fff;
  border-radius: 20px;
  padding: 40px 36px;
  max-width: 520px;
  width: 90%;
  text-align: center;
  animation: fade-in-up 0.5s ease 0.1s backwards;

  h2 {
    font-size: 24px;
    font-weight: 700;
    color: var(--text-primary);
    margin: 0 0 8px;
  }
}

.ob-welcome-icon {
  font-size: 56px;
  margin-bottom: 16px;
}

.ob-subtitle {
  font-size: 14px;
  color: var(--text-secondary);
  margin: 0 0 32px;
}

.ob-dots {
  display: flex;
  justify-content: center;
  gap: 8px;
  margin-bottom: 24px;
}

.ob-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: var(--border-color);
  transition: var(--transition);

  &.active {
    width: 24px;
    border-radius: 4px;
    background: var(--brand-gradient);
  }
}

.ob-steps {
  display: flex;
  flex-direction: column;
  gap: 16px;
  margin-bottom: 32px;
  text-align: left;
}

.ob-step {
  display: flex;
  align-items: flex-start;
  gap: 16px;
  padding: 16px 20px;
  background: var(--bg-color);
  border-radius: 12px;
  transition: var(--transition);

  &:hover {
    background: #eef0f6;
  }

  .ob-step-num {
    width: 32px;
    height: 32px;
    border-radius: 50%;
    background: var(--brand-gradient);
    color: #fff;
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 14px;
    font-weight: 600;
    flex-shrink: 0;
  }

  .ob-step-icon {
    font-size: 28px;
    flex-shrink: 0;
  }

  .ob-step-info {
    h5 {
      font-size: 15px;
      font-weight: 600;
      color: var(--text-primary);
      margin: 0 0 2px;
    }

    p {
      font-size: 13px;
      color: var(--text-secondary);
      margin: 0;
    }
  }
}

.ob-start-btn {
  padding: 14px 48px;
  font-size: 16px;
  border-radius: 30px;
  background: var(--brand-gradient);
  color: #fff;
  border: none;
  cursor: pointer;
  font-weight: 600;
  transition: var(--transition);

  &:hover {
    transform: translateY(-3px);
    box-shadow: 0 8px 24px rgba(102, 126, 234, 0.4);
  }
}

.ob-skip {
  display: block;
  margin: 16px auto 0;
  font-size: 13px;
  color: var(--text-secondary);
  cursor: pointer;
  background: none;
  border: none;
  text-decoration: underline;

  &:hover {
    color: var(--text-primary);
  }
}

/* ===================== 响应式 ===================== */
@media (max-width: 1024px) {
  .feature-grid,
  .category-grid {
    grid-template-columns: repeat(2, 1fr);
  }

  .continue-grid {
    grid-template-columns: 1fr;
  }

  .ai-content {
    flex-direction: column;
  }

  .quick-start-bar {
    flex-direction: column;
    align-items: center;
  }

  .quick-start-card {
    max-width: 100%;
    width: 100%;
  }
}

@media (max-width: 768px) {
  .hero-title {
    font-size: 32px;
  }

  .hero-stats {
    flex-direction: column;
    gap: 24px;
  }

  .feature-grid,
  .category-grid {
    grid-template-columns: 1fr;
  }

  .stats-badges {
    gap: 8px;
  }

  .stat-badge-item {
    padding: 16px 8px;

    .badge-value {
      font-size: 20px;
    }
  }

  .onboarding-modal {
    padding: 28px 20px;
  }

  .quick-start-card {
    padding: 20px 16px;
  }

  .bar-chart {
    height: 100px;
    gap: 8px;
  }

  .section {
    padding: 56px 0;
  }
}
</style>
