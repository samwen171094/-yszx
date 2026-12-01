<script setup lang="ts">
import { nextTick, onMounted, onUnmounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import * as echarts from 'echarts'
import PageContainer from '@/components/PageContainer.vue'
import {
  getDashboardOverview,
  getQuestionDistribution,
  getRecentActivities,
  getUserGrowth,
  type ActivityItem,
  type DashboardOverview,
  type DistributionItem,
  type GrowthPoint
} from '@/api/dashboard'

const router = useRouter()
const loading = ref(true)
const overview = ref<DashboardOverview | null>(null)
const growth = ref<GrowthPoint[]>([])
const distribution = ref<DistributionItem[]>([])
const activities = ref<ActivityItem[]>([])
const activityTotal = ref(0)
const growthRange = ref<7 | 30 | 90>(7)

const growthEl = ref<HTMLDivElement>()
const distributionEl = ref<HTMLDivElement>()
let growthChart: echarts.ECharts | null = null
let distributionChart: echarts.ECharts | null = null

const stats = [
  { key: 'subjectCount', trendKey: 'subjectTrend', label: '学科数量', icon: 'School', tone: 'purple' },
  { key: 'questionCount', trendKey: 'questionTrend', label: '题目数量', icon: 'Document', tone: 'green' },
  { key: 'studentCount', trendKey: 'studentTrend', label: '注册用户', icon: 'User', tone: 'blue' },
  { key: 'interviewCount', trendKey: 'interviewTrend', label: 'AI 面试次数', icon: 'Microphone', tone: 'orange' }
] as const

onMounted(load)
onUnmounted(() => {
  growthChart?.dispose()
  distributionChart?.dispose()
})

async function load() {
  loading.value = true
  try {
    const [overviewResult, growthResult, distributionResult, activityResult] = await Promise.all([
      getDashboardOverview(),
      getUserGrowth(growthRange.value),
      getQuestionDistribution(),
      getRecentActivities(1, 8)
    ])
    overview.value = overviewResult
    growth.value = growthResult
    distribution.value = distributionResult
    activities.value = activityResult.list
    activityTotal.value = activityResult.total
    await nextTick()
    renderCharts()
  } finally {
    loading.value = false
  }
}

async function switchRange(range: 7 | 30 | 90) {
  growthRange.value = range
  growth.value = await getUserGrowth(range)
  renderGrowthChart()
}

function renderCharts() {
  renderGrowthChart()
  renderDistributionChart()
}

function renderGrowthChart() {
  if (!growthEl.value) return
  growthChart ??= echarts.init(growthEl.value)
  growthChart.setOption({
    grid: { left: 40, right: 20, top: 20, bottom: 30 },
    xAxis: { type: 'category', data: growth.value.map((point) => point.date.slice(5)) },
    yAxis: { type: 'value', minInterval: 1 },
    tooltip: { trigger: 'axis' },
    series: [
      {
        type: 'line',
        smooth: true,
        data: growth.value.map((point) => point.count),
        areaStyle: { color: 'rgba(102, 126, 234, 0.15)' },
        lineStyle: { color: '#667eea' },
        itemStyle: { color: '#667eea' }
      }
    ]
  })
}

function renderDistributionChart() {
  if (!distributionEl.value) return
  distributionChart ??= echarts.init(distributionEl.value)
  distributionChart.setOption({
    grid: { left: 90, right: 20, top: 10, bottom: 30 },
    xAxis: { type: 'value', minInterval: 1 },
    yAxis: {
      type: 'category',
      data: distribution.value.map((item) => item.subjectName),
      axisLabel: { width: 80, overflow: 'truncate' }
    },
    tooltip: { trigger: 'axis' },
    series: [
      {
        type: 'bar',
        data: distribution.value.map((item) => item.count),
        itemStyle: { color: '#667eea', borderRadius: [0, 6, 6, 0] },
        barWidth: 16
      }
    ]
  })
}
</script>

<template>
  <PageContainer title="数据看板" description="平台内容、学员与 AI 面试的整体运营数据">
    <div v-loading="loading">
      <!-- 统计卡 -->
      <div class="stat-grid">
        <el-card v-for="item in stats" :key="item.label" shadow="never" class="stat-card">
          <div class="stat-body">
            <div>
              <div class="stat-label">{{ item.label }}</div>
              <div class="stat-value">{{ overview ? overview[item.key] : '—' }}</div>
              <div class="stat-trend">{{ overview ? overview[item.trendKey] : '' }}</div>
            </div>
            <div class="stat-icon" :class="item.tone">
              <el-icon :size="22"><component :is="item.icon" /></el-icon>
            </div>
          </div>
        </el-card>
      </div>

      <!-- 快捷操作 -->
      <el-card shadow="never" class="quick-card">
        <template #header>⚡ 快捷操作</template>
        <div class="quick-actions">
          <el-button type="primary" plain @click="router.push('/content/routes')">管理学习路线</el-button>
          <el-button type="success" plain @click="router.push('/content/routes?new=1')">创建新路线</el-button>
          <el-button type="warning" plain @click="router.push('/content/courses')">B站课程库</el-button>
        </div>
      </el-card>

      <!-- 图表 -->
      <div class="panel-grid">
        <el-card shadow="never" class="panel-card">
          <template #header>
            <div class="panel-header">
              <span>📈 用户增长趋势</span>
              <el-radio-group :model-value="growthRange" size="small" @change="switchRange($event as 7 | 30 | 90)">
                <el-radio-button :value="7">7 天</el-radio-button>
                <el-radio-button :value="30">30 天</el-radio-button>
                <el-radio-button :value="90">90 天</el-radio-button>
              </el-radio-group>
            </div>
          </template>
          <div ref="growthEl" class="chart-box"></div>
        </el-card>

        <el-card shadow="never" class="panel-card">
          <template #header>📊 题目学科分布</template>
          <div ref="distributionEl" class="chart-box"></div>
        </el-card>
      </div>

      <!-- 最近活动 -->
      <el-card shadow="never" class="activity-card">
        <template #header>
          <div class="panel-header">
            <span>🕐 最近活动</span>
            <el-button link type="primary" @click="router.push('/system/logs')">查看全部 →</el-button>
          </div>
        </template>
        <el-table :data="activities" size="default">
          <el-table-column prop="username" label="用户" min-width="120" />
          <el-table-column prop="action" label="操作" min-width="110" />
          <el-table-column prop="detail" label="详情" min-width="180">
            <template #default="{ row }">{{ row.detail || '—' }}</template>
          </el-table-column>
          <el-table-column prop="time" label="时间" min-width="150">
            <template #default="{ row }">{{ (row.time || '').replace('T', ' ').slice(0, 19) }}</template>
          </el-table-column>
        </el-table>
        <div v-if="activityTotal === 0" class="empty-tip">暂无活动记录</div>
      </el-card>
    </div>
  </PageContainer>
</template>

<style scoped lang="scss">
.stat-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 16px;
  margin-bottom: 16px;
}

