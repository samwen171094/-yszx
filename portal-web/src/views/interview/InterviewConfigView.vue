<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getInterviewConfig, startInterview } from '@/api/interview'
import type { InterviewConfig } from '@/types/interview'

const router = useRouter()
const loading = ref(true)
const starting = ref(false)
const config = ref<InterviewConfig | null>(null)

const subjectId = ref<number | null>(null)
const difficulty = ref(2)
const count = ref(10)

const difficultyLabel: Record<number, { name: string; desc: string }> = {
  1: { name: '简单', desc: '基础面试' },
  2: { name: '中等', desc: '进阶面试' },
  3: { name: '困难', desc: '高级面试' }
}

onMounted(async () => {
  try {
    config.value = await getInterviewConfig()
    subjectId.value = config.value.subjects[0]?.subjectId ?? null
    difficulty.value = 2
    count.value = config.value.defaultCount
  } finally {
    loading.value = false
  }
})

async function start() {
  if (subjectId.value == null) {
    ElMessage.warning('请选择技术方向')
    return
  }
  if ((config.value?.remainingCount ?? 0) <= 0) {
    ElMessage.warning('今日 AI 面试次数已用完，明日 0 点重置')
    return
  }
  starting.value = true
  try {
    const result = await startInterview({
      subjectId: subjectId.value,
      difficulty: difficulty.value,
      count: count.value
    })
    sessionStorage.setItem('interview_pending', JSON.stringify(result))
    router.push({ path: '/interview/session', query: { fresh: '1' } })
  } finally {
    starting.value = false
  }
}
</script>

<template>
  <div class="config-page" v-loading="loading">
    <div class="page-header">
      <div class="header-inner">
        <div>
          <h1 class="page-title">AI 模拟面试</h1>
          <p class="page-subtitle">AI 面试官模拟真实面试场景，实时评分与专业点评</p>
        </div>
        <div class="breadcrumb">
          <router-link to="/">首页</router-link>
          <span>/</span>
          <span>AI 面试</span>
        </div>
      </div>
    </div>

    <div v-if="config" class="config-card">
      <!-- 技术方向 -->
      <div class="config-block">
        <div class="block-title">🎯 技术方向</div>
        <div class="subject-grid">
          <div
            v-for="subject in config.subjects"
            :key="subject.subjectId"
            class="subject-option"
            :class="{ active: subjectId === subject.subjectId }"
            @click="subjectId = subject.subjectId"
          >
            {{ subject.subjectName }}
          </div>
        </div>
      </div>

      <!-- 面试难度 -->
      <div class="config-block">
        <div class="block-title">⚡ 面试难度</div>
        <div class="difficulty-grid">
          <div
            v-for="option in config.difficulties"
            :key="option"
            class="difficulty-option"
            :class="{ active: difficulty === option }"
            @click="difficulty = option"
          >
            <div class="difficulty-name">{{ difficultyLabel[option].name }}</div>
            <div class="difficulty-desc">{{ difficultyLabel[option].desc }}</div>
          </div>
        </div>
      </div>

      <!-- 题目数量 -->
      <div class="config-block">
        <div class="block-title">📝 面试题目数量</div>
        <div class="count-grid">
          <div
            v-for="option in config.questionCountOptions"
            :key="option"
            class="count-option"
            :class="{ active: count === option }"
            @click="count = option"
          >
            {{ option }} 题
          </div>
        </div>
      </div>

      <!-- 其他信息 -->
      <div class="config-meta">
        <div class="meta-item">⏱️ 回答超时时间：{{ config.timeoutMinutes }} 分钟 / 题（固定）</div>
        <div class="meta-item">
          🔥 今日剩余 AI 面试次数：
          <strong :class="{ warn: config.remainingCount <= 0 }">{{ config.remainingCount }}</strong> 次
          <span class="meta-hint">（每日 5 次，0 点重置）</span>
        </div>
      </div>

      <button
        class="start-btn"
        :disabled="starting || config.remainingCount <= 0"
        @click="start"
      >
        {{ starting ? '正在生成面试题...' : config.remainingCount <= 0 ? '今日次数已用完' : '开始AI面试' }}
      </button>
    </div>
  </div>
</template>

<style scoped lang="scss">
.config-page {
  max-width: 920px;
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

.config-card {
  background: var(--bg-white);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  padding: 32px 36px;
}

.config-block {
  margin-bottom: 28px;
}

.block-title {
  font-size: 16px;
  font-weight: 700;
  margin-bottom: 14px;
}

.subject-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 12px;
}

.subject-option {
  padding: 14px 12px;
  border: 2px solid var(--border-light);
  border-radius: var(--radius-md);
  text-align: center;
  font-size: 13px;
  cursor: pointer;
  transition: var(--transition);

  &:hover {
    border-color: var(--primary-light);
  }

  &.active {
    border-color: var(--primary-color);
    background: rgba(64, 158, 255, 0.06);
    color: var(--primary-color);
    font-weight: 600;
  }
}

.difficulty-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 12px;
}

.difficulty-option {
  padding: 18px 16px;
  border: 2px solid var(--border-light);
  border-radius: var(--radius-md);
  text-align: center;
  cursor: pointer;
  transition: var(--transition);

  &:hover {
    border-color: var(--primary-light);
  }

  &.active {
    border-color: var(--primary-color);
    background: rgba(64, 158, 255, 0.06);
  }
}

.difficulty-name {
  font-size: 16px;
  font-weight: 700;
  margin-bottom: 4px;
}

.difficulty-desc {
  font-size: 12px;
  color: var(--text-secondary);
}

.count-grid {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
}

.count-option {
  padding: 10px 22px;
  border: 2px solid var(--border-light);
  border-radius: var(--radius-round);
  font-size: 14px;
  cursor: pointer;
  transition: var(--transition);

  &:hover {
    border-color: var(--primary-light);
  }

  &.active {
    border-color: var(--primary-color);
    background: var(--primary-color);
    color: #fff;
    font-weight: 600;
  }
}

.config-meta {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 16px 20px;
  background: var(--bg-color);
  border-radius: var(--radius-md);
  font-size: 13px;
  color: var(--text-regular);
  margin-bottom: 26px;

  .warn {
    color: var(--danger-color);
  }

  .meta-hint {
    color: var(--text-secondary);
    font-size: 12px;
  }
}

.start-btn {
  display: block;
  width: 100%;
  padding: 16px;
  border: none;
  border-radius: var(--radius-md);
  background: var(--brand-gradient);
  color: #fff;
  font-size: 17px;
  font-weight: 700;
  cursor: pointer;
  transition: var(--transition);

  &:hover:not(:disabled) {
    opacity: 0.92;
    transform: translateY(-2px);
    box-shadow: var(--shadow-md);
  }

  &:disabled {
    opacity: 0.55;
    cursor: not-allowed;
  }
}

@media (max-width: 900px) {
  .subject-grid {
    grid-template-columns: repeat(2, 1fr);
  }

  .difficulty-grid {
    grid-template-columns: 1fr;
  }
}
</style>
