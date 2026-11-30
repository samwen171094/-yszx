<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'

const router = useRouter()
const formRef = ref<FormInstance>()
const submitting = ref(false)

const form = reactive({
  mobile: '',
  password: ''
})

const rules: FormRules = {
  mobile: [
    { required: true, message: '请输入手机号', trigger: 'blur' },
    { pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, max: 20, message: '密码长度为 6~20 位', trigger: 'blur' }
  ]
}

async function handleSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  // 账号与认证接口将在「账号与门户」模块开发阶段接入（POST /api/portal/v1/auth/login）。
  ElMessage.info('登录接口将在「账号与门户」模块开发阶段接入')
  submitting.value = false
}
</script>

<template>
  <div class="auth-page">
    <div class="auth-card">
      <router-link to="/" class="brand">
        <span class="brand-mark" aria-hidden="true"></span>
        <span>云枢智学</span>
      </router-link>

      <h1>欢迎回来</h1>
      <p class="subtitle">登录后继续你的学习进度</p>

      <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent>
        <el-form-item label="手机号" prop="mobile">
          <el-input v-model="form.mobile" placeholder="请输入手机号" maxlength="11" />
        </el-form-item>
        <el-form-item label="密码" prop="password">
          <el-input
            v-model="form.password"
            type="password"
            placeholder="请输入密码"
            show-password
            maxlength="20"
            @keyup.enter="handleSubmit"
          />
        </el-form-item>

        <el-button
          type="primary"
          class="submit-button"
          :loading="submitting"
          @click="handleSubmit"
        >
          登录
        </el-button>
      </el-form>

      <div class="auth-tip">
        注册、找回密码与登录认证接口将在「账号与门户」模块开发阶段接入
      </div>

      <router-link to="/" class="back-home">返回首页</router-link>
    </div>
  </div>
</template>

<style scoped lang="scss">
.auth-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 24px;
  background: var(--brand-gradient);
}

.auth-card {
  width: 100%;
  max-width: 400px;
  padding: 36px;
  border-radius: 20px;
  background: var(--bg-white);
  box-shadow: var(--shadow-lg);
}

.brand {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 28px;
  color: var(--text-primary);
  font-size: 18px;
  font-weight: 700;
}

.brand-mark {
  font-size: 24px;
}

h1 {
  margin: 0 0 6px;
  font-size: 26px;
}

.subtitle {
  margin: 0 0 28px;
  color: var(--text-secondary);
}

.submit-button {
  width: 100%;
  margin-top: 8px;
}

.auth-tip {
  margin-top: 18px;
  padding: 12px 14px;
  border-radius: 10px;
  color: var(--text-secondary);
  background: #f5f7fa;
  font-size: 12px;
  line-height: 1.7;
}

.back-home {
  display: block;
  margin-top: 20px;
  text-align: center;
  font-size: 13px;
}
</style>
