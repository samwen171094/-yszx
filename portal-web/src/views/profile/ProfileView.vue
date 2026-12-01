<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { updateProfile, uploadAvatar } from '@/api/profile'
import { useUserStore } from '@/store/user'
import { useSiteStore } from '@/store/site'
import { cropAvatar } from '@/utils/image'

const userStore = useUserStore()
const siteStore = useSiteStore()

const loading = ref(true)
const saving = ref(false)
const uploadingAvatar = ref(false)
const avatarInputRef = ref<HTMLInputElement>()

/** 基本信息表单（P-M02：用户名必填，手机号只读脱敏） */
const form = reactive({
  nickname: '',
  email: '',
  gender: 1
})

const profile = computed(() => userStore.profile)

/** 头像图片加载失败时回退首字占位 */
const avatarBroken = ref(false)

/** 头像展示：已设置头像 → 站内直链；否则回退站点默认头像（P-M02 口径） */
const avatarUrl = computed(() =>
  avatarBroken.value ? '' : profile.value?.avatar || siteStore.defaultAvatar || ''
)

function onAvatarError() {
  avatarBroken.value = true
}

const genderOptions = [
  { value: 1, label: '男' },
  { value: 2, label: '女' },
  { value: 0, label: '保密' }
]

onMounted(async () => {
  try {
    await userStore.loadProfile()
    fillForm()
  } catch {
    // 401 由请求层统一跳转登录页
  } finally {
    loading.value = false
  }
})

function fillForm() {
  const current = userStore.profile
  if (!current) return
  avatarBroken.value = false
  form.nickname = current.nickname
  form.email = current.email ?? ''
  form.gender = current.gender
}

/** 保存修改（P-M02） */
async function handleSave() {
  if (!form.nickname.trim()) {
    ElMessage.warning('请输入用户名')
    return
  }
  if (form.email && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email)) {
    ElMessage.warning('邮箱格式不正确')
    return
  }

  saving.value = true
  try {
    await updateProfile({
      nickname: form.nickname.trim(),
      email: form.email.trim() || null,
      gender: form.gender
    })
    await userStore.loadProfile(true)
    fillForm()
    ElMessage.success('个人信息保存成功')
  } finally {
    saving.value = false
  }
}

function triggerAvatarUpload() {
  avatarInputRef.value?.click()
}

/** 上传头像：前端 canvas 居中裁剪 200×200 → P-M05 上传 → P-M02 保存直链 */
async function handleAvatarChange(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  if (!file) return

  uploadingAvatar.value = true
  try {
    const cropped = await cropAvatar(file)
    const { url } = await uploadAvatar(cropped, `avatar${cropped.type === 'image/png' ? '.png' : '.jpg'}`)
    await updateProfile({
      nickname: form.nickname.trim() || userStore.profile?.nickname || '学员',
      email: form.email.trim() || null,
      gender: form.gender,
      avatar: url
    })
    await userStore.loadProfile(true)
    fillForm()
    ElMessage.success('头像更新成功')
  } catch (error) {
    // 图片本地校验失败（格式/尺寸）走此处提示；接口错误已由请求层提示
    if (error instanceof Error && error.message && !(error as { code?: number }).code) {
      ElMessage.warning(error.message)
    }
  } finally {
    uploadingAvatar.value = false
  }
}
</script>

