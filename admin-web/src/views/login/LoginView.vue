<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { DataLine, Files, InfoFilled, Lock, User, UserFilled } from '@element-plus/icons-vue'
import { getAdminProfile, loginAdmin } from '@/api/auth'
import { useUserStore } from '@/store/user'
import { usePermissionStore } from '@/store/permission'

const LAST_ACCOUNT_KEY = 'yszx_admin_last_account'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const permissionStore = usePermissionStore()

const formRef = ref<FormInstance>()
const submitting = ref(false)

const form = reactive({
  account: localStorage.getItem(LAST_ACCOUNT_KEY) ?? '',
  password: ''
})
const remember = ref(Boolean(form.account))

const rules: FormRules = {
  account: [
    { required: true, message: '请输入账号', trigger: 'blur' },
    { max: 50, message: '账号长度不能超过 50 位', trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, max: 20, message: '密码长度为 6~20 位', trigger: 'blur' }
  ]
}

const features = [
  { icon: Files, title: '内容与题库', description: '学科、课程、题目与学习路线统一维护' },
  { icon: UserFilled, title: '学员运营', description: '学习数据、账号状态与面试记录一目了然' },
  { icon: DataLine, title: '数据看板', description: '关键指标与增长趋势实时汇总' }
]

async function handleSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    const tokens = await loginAdmin({
      account: form.account.trim(),
      password: form.password
    })
    userStore.setSession(tokens.accessToken, tokens.refreshToken)

    const profile = await getAdminProfile()
    userStore.applyProfile(profile)
    permissionStore.setPermissions(profile.roleCode, profile.permissions)

    if (remember.value) {
      localStorage.setItem(LAST_ACCOUNT_KEY, form.account.trim())
    } else {
      localStorage.removeItem(LAST_ACCOUNT_KEY)
    }

    ElMessage.success('登录成功')
    const rawRedirect = typeof route.query.redirect === 'string' ? route.query.redirect : ''
    const redirect = rawRedirect.startsWith('/') && !rawRedirect.startsWith('//')
      ? rawRedirect
      : '/dashboard'
    await router.replace(redirect)
  } catch {
    // 错误提示由请求拦截器统一展示（30009 / 30010 / 30011 等）
    userStore.clearSession()
    permissionStore.clear()
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="login-page">
    <div class="login-glow glow-a"></div>
    <div class="login-glow glow-b"></div>

    <div class="login-shell">
      <section class="brand-panel">
        <div class="brand-top">
          <span class="brand-mark" aria-hidden="true"></span>
          <strong>云枢智学</strong>
          <span class="brand-badge">管理后台</span>
        </div>

        <div class="brand-copy">
          <el-tag effect="plain" round class="eyebrow">Admin Console</el-tag>
          <h1>让内容、学员与数据<br />在同一处清晰运转</h1>
          <p>从学科与题库维护，到学员学习数据与 AI 面试记录，统一在管理后台完成运营与管理。</p>
        </div>

        <ul class="feature-list">
          <li v-for="feature in features" :key="feature.title">
            <span class="feature-icon">
              <el-icon :size="20"><component :is="feature.icon" /></el-icon>
            </span>
            <div class="feature-copy">
              <strong>{{ feature.title }}</strong>
              <span>{{ feature.description }}</span>
            </div>
          </li>
        </ul>

        <div class="brand-footer">© 2026 云枢智学 · 管理后台</div>
      </section>

      <section class="form-panel">
        <div class="form-inner">
          <div class="form-heading">
            <h2>欢迎回来</h2>
            <p>使用后台账号登录管理控制台</p>
          </div>

          <el-form
            ref="formRef"
            :model="form"
            :rules="rules"
            label-position="top"
            size="large"
            @submit.prevent
          >
            <el-form-item label="账号" prop="account">
              <el-input
                v-model="form.account"
                placeholder="用户名或手机号"
                :prefix-icon="User"
                autocomplete="username"
                maxlength="50"
                @keyup.enter="handleSubmit"
              />
            </el-form-item>

            <el-form-item label="密码" prop="password">
              <el-input
                v-model="form.password"
                type="password"
                placeholder="请输入密码"
                :prefix-icon="Lock"
                show-password
                autocomplete="current-password"
                maxlength="20"
                @keyup.enter="handleSubmit"
              />
            </el-form-item>

            <div class="form-options">
              <el-checkbox v-model="remember">记住账号</el-checkbox>
            </div>

            <el-button class="login-button" :loading="submitting" @click="handleSubmit">
              登 录
            </el-button>
          </el-form>

          <div class="security-tip">
            <el-icon><InfoFilled /></el-icon>
            <span>连续 5 次密码错误，账号将被锁定 5 分钟</span>
          </div>

          <p class="form-footnote">账号由超级管理员在「用户管理」中创建</p>
        </div>
      </section>
    </div>
  </div>
</template>

<style scoped lang="scss">
.login-page {
  position: relative;
  min-height: 100vh;
  display: grid;
  place-items: center;
  padding: 32px;
  overflow: hidden;
  background:
    radial-gradient(900px 520px at 12% 8%, rgba(102, 126, 234, 0.22), transparent 62%),
    radial-gradient(760px 460px at 88% 92%, rgba(118, 75, 162, 0.28), transparent 64%),
    #12131f;
}

.login-glow {
  position: absolute;
  border-radius: 50%;
  filter: blur(90px);
  pointer-events: none;
}

.glow-a {
  width: 380px;
  height: 380px;
  left: -120px;
  top: 16%;
  background: rgba(102, 126, 234, 0.18);
}

.glow-b {
  width: 420px;
  height: 420px;
  right: -160px;
  bottom: -80px;
  background: rgba(201, 166, 255, 0.16);
}

.login-shell {
  position: relative;
  z-index: 1;
  width: min(1120px, 100%);
  min-height: 640px;
  display: grid;
  grid-template-columns: 1.08fr 0.92fr;
  border-radius: 28px;
  overflow: hidden;
  border: 1px solid rgba(255, 255, 255, 0.08);
  box-shadow: 0 40px 120px rgba(0, 0, 0, 0.55);
}

/* ---------- 左侧品牌区 ---------- */
.brand-panel {
  position: relative;
  display: flex;
  flex-direction: column;
  padding: 48px 52px;
  color: #fff;
  background: linear-gradient(155deg, #262840 0%, #1d1e2c 52%, #2a2040 100%);
  overflow: hidden;

  &::before {
    content: '';
    position: absolute;
    inset: 0;
    background-image:
      linear-gradient(rgba(255, 255, 255, 0.045) 1px, transparent 1px),
      linear-gradient(90deg, rgba(255, 255, 255, 0.045) 1px, transparent 1px);
    background-size: 44px 44px;
    -webkit-mask-image: radial-gradient(circle at 28% 24%, #000 0%, transparent 72%);
    mask-image: radial-gradient(circle at 28% 24%, #000 0%, transparent 72%);
    pointer-events: none;
  }

  &::after {
    content: '';
    position: absolute;
    width: 460px;
    height: 460px;
    right: -220px;
    top: -180px;
    border-radius: 50%;
    background: radial-gradient(circle, rgba(142, 162, 255, 0.22), transparent 68%);
    pointer-events: none;
  }

  > * {
    position: relative;
    z-index: 1;
  }
}

.brand-top {
  display: flex;
  align-items: center;
  gap: 12px;

  strong {
    font-size: 20px;
    letter-spacing: 2px;
  }
}

.brand-top .brand-mark {
  font-size: 30px;
}

.brand-badge {
  margin-left: 4px;
  padding: 3px 10px;
  border-radius: 999px;
  border: 1px solid rgba(255, 255, 255, 0.18);
  color: rgba(255, 255, 255, 0.68);
  font-size: 12px;
  letter-spacing: 1px;
}

.brand-copy {
  margin-top: auto;
  padding-top: 48px;

  h1 {
    margin: 22px 0 16px;
    font-size: 38px;
    line-height: 1.35;
    letter-spacing: 1px;
  }

  p {
    max-width: 460px;
    margin: 0;
    color: rgba(255, 255, 255, 0.66);
    font-size: 15px;
    line-height: 1.9;
  }
}

.eyebrow {
  color: #cfd6ff;
  background: rgba(142, 162, 255, 0.1);
  border-color: rgba(142, 162, 255, 0.28);
  letter-spacing: 2px;
}

.feature-list {
  display: grid;
  gap: 18px;
  margin: 40px 0 0;
  padding: 0;
  list-style: none;

  li {
    display: flex;
    align-items: flex-start;
    gap: 14px;
  }
}

.feature-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  flex: none;
  width: 42px;
  height: 42px;
  border-radius: 12px;
  color: #b9c3ff;
  background: rgba(142, 162, 255, 0.12);
  border: 1px solid rgba(142, 162, 255, 0.22);
}

.feature-copy {
  display: flex;
  flex-direction: column;
  gap: 2px;

  strong {
    font-size: 14px;
    font-weight: 600;
  }

  span {
    color: rgba(255, 255, 255, 0.58);
    font-size: 12px;
    line-height: 1.7;
  }
}

.brand-footer {
  margin-top: 40px;
  color: rgba(255, 255, 255, 0.38);
  font-size: 12px;
  letter-spacing: 1px;
}

/* ---------- 右侧表单区 ---------- */
.form-panel {
  display: flex;
  align-items: center;
  padding: 48px;
  background: #fff;
}

.form-inner {
  width: 100%;
  max-width: 360px;
  margin: 0 auto;
}

.form-heading {
  margin-bottom: 32px;

  h2 {
    margin: 0;
    font-size: 28px;
    letter-spacing: 1px;
  }

  p {
    margin: 8px 0 0;
    color: var(--text-secondary);
    font-size: 14px;
  }
}

.form-panel :deep(.el-form-item) {
  margin-bottom: 22px;
}

.form-panel :deep(.el-form-item__label) {
  padding-bottom: 8px;
  font-weight: 600;
  color: var(--text-regular);
}

.form-panel :deep(.el-input__wrapper) {
  height: 44px;
  border-radius: 10px;
  box-shadow: 0 0 0 1px var(--border-light) inset;
  background: #fbfcfe;

  &.is-focus {
    box-shadow: 0 0 0 1px #667eea inset;
    background: #fff;
  }
}

.form-options {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin: -4px 0 22px;
}

.login-button {
  width: 100%;
  height: 44px;
  border: none;
  border-radius: 10px;
  color: #fff;
  font-size: 15px;
  font-weight: 600;
  letter-spacing: 4px;
  background: var(--brand-gradient);
  box-shadow: 0 12px 26px rgba(102, 126, 234, 0.32);
  transition: opacity 0.2s ease, transform 0.2s ease;

  &:hover {
    color: #fff;
    background: var(--brand-gradient);
    opacity: 0.92;
    transform: translateY(-1px);
  }

  &:active {
    transform: translateY(0);
  }
}

.security-tip {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 22px;
  padding: 11px 14px;
  border-radius: 10px;
  color: var(--text-secondary);
  background: #f5f7fa;
  font-size: 12px;
  line-height: 1.6;
}

.form-footnote {
  margin: 18px 0 0;
  color: #b1b6c3;
  font-size: 12px;
  text-align: center;
}

@media (max-width: 920px) {
  .login-page {
    padding: 20px;
  }

  .login-shell {
    grid-template-columns: 1fr;
    width: min(460px, 100%);
    min-height: auto;
  }

  .brand-panel {
    display: none;
  }

  .form-panel {
    padding: 40px 28px;
  }
}
</style>
