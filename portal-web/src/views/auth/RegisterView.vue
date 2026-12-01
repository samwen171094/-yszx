<script setup lang="ts">
import { computed, onBeforeUnmount, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { register, sendSmsCode } from '@/api/auth'
import { useUserStore } from '@/store/user'
import { useSiteStore } from '@/store/site'

const router = useRouter()
const userStore = useUserStore()
const siteStore = useSiteStore()

const form = reactive({
  mobile: '',
  code: '',
  password: '',
  confirmPassword: '',
  agreed: false
})

const submitting = ref(false)
const sendingCode = ref(false)
const countdown = ref(0)
let countdownTimer: ReturnType<typeof setInterval> | null = null

const canSendCode = computed(() => countdown.value === 0 && /^1[3-9]\d{9}$/.test(form.mobile))

/** 密码强度：≥6 位、含大小写字母、含数字与特殊字符逐项加分（弱 / 中 / 强） */
const passwordStrength = computed(() => {
  const password = form.password
  if (!password) return 0
  let strength = 0
  if (password.length >= 6) strength++
  if (/[a-z]/.test(password) && /[A-Z]/.test(password)) strength++
  if (/\d/.test(password) && /[^a-zA-Z0-9]/.test(password)) strength++
  return Math.max(1, strength)
})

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
    const result = await sendSmsCode(form.mobile, 'register')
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

function handleAgreement() {
  ElMessage.info('用户协议与隐私政策页面本期为占位，暂未开放')
}

async function handleSubmit() {
  if (submitting.value) return

  if (!/^1[3-9]\d{9}$/.test(form.mobile)) {
    ElMessage.warning('请输入正确的手机号')
    return
  }
  if (!/^\d{6}$/.test(form.code)) {
    ElMessage.warning('请输入 6 位验证码')
    return
  }
  if (form.password.length < 6 || form.password.length > 20) {
    ElMessage.warning('密码长度为 6~20 位')
    return
  }
  if (form.confirmPassword !== form.password) {
    ElMessage.warning('两次输入的密码不一致')
    return
  }
  if (!form.agreed) {
    ElMessage.warning('请先阅读并同意用户协议和隐私政策')
    return
  }

  submitting.value = true
  try {
    const pair = await register(form.mobile, form.code, form.password)
    // 注册成功自动登录并跳首页（学员端开发阶段确认口径）
    userStore.setSession(pair, true)
    try {
      await userStore.loadProfile(true)
    } catch {
      // 资料拉取失败不阻塞跳转
    }
    ElMessage.success('注册成功')
    router.push('/')
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="auth-page">
    <!-- 左侧品牌 + 步骤引导（仅第 1 步激活，需求 §3.2） -->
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
      <p class="brand-subtitle">加入我们，开启面试训练之旅</p>

      <div class="register-steps">
        <div class="step-item active">
          <div class="step-number">1</div>
          <div class="step-text">
            <h4>创建账号</h4>
            <p>填写手机号，设置密码</p>
          </div>
        </div>
        <div class="step-item">
          <div class="step-number">2</div>
          <div class="step-text">
            <h4>完善信息</h4>
            <p>选择技术方向，定制学习计划</p>
          </div>
        </div>
        <div class="step-item">
          <div class="step-number">3</div>
          <div class="step-text">
            <h4>开始训练</h4>
            <p>刷题练习，AI模拟面试</p>
          </div>
        </div>
      </div>
    </aside>

    <!-- 右侧注册表单 -->
    <section class="form-section">
      <div class="form-box">
        <div class="form-header">
          <h2 class="form-title">创建新账号</h2>
          <p class="form-subtitle">注册即可获得AI面试训练资格</p>
        </div>

        <form class="register-form" @submit.prevent="handleSubmit">
          <div class="form-group">
            <label>手机号</label>
            <div class="input-wrapper">
              <span class="input-icon">📱</span>
              <input v-model="form.mobile" class="form-input" type="tel" placeholder="请输入手机号" maxlength="11" />
            </div>
          </div>

          <div class="form-group">
            <label>验证码</label>
            <div class="code-row">
              <div class="input-wrapper code-input">
                <span class="input-icon">🔐</span>
                <input v-model="form.code" class="form-input" type="text" placeholder="请输入验证码" maxlength="6" />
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

          <div class="form-group">
            <label>设置密码</label>
            <div class="input-wrapper">
              <span class="input-icon">🔒</span>
              <input
                v-model="form.password"
                class="form-input"
                type="password"
                placeholder="请设置密码（6-20位）"
                maxlength="20"
              />
            </div>
            <div class="password-strength">
              <div class="strength-bar" :class="{ active: passwordStrength >= 1, medium: passwordStrength === 2, strong: passwordStrength === 3 }"></div>
              <div class="strength-bar" :class="{ medium: passwordStrength === 2, strong: passwordStrength === 3 }"></div>
              <div class="strength-bar" :class="{ strong: passwordStrength === 3 }"></div>
            </div>
          </div>

          <div class="form-group">
            <label>确认密码</label>
            <div class="input-wrapper">
              <span class="input-icon">🔒</span>
              <input
                v-model="form.confirmPassword"
                class="form-input"
                type="password"
                placeholder="请再次输入密码"
                maxlength="20"
              />
            </div>
          </div>

          <label class="agreement">
            <input v-model="form.agreed" type="checkbox" />
            <span>
              我已阅读并同意
              <a href="javascript:;" @click.prevent="handleAgreement">《用户协议》</a>
              和
              <a href="javascript:;" @click.prevent="handleAgreement">《隐私政策》</a>
            </span>
          </label>

          <button type="submit" class="submit-btn" :disabled="submitting">
            {{ submitting ? '注册中...' : '立即注册' }}
          </button>
        </form>

        <p class="login-link">
          已有账号？<router-link to="/login">立即登录</router-link>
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

/* 注册步骤条（仅第 1 步激活） */
.register-steps {
  display: flex;
  flex-direction: column;
  gap: 20px;
  width: 100%;
  max-width: 320px;
}

.step-item {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 16px 20px;
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.08);

  &.active {
    background: rgba(255, 255, 255, 0.18);
    box-shadow: 0 4px 16px rgba(0, 0, 0, 0.12);
  }
}

.step-number {
  width: 36px;
  height: 36px;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.25);
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: 700;
  flex-shrink: 0;

  .active & {
    background: #fff;
    color: #667eea;
  }
}

.step-text {
  h4 {
    margin: 0 0 2px;
    font-size: 15px;
  }

  p {
    margin: 0;
    font-size: 12px;
    opacity: 0.85;
  }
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
  margin-bottom: 32px;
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

/* 密码强度条（弱 / 中 / 强） */
.password-strength {
  display: flex;
  gap: 6px;
  margin-top: 8px;
}

.strength-bar {
  flex: 1;
  height: 4px;
  border-radius: 2px;
  background: var(--border-light);
  transition: var(--transition);

  &.active {
    background: var(--danger-color);
  }

  &.medium {
    background: var(--warning-color);
  }

  &.strong {
    background: var(--success-color);
  }
}

.agreement {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  margin-bottom: 24px;
  font-size: 13px;
  color: var(--text-secondary);
  cursor: pointer;

  input {
    margin-top: 3px;
    accent-color: var(--primary-color);
  }

  a {
    color: var(--primary-color);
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

.login-link {
  text-align: center;
  color: var(--text-secondary);
  margin: 0;

  a {
    color: var(--primary-color);
    font-weight: 500;
  }
}

.back-home {
  text-align: center;
  margin: 12px 0 0;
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