<template>
  <div class="profile-page" v-loading="loading">
    <!-- 页头 -->
    <div class="page-header">
      <div class="header-inner">
        <div>
          <h1 class="page-title">个人中心</h1>
          <p class="page-subtitle">管理你的个人信息和账户设置</p>
        </div>
        <div class="breadcrumb">
          <router-link to="/">首页</router-link>
          <span>/</span>
          <span>个人中心</span>
        </div>
      </div>
    </div>

    <div class="profile-container" v-if="profile">
      <!-- 左侧用户卡片 -->
      <aside class="user-card">
        <div class="user-avatar-large">
          <img v-if="avatarUrl" :src="avatarUrl" alt="" @error="onAvatarError" />
          <span v-else>{{ profile.nickname.slice(0, 1) }}</span>
        </div>
        <h2 class="user-name">{{ profile.nickname }}</h2>
        <span class="user-role">普通学员</span>
        <div class="user-stats">
          <div class="user-stat">
            <div class="user-stat-value">{{ profile.stats.practiceCount }}</div>
            <div class="user-stat-label">做题数</div>
          </div>
          <div class="user-stat">
            <div class="user-stat-value">{{ profile.stats.interviewCount }}</div>
            <div class="user-stat-label">面试数</div>
          </div>
          <div class="user-stat">
            <div class="user-stat-value">{{ profile.stats.wrongQuestionCount }}</div>
            <div class="user-stat-label">错题数</div>
          </div>
        </div>
      </aside>

      <!-- 右侧内容 -->
      <div class="profile-content">
        <!-- 基本信息 -->
        <section class="content-card">
          <div class="content-header">
            <h3 class="content-title">基本信息</h3>
          </div>
          <div class="content-body">
            <div class="avatar-upload">
              <div class="avatar-preview">
                <img v-if="avatarUrl" :src="avatarUrl" alt="" @error="onAvatarError" />
                <span v-else>{{ profile.nickname.slice(0, 1) }}</span>
              </div>
              <div class="avatar-info">
                <h4>修改头像</h4>
                <p>支持 JPG、PNG 格式，建议尺寸 200x200</p>
                <button type="button" class="ghost-btn" :disabled="uploadingAvatar" @click="triggerAvatarUpload">
                  {{ uploadingAvatar ? '上传中...' : '上传头像' }}
                </button>
                <input
                  ref="avatarInputRef"
                  type="file"
                  accept="image/jpeg,image/png"
                  class="hidden-input"
                  @change="handleAvatarChange"
                />
              </div>
            </div>

            <div class="form-area">
              <div class="form-row">
                <div class="form-item">
                  <label>用户名</label>
                  <input v-model="form.nickname" type="text" placeholder="请输入用户名" maxlength="20" />
                </div>
                <div class="form-item">
                  <label>手机号</label>
                  <input :value="profile.mobile" type="text" class="readonly" readonly />
                </div>
              </div>
              <div class="form-row">
                <div class="form-item">
                  <label>邮箱</label>
                  <input v-model="form.email" type="email" placeholder="请输入邮箱（可留空）" maxlength="100" />
                </div>
                <div class="form-item">
                  <label>性别</label>
                  <select v-model="form.gender">
                    <option v-for="option in genderOptions" :key="option.value" :value="option.value">
                      {{ option.label }}
                    </option>
                  </select>
                </div>
              </div>
              <div class="form-actions">
                <button type="button" class="primary-btn" :disabled="saving" @click="handleSave">
                  {{ saving ? '保存中...' : '保存修改' }}
                </button>
              </div>
            </div>
          </div>
        </section>

        <!-- 学习数据 -->
        <section class="content-card">
          <div class="content-header">
            <h3 class="content-title">学习数据</h3>
          </div>
          <div class="content-body">
            <div class="learning-grid">
              <div class="learning-item">
                <div class="learning-icon">📚</div>
                <div class="learning-value">{{ profile.stats.practiceCount }}</div>
                <div class="learning-label">已完成题目</div>
              </div>
              <div class="learning-item">
                <div class="learning-icon">✅</div>
                <div class="learning-value">{{ profile.study.accuracyRate }}%</div>
                <div class="learning-label">正确率</div>
              </div>
              <div class="learning-item">
                <div class="learning-icon">🤖</div>
                <div class="learning-value">{{ profile.stats.interviewCount }}</div>
                <div class="learning-label">AI面试次数</div>
              </div>
            </div>
          </div>
        </section>
      </div>
    </div>
  </div>
</template>

<style scoped lang="scss">
.profile-page {
  max-width: 1200px;
  margin: 0 auto;
  padding: 0 24px 64px;
  min-height: 60vh;
}

