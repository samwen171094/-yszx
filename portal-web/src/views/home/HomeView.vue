<script setup lang="ts">
import { useRouter } from 'vue-router'

const router = useRouter()

const features = [
  {
    icon: 'Reading',
    title: '学科题库',
    description: '按学科与阶段浏览题目，支持顺序练习与随机练习。',
    to: '/questions'
  },
  {
    icon: 'Collection',
    title: '错题本',
    description: '自动归集错题并按错误次数分级，连续答对三次标记掌握。',
    to: '/wrong-book'
  },
  {
    icon: 'Guide',
    title: '学习路线',
    description: '跟随课程路线逐步学习，勾选完成课程，记录学习进度。',
    to: '/routes'
  },
  {
    icon: 'Microphone',
    title: 'AI 模拟面试',
    description: '按学科与难度生成面试题，逐题评分并输出能力雷达报告。',
    to: '/interview'
  }
]
</script>

<template>
  <div class="home">
    <section class="hero">
      <div class="hero-inner">
        <div class="hero-copy">
          <el-tag effect="dark" round class="hero-tag">AI 驱动的学习训练平台</el-tag>
          <h1>把学习变成一条<br />看得见进度的路线</h1>
          <p>
            从学科题库、错题归集到学习路线与 AI 模拟面试，
            云枢智学帮助你把零散的练习串成完整的能力成长路径。
          </p>
          <div class="hero-actions">
            <el-button size="large" round type="primary" @click="router.push('/questions')">
              开始刷题
            </el-button>
            <el-button size="large" round class="ghost-button" @click="router.push('/routes')">
              查看学习路线
            </el-button>
          </div>
        </div>
        <div class="hero-panel">
          <div class="panel-title">今日学习看板</div>
          <div class="panel-grid">
            <div class="panel-stat">
              <span class="stat-value">—</span>
              <span class="stat-label">今日练习</span>
            </div>
            <div class="panel-stat">
              <span class="stat-value">—</span>
              <span class="stat-label">正确率</span>
            </div>
            <div class="panel-stat">
              <span class="stat-value">—</span>
              <span class="stat-label">连续学习</span>
            </div>
            <div class="panel-stat">
              <span class="stat-value">—</span>
              <span class="stat-label">待复习错题</span>
            </div>
          </div>
          <div class="panel-note">登录后展示个人学习数据</div>
        </div>
      </div>
    </section>

    <section class="feature-section">
      <div class="section-heading">
        <h2>核心能力</h2>
        <p>围绕「学、练、测、评」构建完整训练闭环</p>
      </div>
      <div class="feature-grid">
        <article v-for="feature in features" :key="feature.title" class="feature-card">
          <div class="feature-icon">
            <el-icon :size="24"><component :is="feature.icon" /></el-icon>
          </div>
          <h3>{{ feature.title }}</h3>
          <p>{{ feature.description }}</p>
          <router-link :to="feature.to" class="feature-link">进入模块 →</router-link>
        </article>
      </div>
    </section>
  </div>
</template>

<style scoped lang="scss">
.home {
  max-width: 1180px;
  margin: 0 auto;
  padding: 32px 24px 72px;
}

.hero {
  position: relative;
  overflow: hidden;
  border-radius: 24px;
  padding: 56px;
  color: #fff;
  background: var(--brand-gradient);
  box-shadow: var(--shadow-lg);

  &::before,
  &::after {
    content: '';
    position: absolute;
    border-radius: 50%;
    background: rgba(255, 255, 255, 0.12);
  }

  &::before {
    width: 360px;
    height: 360px;
    right: -120px;
    top: -160px;
  }

  &::after {
    width: 220px;
    height: 220px;
    right: 160px;
    bottom: -140px;
  }
}

.hero-inner {
  position: relative;
  z-index: 1;
  display: grid;
  grid-template-columns: minmax(0, 1.4fr) minmax(280px, 0.8fr);
  gap: 48px;
  align-items: center;
}

.hero-tag {
  margin-bottom: 20px;
  background: rgba(255, 255, 255, 0.18);
  border-color: transparent;
}

.hero-copy h1 {
  margin: 0 0 18px;
  font-size: 44px;
  line-height: 1.25;
  letter-spacing: 1px;
}

.hero-copy p {
  margin: 0 0 32px;
  max-width: 560px;
  color: rgba(255, 255, 255, 0.82);
  font-size: 16px;
  line-height: 1.9;
}

.hero-actions {
  display: flex;
  gap: 14px;
  flex-wrap: wrap;
}

.ghost-button {
  background: transparent;
  border-color: rgba(255, 255, 255, 0.6);
  color: #fff;

  &:hover {
    background: rgba(255, 255, 255, 0.14);
    border-color: #fff;
    color: #fff;
  }
}

.hero-panel {
  padding: 24px;
  border-radius: 18px;
  background: rgba(255, 255, 255, 0.14);
  border: 1px solid rgba(255, 255, 255, 0.24);
  backdrop-filter: blur(8px);
}

.panel-title {
  margin-bottom: 18px;
  font-weight: 600;
  letter-spacing: 1px;
}

.panel-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 14px;
}

.panel-stat {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 14px;
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.12);
}

.stat-value {
  font-size: 24px;
  font-weight: 700;
}

.stat-label {
  font-size: 12px;
  color: rgba(255, 255, 255, 0.75);
}

.panel-note {
  margin-top: 18px;
  font-size: 12px;
  color: rgba(255, 255, 255, 0.7);
}

.feature-section {
  margin-top: 56px;
}

.section-heading {
  margin-bottom: 24px;

  h2 {
    margin: 0 0 6px;
    font-size: 26px;
  }

  p {
    margin: 0;
    color: var(--text-secondary);
  }
}

.feature-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 20px;
}

.feature-card {
  padding: 24px;
  border-radius: var(--radius-lg);
  background: var(--bg-white);
  box-shadow: var(--shadow-sm);
  transition: var(--transition);

  &:hover {
    transform: translateY(-4px);
    box-shadow: var(--shadow-md);
  }

  h3 {
    margin: 16px 0 8px;
    font-size: 18px;
  }

  p {
    margin: 0 0 18px;
    color: var(--text-secondary);
    line-height: 1.8;
    min-height: 72px;
  }
}

.feature-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 48px;
  height: 48px;
  border-radius: 14px;
  color: #667eea;
  background: linear-gradient(135deg, #eef1ff, #f6efff);
}

.feature-link {
  font-size: 13px;
  font-weight: 600;
}

@media (max-width: 1000px) {
  .hero {
    padding: 40px 28px;
  }

  .hero-inner {
    grid-template-columns: 1fr;
  }

  .feature-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 640px) {
  .hero-copy h1 {
    font-size: 32px;
  }

  .feature-grid {
    grid-template-columns: 1fr;
  }
}
</style>
