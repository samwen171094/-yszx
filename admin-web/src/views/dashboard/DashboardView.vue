<script setup lang="ts">
import PageContainer from '@/components/PageContainer.vue'

const stats = [
  { label: '学科数量', icon: 'School', tone: 'purple' },
  { label: '题目数量', icon: 'Document', tone: 'green' },
  { label: '注册用户', icon: 'User', tone: 'blue' },
  { label: 'AI 面试次数', icon: 'Microphone', tone: 'orange' }
]
</script>

<template>
  <PageContainer title="数据看板" description="平台内容、学员与 AI 面试的整体运营数据">
    <div class="stat-grid">
      <el-card v-for="item in stats" :key="item.label" shadow="never" class="stat-card">
        <div class="stat-body">
          <div>
            <div class="stat-label">{{ item.label }}</div>
            <div class="stat-value">—</div>
          </div>
          <div class="stat-icon" :class="item.tone">
            <el-icon :size="22"><component :is="item.icon" /></el-icon>
          </div>
        </div>
      </el-card>
    </div>

    <div class="panel-grid">
      <el-card shadow="never" class="panel-card">
        <template #header>
          <span class="panel-title">用户增长趋势</span>
        </template>
        <el-empty description="趋势图将在「数据概览」开发阶段接入" :image-size="96" />
      </el-card>

      <el-card shadow="never" class="panel-card">
        <template #header>
          <span class="panel-title">最近活动</span>
        </template>
        <el-empty description="最近活动将在「数据概览」开发阶段接入" :image-size="96" />
      </el-card>
    </div>
  </PageContainer>
</template>

<style scoped lang="scss">
.stat-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
  margin-bottom: 16px;
}

.stat-card {
  border-radius: var(--radius-lg);
}

.stat-body {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.stat-label {
  color: var(--text-secondary);
  font-size: 13px;
}

.stat-value {
  margin-top: 6px;
  font-size: 28px;
  font-weight: 700;
}

.stat-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 48px;
  height: 48px;
  border-radius: 14px;

  &.blue {
    color: #409eff;
    background: #ecf5ff;
  }

  &.purple {
    color: #8e7cf0;
    background: #f2efff;
  }

  &.green {
    color: #67c23a;
    background: #f0f9eb;
  }

  &.orange {
    color: #e6a23c;
    background: #fdf6ec;
  }
}

.panel-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.5fr) minmax(0, 1fr);
  gap: 16px;
}

.panel-card {
  border-radius: var(--radius-lg);
  min-height: 300px;
}

.panel-title {
  font-weight: 600;
}

@media (max-width: 1100px) {
  .stat-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .panel-grid {
    grid-template-columns: 1fr;
  }
}
</style>
