<script setup lang="ts">
import { nextTick, onMounted, onUnmounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import * as echarts from 'echarts'
import { ElMessage } from 'element-plus'
import { getInterviewReport, regenerateInterviewReport } from '@/api/interview'
import type { InterviewReport } from '@/types/interview'

const route = useRoute()
const router = useRouter()
const reportId = Number(route.params.id)

const loading = ref(true)
const regenerating = ref(false)
const report = ref<InterviewReport | null>(null)
const ringEl = ref<HTMLDivElement>()
const radarEl = ref<HTMLDivElement>()
let ringChart: echarts.ECharts | null = null
let radarChart: echarts.ECharts | null = null

const difficultyLabel: Record<number, string> = { 1: '简单', 2: '中等', 3: '困难' }

onMounted(load)
onUnmounted(() => {
  ringChart?.dispose()
  radarChart?.dispose()
})

async function load() {
  loading.value = true
  try {
    report.value = await getInterviewReport(reportId)
    await nextTick()
    renderCharts()
  } finally {
    loading.value = false
  }
}

function renderCharts() {
  if (!report.value) return
  // 综合评分环形图
  if (ringEl.value) {
    ringChart = echarts.init(ringEl.value)
    ringChart.setOption({
      series: [
        {
          type: 'pie',
          radius: ['72%', '90%'],
          avoidLabelOverlap: false,
          label: { show: false },
          data: [
            { value: report.value.overallScore, itemStyle: { color: '#667eea' } },
            { value: 10 - report.value.overallScore, itemStyle: { color: '#eef1f5' } }
          ]
        }
      ]
    })
  }
  // 六维雷达
  if (radarEl.value) {
    radarChart = echarts.init(radarEl.value)
    const dims = Object.entries(report.value.dimensions)
    radarChart.setOption({
      radar: {
        indicator: dims.map(([name]) => ({ name, max: 10 })),
        radius: '62%',
        axisName: { color: '#606266', fontSize: 12 }
      },
      series: [
        {
          type: 'radar',
          data: [
            {
              value: dims.map(([, score]) => score),
              areaStyle: { color: 'rgba(102, 126, 234, 0.25)' },
              lineStyle: { color: '#667eea' },
              itemStyle: { color: '#667eea' }
            }
          ]
        }
      ]
    })
  }
}

async function regenerate() {
  regenerating.value = true
  try {
    report.value = await regenerateInterviewReport(reportId)
    await nextTick()
    renderCharts()
    ElMessage.success('报告已重新生成')
  } finally {
    regenerating.value = false
  }
}

function trendText(): { text: string; cls: string } | null {
  const delta = report.value?.trendDelta
  if (delta == null) return null
  if (delta > 0) return { text: `相比上次 ↑ +${delta.toFixed(1)}`, cls: 'up' }
  if (delta < 0) return { text: `相比上次 ↓ ${delta.toFixed(1)}`, cls: 'down' }
  return { text: '相比上次 持平', cls: 'flat' }
}

function dimensionClass(score: number): string {
  return score >= 8 ? 'dim-high' : score >= 6 ? 'dim-mid' : 'dim-low'
}

function scoreClass(score: number): string {
  return score >= 8 ? 'score-high' : score >= 6 ? 'score-mid' : 'score-low'
}
</script>

<template>
  <div class="report-page" v-loading="loading">
    <div class="page-header">
      <div class="header-inner">
        <div>
          <h1 class="page-title">面试报告</h1>
          <p v-if="report" class="page-subtitle">
            {{ report.subjectName }} · {{ difficultyLabel[report.difficulty] }} · {{ report.completedAt?.slice(0, 16).replace('T', ' ') }}
          </p>
        </div>
        <div class="header-actions">
          <button class="ghost-btn" @click="router.push('/interview-history')">查看历史记录</button>
          <button class="ghost-btn" :disabled="regenerating" @click="regenerate">
            {{ regenerating ? '生成中...' : '重新生成报告' }}
          </button>
          <button class="primary-btn" @click="router.push('/interview')">再来一次</button>
        </div>
      </div>
    </div>

    <template v-if="report">
      <!-- 总分区 -->
      <div class="score-section">
        <div class="ring-wrap">
          <div ref="ringEl" class="ring-chart"></div>
          <div class="ring-center">
            <div class="ring-value">{{ report.overallScore.toFixed(1) }}</div>
            <div class="ring-label">综合评分</div>
          </div>
          <div v-if="trendText()" class="trend-tag" :class="trendText()!.cls">{{ trendText()!.text }}</div>
        </div>
        <div class="score-detail">
          <div class="detail-item">
            <span class="detail-label">回答准确度</span>
            <strong>{{ report.overallScore.toFixed(1) }}/10</strong>
          </div>
          <div class="detail-item">
            <span class="detail-label">答题数量</span>
            <strong>{{ report.questionReviews.filter((q) => q.answered).length }}/{{ report.questionReviews.length }}</strong>
          </div>
          <div class="detail-item">
            <span class="detail-label">AI 快照题占比</span>
            <strong>{{ report.aiCoverage }}%</strong>
          </div>
        </div>
      </div>

      <!-- 能力分析 -->
      <div class="section-card">
        <div class="section-title">🎯 能力分析</div>
        <div class="dim-grid">
          <div v-for="(score, name) in report.dimensions" :key="name" class="dim-card" :class="dimensionClass(score)">
            <div class="dim-score">{{ score }}</div>
            <div class="dim-name">{{ name }}</div>
          </div>
        </div>
        <div ref="radarEl" class="radar-chart"></div>
      </div>

      <!-- 优缺点 -->
      <div class="two-col">
        <div class="section-card">
          <div class="section-title">✅ 优点</div>
          <ul class="plain-list">
            <li v-for="(item, index) in report.strengths" :key="index">{{ item }}</li>
          </ul>
        </div>
        <div class="section-card">
          <div class="section-title">📌 待提升</div>
          <div v-for="(item, index) in report.weaknesses" :key="index" class="weak-item">
            <div class="weak-problem">{{ item.problem }}</div>
            <div class="weak-advice">💡 {{ item.advice }}</div>
          </div>
        </div>
      </div>

      <!-- 改进建议 -->
      <div class="section-card">
        <div class="section-title">📝 改进建议</div>
        <ol class="suggest-list">
          <li v-for="(item, index) in report.suggestions" :key="index">{{ item }}</li>
        </ol>
      </div>

      <!-- 能力提升建议 -->
      <div class="section-card">
        <div class="section-title">🚀 能力提升建议</div>
        <div class="card-grid">
          <div v-for="(card, index) in report.improveCards" :key="index" class="improve-card">
            <div class="improve-type">{{ card.type }}</div>
            <div class="improve-content">{{ card.content }}</div>
          </div>
        </div>
      </div>

      <!-- 面试回放 -->
      <div class="section-card" id="replay">
        <div class="section-title">🎬 面试回放</div>
        <div v-for="review in report.questionReviews" :key="review.order" class="review-item">
          <div class="review-head">
            <span class="review-order">第 {{ review.order }} 题</span>
            <span class="score-badge" :class="scoreClass(review.score)">
              {{ review.score.toFixed(1) }} 分
            </span>
          </div>
          <div class="review-question">{{ review.questionText }}</div>
          <div class="review-answer">
            <span class="answer-label">你的回答：</span>
            {{ review.studentAnswer || '（未作答）' }}
          </div>
          <div v-if="review.feedback" class="review-feedback">💬 {{ review.feedback }}</div>
        </div>
      </div>
    </template>
  </div>
</template>

<style scoped lang="scss">
.report-page {
  max-width: 980px;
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
  flex-wrap: wrap;
}

.page-title {
  margin: 0 0 6px;
  font-size: 26px;
}

.page-subtitle {
  margin: 0;
  color: var(--text-secondary);
  font-size: 13px;
}

.header-actions {
  display: flex;
  gap: 10px;
}

.primary-btn,
.ghost-btn {
  padding: 9px 20px;
  border-radius: var(--radius-md);
  font-size: 13px;
  cursor: pointer;

  &:disabled {
    opacity: 0.55;
    cursor: not-allowed;
  }
}

.primary-btn {
  border: none;
  background: var(--primary-color);
  color: #fff;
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

/* 总分区 */
.score-section {
  display: flex;
  gap: 32px;
  align-items: center;
  background: var(--bg-white);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  padding: 28px 32px;
  margin-bottom: 20px;
  flex-wrap: wrap;
}

.ring-wrap {
  position: relative;
  width: 180px;
  height: 180px;
  flex-shrink: 0;
}

.ring-chart {
  width: 100%;
  height: 100%;
}

.ring-center {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  pointer-events: none;
}

.ring-value {
  font-size: 36px;
  font-weight: 700;
  color: #667eea;
}

.ring-label {
  font-size: 12px;
  color: var(--text-secondary);
}

.trend-tag {
  position: absolute;
  bottom: -14px;
  left: 50%;
  transform: translateX(-50%);
  white-space: nowrap;
  padding: 3px 12px;
  border-radius: var(--radius-round);
  font-size: 12px;
  font-weight: 600;

  &.up {
    background: rgba(103, 194, 58, 0.15);
    color: #67c23a;
  }

  &.down {
    background: rgba(245, 108, 108, 0.15);
    color: #f56c6c;
  }

  &.flat {
    background: rgba(230, 162, 60, 0.15);
    color: #e6a23c;
  }
}

.score-detail {
  flex: 1;
  min-width: 220px;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.detail-item {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 10px 16px;
  background: var(--bg-color);
  border-radius: var(--radius-md);
  font-size: 14px;

  .detail-label {
    color: var(--text-secondary);
  }
}

/* 通用区块 */
.section-card {
  background: var(--bg-white);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  padding: 24px 28px;
  margin-bottom: 20px;
}

.section-title {
  font-size: 16px;
  font-weight: 700;
  margin-bottom: 16px;
}

.dim-grid {
  display: grid;
  grid-template-columns: repeat(6, 1fr);
  gap: 12px;
  margin-bottom: 12px;
}

.dim-card {
  text-align: center;
  padding: 14px 8px;
  border-radius: var(--radius-md);

  &.dim-high {
    background: rgba(103, 194, 58, 0.1);
    color: #67c23a;
  }

  &.dim-mid {
    background: rgba(230, 162, 60, 0.1);
    color: #e6a23c;
  }

  &.dim-low {
    background: rgba(245, 108, 108, 0.1);
    color: #f56c6c;
  }
}

.dim-score {
  font-size: 22px;
  font-weight: 700;
}

.dim-name {
  font-size: 12px;
  margin-top: 2px;
  color: var(--text-regular);
}

.radar-chart {
  height: 320px;
}

.two-col {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 20px;

  .section-card {
    margin-bottom: 20px;
  }
}

.plain-list {
  padding-left: 18px;
  margin: 0;

  li {
    font-size: 14px;
    color: var(--text-regular);
    line-height: 2;
  }
}

.weak-item {
  padding: 12px 0;
  border-bottom: 1px dashed var(--border-light);

  &:last-child {
    border-bottom: none;
  }
}

.weak-problem {
  font-size: 14px;
  font-weight: 600;
  margin-bottom: 4px;
}

.weak-advice {
  font-size: 13px;
  color: var(--text-secondary);
}

.suggest-list {
  padding-left: 20px;
  margin: 0;

  li {
    font-size: 14px;
    color: var(--text-regular);
    line-height: 2.2;
  }
}

.card-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 14px;
}

.improve-card {
  padding: 18px;
  border-radius: var(--radius-md);
  background: var(--bg-color);
  border: 1px solid var(--border-light);
}

.improve-type {
  display: inline-block;
  padding: 2px 12px;
  border-radius: var(--radius-round);
  background: #ecf5ff;
  color: var(--primary-color);
  font-size: 12px;
  margin-bottom: 10px;
}

.improve-content {
  font-size: 13px;
  color: var(--text-regular);
  line-height: 1.8;
}

/* 回放 */
.review-item {
  padding: 16px 0;
  border-bottom: 1px solid var(--border-light);

  &:last-child {
    border-bottom: none;
  }
}

.review-head {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 8px;
}

.review-order {
  font-weight: 700;
  font-size: 13px;
}

.score-badge {
  padding: 2px 10px;
  border-radius: var(--radius-round);
  font-size: 12px;
  font-weight: 700;

  &.score-high {
    background: rgba(103, 194, 58, 0.15);
    color: #67c23a;
  }

  &.score-mid {
    background: rgba(230, 162, 60, 0.15);
    color: #e6a23c;
  }

  &.score-low {
    background: rgba(245, 108, 108, 0.15);
    color: #f56c6c;
  }
}

.review-question {
  font-size: 14px;
  font-weight: 600;
  line-height: 1.8;
  margin-bottom: 8px;
}

.review-answer {
  font-size: 13px;
  color: var(--text-regular);
  line-height: 1.8;
  margin-bottom: 6px;
}

.answer-label {
  color: var(--text-secondary);
}

.review-feedback {
  font-size: 13px;
  color: var(--text-secondary);
  line-height: 1.8;
}

@media (max-width: 900px) {
  .two-col {
    grid-template-columns: 1fr;
  }

  .dim-grid {
    grid-template-columns: repeat(3, 1fr);
  }

  .card-grid {
    grid-template-columns: 1fr;
  }
}
</style>
