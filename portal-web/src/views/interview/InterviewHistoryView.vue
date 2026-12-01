<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getInterviewStats, listInterviewRecords } from '@/api/interview'
import type { InterviewRecordItem, InterviewStats } from '@/types/interview'

const router = useRouter()
const loading = ref(true)
const stats = ref<InterviewStats | null>(null)
const records = ref<InterviewRecordItem[]>([])
const total = ref(0)
const page = ref(1)
const pageSize = 10

const difficultyLabel: Record<number, string> = { 1: '简单', 2: '中等', 3: '困难' }

onMounted(load)

async function load() {
  loading.value = true
  try {
    const [statsResult, recordsResult] = await Promise.all([
      getInterviewStats(),
      listInterviewRecords(page.value, pageSize)
    ])
    stats.value = statsResult
    records.value = recordsResult.list
    total.value = recordsResult.total
  } finally {
    loading.value = false
  }
}

function changePage(next: number) {
  const maxPage = Math.max(1, Math.ceil(total.value / pageSize))
  if (next < 1 || next > maxPage || next === page.value) return
  page.value = next
  load()
}

function formatDuration(seconds: number | null): string {
  if (!seconds) return '0 分钟'
  const hours = Math.floor(seconds / 3600)
  const minutes = Math.floor((seconds % 3600) / 60)
  if (hours > 0) return `${hours} 小时 ${minutes} 分钟`
  return `${minutes} 分钟`
}

function scoreClass(score: number | null): string {
  if (score == null) return 'score-mid'
  return score >= 8 ? 'score-high' : score >= 6 ? 'score-mid' : 'score-low'
}

const totalPages = computed(() => Math.max(1, Math.ceil(total.value / pageSize)))

function openReport(item: InterviewRecordItem) {
  if (!item.hasReport) {
    ElMessage.warning('该场面试暂无报告')
    return
  }
  router.push(`/interview/report/${item.recordId}`)
}
</script>

<template>
  <div class="history-page" v-loading="loading">
    <div class="page-header">
      <div class="header-inner">
        <div>
          <h1 class="page-title">面试记录</h1>
          <p class="page-subtitle">回顾每一场模拟面试，见证成长轨迹</p>
        </div>
        <div class="breadcrumb">
          <router-link to="/">首页</router-link>
          <span>/</span>
          <span>面试记录</span>
        </div>
      </div>
    </div>

    <!-- 统计卡 -->
    <div v-if="stats" class="stats-grid">
      <div class="stat-card">
        <div class="stat-value">{{ stats.interviewTotal }}</div>
        <div class="stat-label">面试总次数</div>
      </div>
      <div class="stat-card">
        <div class="stat-value warn">{{ stats.avgScore.toFixed(1) }}</div>
        <div class="stat-label">平均分数</div>
      </div>
      <div class="stat-card">
        <div class="stat-value ok">{{ stats.maxScore.toFixed(1) }}</div>
        <div class="stat-label">最高分数</div>
      </div>
      <div class="stat-card">
        <div class="stat-value primary">{{ formatDuration(stats.totalDuration) }}</div>
        <div class="stat-label">累计时长</div>
      </div>
    </div>

    <!-- 记录列表 -->
    <div v-if="records.length" class="record-list">
      <div v-for="item in records" :key="item.recordId" class="record-card">
        <div class="record-score" :class="scoreClass(item.overallScore)">
          {{ item.overallScore == null ? '—' : item.overallScore.toFixed(1) }}
        </div>
        <div class="record-info">
          <div class="record-title">{{ item.subjectName || '面试' }}</div>
          <div class="record-meta">
            <span>📅 {{ item.completedAt?.slice(0, 16).replace('T', ' ') }}</span>
            <span>⏱ {{ formatDuration(item.totalDuration) }}</span>
            <span>📝 {{ item.questionCount }} 题</span>
            <span class="difficulty-tag">{{ difficultyLabel[item.difficulty] }}</span>
          </div>
        </div>
        <div class="record-actions">
          <button class="ghost-btn sm" @click="openReport(item)">查看报告</button>
          <button class="primary-btn sm" @click="router.push('/interview')">再来一次</button>
        </div>
      </div>
    </div>
    <div v-else class="empty-state">
      <div class="empty-icon">🎤</div>
      <p class="empty-title">暂无面试记录</p>
      <p class="empty-text">完成第一次 AI 模拟面试后，记录会出现在这里</p>
      <button class="primary-btn" @click="router.push('/interview')">开始面试</button>
    </div>

    <!-- 分页 -->
    <div v-if="total > pageSize" class="pagination-wrapper">
      <div class="pagination-info">共 {{ total }} 场面试</div>
      <div class="pagination">
        <button class="pagination-item" :disabled="page <= 1" @click="changePage(page - 1)">‹</button>
        <button class="pagination-item active">{{ page }}/{{ totalPages }}</button>
        <button class="pagination-item" :disabled="page >= totalPages" @click="changePage(page + 1)">›</button>
      </div>
    </div>
  </div>
</template>

<style scoped lang="scss">
.history-page {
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

.stats-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 16px;
  margin-bottom: 22px;
}

.stat-card {
  background: var(--bg-white);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  padding: 20px;
  text-align: center;
}

.stat-value {
  font-size: 26px;
  font-weight: 700;

  &.warn {
    color: #e6a23c;
  }

  &.ok {
    color: #67c23a;
  }

  &.primary {
    color: var(--primary-color);
    font-size: 18px;
  }
}

.stat-label {
  margin-top: 4px;
  font-size: 13px;
  color: var(--text-secondary);
}

.record-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.record-card {
  display: flex;
  align-items: center;
  gap: 18px;
  background: var(--bg-white);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  padding: 18px 22px;
  transition: var(--transition);

  &:hover {
    box-shadow: var(--shadow-md);
  }
}

.record-score {
  width: 58px;
  height: 58px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 18px;
  font-weight: 700;
  flex-shrink: 0;

  &.score-high {
    background: rgba(103, 194, 58, 0.14);
    color: #67c23a;
  }

  &.score-mid {
    background: rgba(230, 162, 60, 0.14);
    color: #e6a23c;
  }

  &.score-low {
    background: rgba(245, 108, 108, 0.14);
    color: #f56c6c;
  }
}

.record-info {
  flex: 1;
  min-width: 0;
}

.record-title {
  font-size: 15px;
  font-weight: 700;
  margin-bottom: 6px;
}

.record-meta {
  display: flex;
  gap: 14px;
  flex-wrap: wrap;
  font-size: 12px;
  color: var(--text-secondary);
}

.difficulty-tag {
  padding: 1px 10px;
  border-radius: var(--radius-round);
  background: #ecf5ff;
  color: var(--primary-color);
}

.record-actions {
  display: flex;
  gap: 8px;
  flex-shrink: 0;
}

.primary-btn,
.ghost-btn {
  padding: 8px 18px;
  border-radius: var(--radius-md);
  font-size: 13px;
  cursor: pointer;

  &.sm {
    padding: 6px 14px;
    font-size: 12px;
  }
}

.primary-btn {
  border: none;
  background: var(--primary-color);
  color: #fff;

  &:hover {
    background: var(--primary-dark);
  }
}

.ghost-btn {
  border: 1px solid var(--border-color);
  background: var(--bg-white);
  color: var(--text-regular);

  &:hover {
    color: var(--primary-color);
    border-color: var(--primary-color);
  }
}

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
</style>