.stat-body {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.stat-label {
  font-size: 13px;
  color: var(--el-text-color-secondary);
}

.stat-value {
  font-size: 26px;
  font-weight: 700;
  margin-top: 4px;
}

.stat-trend {
  margin-top: 6px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.stat-icon {
  width: 48px;
  height: 48px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;

  &.purple {
    background: rgba(102, 126, 234, 0.12);
    color: #667eea;
  }

  &.green {
    background: rgba(103, 194, 58, 0.12);
    color: #67c23a;
  }

  &.blue {
    background: rgba(64, 158, 255, 0.12);
    color: #409eff;
  }

  &.orange {
    background: rgba(230, 162, 60, 0.12);
    color: #e6a23c;
  }
}

.quick-card {
  margin-bottom: 16px;
}

.quick-actions {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
}

.panel-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 16px;
  margin-bottom: 16px;
}

.panel-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.chart-box {
  height: 300px;
}

.activity-card {
  margin-bottom: 16px;
}

.empty-tip {
  text-align: center;
  color: var(--el-text-color-secondary);
  font-size: 13px;
  padding: 24px 0;
}

@media (max-width: 1100px) {
  .stat-grid {
    grid-template-columns: repeat(2, 1fr);
  }

  .panel-grid {
    grid-template-columns: 1fr;
  }
}
</style>
