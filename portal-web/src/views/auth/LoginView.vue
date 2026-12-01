<script setup lang="ts">
import { computed, onBeforeUnmount, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { loginByPassword, loginBySms, sendSmsCode } from '@/api/auth'
import type { TokenPair } from '@/types/auth'
import { useUserStore } from '@/store/user'
import { useSiteStore } from '@/store/site'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const siteStore = useSiteStore()

// ===================== Tab 切换 =====================
const activeTab = ref<'password' | 'sms'>('password')

// ===================== 密码登录 =====================
const passwordForm = reactive({
  account: '',
  password: '',
  remember: true // 记住我默认勾选（需求 §3.2）
})

// ===================== 验证码登录 =====================
const smsForm = reactive({
  mobile: '',
  code: ''
})

const submitting = ref(false)
const sendingCode = ref(false)
const countdown = ref(0)
let countdownTimer: ReturnType<typeof setInterval> | null = null

const canSendCode = computed(() => countdown.value === 0 && /^1[3-9]\d{9}$/.test(smsForm.mobile))

onBeforeUnmount(stopCountdown)

function startCountdown() {
  countdown.value = 60
  countdownTimer = setInterval(() => {
    countdown.value -= 1
    if (countdown.value <= 0) {
      stopCountdown()
    }
  }, 1000)
}

function stopCountdown() {
  if (countdownTimer) {
    clearInterval(countdownTimer)
    countdownTimer = null
  }
}

/** 获取验证码（60s 倒计时；dev 环境响应回显验证码明文） */
async function handleSendCode() {
  if (!canSendCode.value) {
    if (countdown.value > 0) return
    ElMessage.warning('请输入正确的手机号')
    return
  }
  sendingCode.value = true
  try {
    const result = await sendSmsCode(smsForm.mobile, 'login')
    startCountdown()
    if (result.devCode) {
      ElMessage.success(`验证码已发送（开发态）：${result.devCode}`)
    } else {
      ElMessage.success('验证码已发送')
    }
  } finally {
    sendingCode.value = false
  }
}

// ===================== 提交登录 =====================
async function handleSubmit() {
  if (submitting.value) return

  let pair: TokenPair
  if (activeTab.value === 'password') {
    if (!passwordForm.account.trim()) {
      ElMessage.warning('请输入手机号或邮箱')
      return
    }
    if (!passwordForm.password) {
      ElMessage.warning('请输入密码')
      return
    }
    submitting.value = true
    try {
      pair = await loginByPassword(passwordForm.account.trim(), passwordForm.password)
    } finally {
      submitting.value = false
    }
  } else {
    if (!/^1[3-9]\d{9}$/.test(smsForm.mobile)) {
      ElMessage.warning('请输入正确的手机号')
      return
    }
    if (!/^\d{6}$/.test(smsForm.code)) {
      ElMessage.warning('请输入 6 位验证码')
      return
    }
    submitting.value = true
    try {
      pair = await loginBySms(smsForm.mobile, smsForm.code)
    } finally {
      submitting.value = false
    }
  }

  // 登录成功：写入双令牌（记住我决定存储位置）→ 拉取资料 → 跳转
  userStore.setSession(pair, passwordForm.remember)
  try {
    await userStore.loadProfile(true)
  } catch {
    // 资料拉取失败不阻塞登录跳转，导航栏稍后重试
  }
  ElMessage.success('登录成功')
  const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/'
  router.push(redirect)
}

function handleForgotPassword() {
  // 找回密码属既定后续（P-A05/P-A06 本轮未实现）
  ElMessage.info('找回密码功能暂未开放')
}

function handleSocialLogin() {
  // 第三方登录入口保留但置灰（学员端开发阶段确认口径）
  ElMessage.info('第三方登录暂未开放')
}
</script>

<template>
  <div class="auth-page">
    <!-- 左侧品牌区 -->
    <aside class="brand-section">
      <div class="brand-logo">
        <img
          v-if="siteStore.displayLogoUrl"
          :src="siteStore.displayLogoUrl"
          class="brand-logo-img"
          alt=""
          @error="siteStore.onLogoError"
        />
        <span v-else class="brand-mark" aria-hidden="true"></span>
      </div>
      <h1 class="brand-title">{{ siteStore.siteName }}</h1>
      <p class="brand-subtitle">AI赋能的智能面试训练平台</p>

      <div class="brand-features">
        <div class="feature-item">
          <div class="feature-icon">📚</div>
          <p class="feature-text">海量题库</p>
        </div>
        <div class="feature-item">
          <div class="feature-icon">🤖</div>
          <p class="feature-text">AI面试官</p>
        </div>
        <div class="feature-item">
          <div class="feature-icon">📊</div>
          <p class="feature-text">智能分析</p>
        </div>
        <div class="feature-item">
          <div class="feature-icon">🎯</div>
          <p class="feature-text">精准推荐</p>
        </div>
      </div>
    </aside>

    <!-- 右侧登录表单 -->
    <section class="form-section">
      <div class="form-box">
        <div class="form-header">
          <h2 class="form-title">欢迎回来</h2>
          <p class="form-subtitle">登录你的账户继续学习</p>
        </div>

        <!-- Tab 切换 -->
        <div class="login-tabs">
          <button
            type="button"
            class="login-tab"
            :class="{ active: activeTab === 'password' }"
            @click="activeTab = 'password'"
          >
            账号密码登录
          </button>
          <button
            type="button"
            class="login-tab"
            :class="{ active: activeTab === 'sms' }"
            @click="activeTab = 'sms'"
          >
            手机验证码登录
          </button>
        </div>

        <!-- 密码登录 -->
        <form v-if="activeTab === 'password'" class="login-form" @submit.prevent="handleSubmit">
          <div class="form-group">
            <label>手机号/邮箱</label>
            <div class="input-wrapper">
              <span class="input-icon">👤</span>
              <input v-model="passwordForm.account" class="form-input" placeholder="请输入手机号或邮箱" maxlength="100" />
            </div>
          </div>

          <div class="form-group">
            <label>密码</label>
            <div class="input-wrapper">
              <span class="input-icon">🔒</span>
              <input
                v-model="passwordForm.password"
                class="form-input"
                type="password"
                placeholder="请输入密码"
                maxlength="20"
              />
            </div>
          </div>

          <div class="form-options">
            <label class="remember-me">
              <input v-model="passwordForm.remember" type="checkbox" />
              记住我
            </label>
            <a class="forgot-password" href="javascript:;" @click="handleForgotPassword">忘记密码？</a>
          </div>

          <button type="submit" class="submit-btn" :disabled="submitting">
            {{ submitting ? '登录中...' : '登 录' }}
          </button>
        </form>

        <!-- 验证码登录 -->
        <form v-else class="login-form" @submit.prevent="handleSubmit">
          <div class="form-group">
            <label>手机号</label>
            <div class="input-wrapper">
              <span class="input-icon">📱</span>
              <input
                v-model="smsForm.mobile"
                class="form-input"
                type="tel"
                placeholder="请输入手机号"
                maxlength="11"
              />
            </div>
          </div>

          <div class="form-group">
            <label>验证码</label>
            <div class="code-row">
              <div class="input-wrapper code-input">
                <span class="input-icon">🔐</span>
                <input
                  v-model="smsForm.code"
                  class="form-input"
                  type="text"
                  placeholder="请输入验证码"
                  maxlength="6"
                />
              </div>
              <button
                type="button"
                class="sms-btn"
                :disabled="!canSendCode || sendingCode"
                @click="handleSendCode"
              >
                {{ countdown > 0 ? `${countdown}s后重试` : sendingCode ? '发送中...' : '获取验证码' }}
              </button>
            </div>
          </div>

          <button type="submit" class="submit-btn" :disabled="submitting">
            {{ submitting ? '登录中...' : '登 录' }}
          </button>
        </form>

        <div class="divider"><span>其他登录方式</span></div>

        <div class="social-login">
          <button type="button" class="social-btn" title="微信登录（暂未开放）" @click="handleSocialLogin">💬</button>
          <button type="button" class="social-btn" title="QQ登录（暂未开放）" @click="handleSocialLogin">🐧</button>
          <button type="button" class="social-btn" title="GitHub登录（暂未开放）" @click="handleSocialLogin">🐱</button>
        </div>

        <p class="register-link">
          还没有账号？<router-link to="/register">立即注册</router-link>
        </p>
        <p class="back-home">
          <router-link to="/">返回首页</router-link>
        </p>
      </div>
    </section>
  </div>
</template>

<style scoped lang="scss">
.auth-page {
  min-height: 100vh;
  display: flex;
  background: var(--brand-gradient);
}

/* ===================== 左侧品牌 ===================== */
.brand-section {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 40px;
  color: #fff;
}

.brand-logo {
  width: 120px;
  height: 120px;
  background: #fff;
  border-radius: 24px;
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 24px;
  box-shadow: 0 8px 32px rgba(0, 0, 0, 0.2);

  .brand-mark {
    font-size: 56px;
    background: var(--brand-mark-gradient);
  }

  .brand-logo-img {
    width: 72px;
    height: 72px;
    object-fit: contain;
    border-radius: 12px;
  }
}

.brand-title {
  font-size: 36px;
  font-weight: 700;
  margin: 0 0 12px;
}

.brand-subtitle {
  font-size: 18px;
  opacity: 0.9;
  margin: 0 0 40px;
}

.brand-features {
  display: flex;
  gap: 32px;
}

.feature-item {
  text-align: center;
}

.feature-icon {
  width: 60px;
  height: 60px;
  background: rgba(255, 255, 255, 0.2);
  border-radius: 16px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 28px;
  margin: 0 auto 12px;
}

.feature-text {
  font-size: 14px;
  opacity: 0.9;
  margin: 0;
}

/* ===================== 右侧表单 ===================== */
.form-section {
  width: 480px;
  background: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 40px;
}

.form-box {
  width: 100%;
  max-width: 360px;
}

.form-header {
  margin-bottom: 40px;
}

.form-title {
  font-size: 28px;
  font-weight: 700;
  color: var(--text-primary);
  margin: 0 0 8px;
}

.form-subtitle {
  color: var(--text-secondary);
  margin: 0;
}

/* Tab 切换 */
.login-tabs {
  display: flex;
  margin-bottom: 32px;
  border-bottom: 2px solid var(--border-light);
}

.login-tab {
  flex: 1;
  padding: 12px 0;
  text-align: center;
  font-size: 16px;
  color: var(--text-secondary);
  cursor: pointer;
  transition: var(--transition);
  position: relative;
  background: none;
  border: none;

  &.active {
    color: var(--primary-color);
    font-weight: 600;

    &::after {
      content: '';
      position: absolute;
      bottom: -2px;
      left: 0;
      right: 0;
      height: 2px;
      background: var(--primary-color);
    }
  }
}

/* 表单 */
.form-group {
  margin-bottom: 20px;

  label {
    display: block;
    margin-bottom: 8px;
    font-size: 14px;
    color: var(--text-regular);
    font-weight: 500;
  }
}

.input-wrapper {
  position: relative;
}

.input-icon {
  position: absolute;
  left: 14px;
  top: 50%;
  transform: translateY(-50%);
  font-size: 18px;
  color: var(--text-placeholder);
  pointer-events: none;
}

.form-input {
  width: 100%;
  padding: 12px 14px 12px 44px;
  border: 1px solid var(--border-color);
  border-radius: var(--radius-md);
  font-size: 14px;
  color: var(--text-primary);
  background: #fff;
  transition: var(--transition);
  box-sizing: border-box;

  &:focus {
    outline: none;
    border-color: var(--primary-color);
    box-shadow: 0 0 0 2px rgba(64, 158, 255, 0.12);
  }

  &::placeholder {
    color: var(--text-placeholder);
  }
}

.code-row {
  display: flex;
  gap: 10px;
}

.code-input {
  flex: 1;
}

.sms-btn {
  white-space: nowrap;
  background: var(--bg-color);
  border: 1px solid var(--border-color);
  border-radius: var(--radius-md);
  padding: 12px 16px;
  font-size: 14px;
  color: var(--primary-color);
  cursor: pointer;
  transition: var(--transition);

  &:hover:not(:disabled) {
    background: var(--primary-color);
    color: #fff;
    border-color: var(--primary-color);
  }

  &:disabled {
    color: var(--text-placeholder);
    cursor: not-allowed;
  }
}

.form-options {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 24px;
  font-size: 14px;
}

.remember-me {
  display: flex;
  align-items: center;
  gap: 6px;
  color: var(--text-regular);
  cursor: pointer;

  input {
    width: 16px;
    height: 16px;
    cursor: pointer;
    accent-color: var(--primary-color);
  }
}

.forgot-password {
  color: var(--primary-color);
  cursor: pointer;

  &:hover {
    text-decoration: underline;
  }
}

.submit-btn {
  width: 100%;
  padding: 14px;
  font-size: 16px;
  border: none;
  border-radius: var(--radius-md);
  background: var(--primary-color);
  color: #fff;
  cursor: pointer;
  transition: var(--transition);
  margin-bottom: 20px;

  &:hover:not(:disabled) {
    background: var(--primary-dark);
  }

  &:disabled {
    opacity: 0.6;
    cursor: not-allowed;
  }
}

/* 第三方登录 */
.divider {
  display: flex;
  align-items: center;
  margin: 24px 0;
  color: var(--text-secondary);
  font-size: 13px;

  &::before,
  &::after {
    content: '';
    flex: 1;
    height: 1px;
    background: var(--border-light);
  }

  span {
    padding: 0 16px;
  }
}

.social-login {
  display: flex;
  justify-content: center;
  gap: 20px;
}

.social-btn {
  width: 48px;
  height: 48px;
  border: 1px solid var(--border-color);
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 24px;
  cursor: pointer;
  transition: var(--transition);
  background: #fff;
  opacity: 0.55;

  &:hover {
    border-color: var(--primary-color);
    opacity: 1;
    background: rgba(64, 158, 255, 0.05);
  }
}

.register-link {
  text-align: center;
  margin-top: 24px;
  color: var(--text-secondary);

  a {
    color: var(--primary-color);
    font-weight: 500;
  }
}

.back-home {
  text-align: center;
  margin-top: 12px;
  font-size: 13px;

  a {
    color: var(--text-secondary);
  }
}

/* 响应式 */
@media (max-width: 900px) {
  .brand-section {
    display: none;
  }

  .form-section {
    width: 100%;
  }
}
</style>