/* ===================== 页头 ===================== */
.page-header {
  padding: 32px 0 24px;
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

/* ===================== 布局 ===================== */
.profile-container {
  display: grid;
  grid-template-columns: 300px minmax(0, 1fr);
  gap: 24px;
  align-items: start;
}

/* ===================== 用户卡片 ===================== */
.user-card {
  background: var(--bg-white);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  padding: 32px 24px;
  text-align: center;
  position: sticky;
  top: 88px;
}

.user-avatar-large {
  width: 96px;
  height: 96px;
  margin: 0 auto 16px;
  border-radius: 50%;
  overflow: hidden;
  background: var(--brand-gradient);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 36px;
  font-weight: 600;

  img {
    width: 100%;
    height: 100%;
    object-fit: cover;
  }
}

.user-name {
  margin: 0 0 8px;
  font-size: 20px;
}

.user-role {
  display: inline-block;
  padding: 2px 12px;
  border-radius: var(--radius-round);
  background: #ecf5ff;
  color: var(--primary-color);
  font-size: 12px;
}

.user-stats {
  display: flex;
  margin-top: 24px;
  border-top: 1px solid var(--border-light);
  padding-top: 20px;
}

.user-stat {
  flex: 1;

  & + & {
    border-left: 1px solid var(--border-light);
  }
}

.user-stat-value {
  font-size: 20px;
  font-weight: 700;
  color: var(--text-primary);
}

.user-stat-label {
  margin-top: 2px;
  font-size: 12px;
  color: var(--text-secondary);
}

/* ===================== 内容卡片 ===================== */
.content-card {
  background: var(--bg-white);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  overflow: hidden;

  & + & {
    margin-top: 24px;
  }
}

.content-header {
  padding: 20px 24px;
  border-bottom: 1px solid var(--border-light);
}

.content-title {
  margin: 0;
  font-size: 17px;
}

.content-body {
  padding: 24px;
}

/* 头像上传 */
.avatar-upload {
  display: flex;
  align-items: center;
  gap: 20px;
}

.avatar-preview {
  width: 80px;
  height: 80px;
  border-radius: 50%;
  overflow: hidden;
  background: var(--brand-gradient);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 32px;
  font-weight: 600;
  flex-shrink: 0;

  img {
    width: 100%;
    height: 100%;
    object-fit: cover;
  }
}

.avatar-info {
  h4 {
    margin: 0 0 4px;
    font-size: 14px;
  }

  p {
    margin: 0 0 12px;
    font-size: 12px;
    color: var(--text-secondary);
  }
}

.hidden-input {
  display: none;
}

/* 表单 */
.form-area {
  margin-top: 24px;
}

.form-row {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 20px;
  margin-bottom: 20px;
}

.form-item {
  label {
    display: block;
    margin-bottom: 8px;
    font-size: 14px;
    color: var(--text-regular);
    font-weight: 500;
  }

  input,
  select {
    width: 100%;
    padding: 10px 12px;
    border: 1px solid var(--border-color);
    border-radius: var(--radius-md);
    font-size: 14px;
    color: var(--text-primary);
    background: #fff;
    box-sizing: border-box;
    transition: var(--transition);

    &:focus {
      outline: none;
      border-color: var(--primary-color);
      box-shadow: 0 0 0 2px rgba(64, 158, 255, 0.12);
    }

    &.readonly {
      background: var(--bg-color);
      color: var(--text-secondary);
      cursor: not-allowed;
    }
  }
}

.form-actions {
  text-align: right;
  margin-top: 4px;
}

/* 按钮 */
.primary-btn {
  padding: 10px 28px;
  border: none;
  border-radius: var(--radius-md);
  background: var(--primary-color);
  color: #fff;
  font-size: 14px;
  cursor: pointer;
  transition: var(--transition);

  &:hover:not(:disabled) {
    background: var(--primary-dark);
  }

  &:disabled {
    opacity: 0.6;
    cursor: not-allowed;
  }
}

.ghost-btn {
  padding: 8px 18px;
  border: 1px solid var(--border-color);
  border-radius: var(--radius-md);
  background: #fff;
  color: var(--text-regular);
  font-size: 13px;
  cursor: pointer;
  transition: var(--transition);

  &:hover:not(:disabled) {
    color: var(--primary-color);
    border-color: var(--primary-color);
  }

  &:disabled {
    opacity: 0.6;
    cursor: not-allowed;
  }
}

/* 学习数据 */
.learning-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 16px;
}

.learning-item {
  text-align: center;
  padding: 20px;
  background: var(--bg-color);
  border-radius: var(--radius-md);
}

.learning-icon {
  font-size: 28px;
  margin-bottom: 8px;
}

.learning-value {
  font-size: 24px;
  font-weight: 700;
  color: var(--text-primary);
  margin-bottom: 4px;
}

.learning-label {
  font-size: 13px;
  color: var(--text-secondary);
}

/* ===================== 响应式 ===================== */
@media (max-width: 1024px) {
  .profile-container {
    grid-template-columns: 1fr;
  }

  .user-card {
    position: static;
  }

  .form-row {
    grid-template-columns: 1fr;
  }

  .learning-grid {
    grid-template-columns: repeat(3, 1fr);
    gap: 8px;
  }
}

@media (max-width: 640px) {
  .header-inner {
    flex-direction: column;
    align-items: flex-start;
  }

  .learning-grid {
    grid-template-columns: 1fr;
  }
}
</style>
