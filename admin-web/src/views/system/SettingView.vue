<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import {
  ElMessage,
  ElMessageBox,
  type FormInstance,
  type FormRules,
  type UploadRawFile,
  type UploadRequestOptions
} from 'element-plus'
import { Check, Refresh, UserFilled } from '@element-plus/icons-vue'
import PageContainer from '@/components/PageContainer.vue'
import { fetchSettings, resetSettings, saveSettings, uploadImage } from '@/api/settings'
import { usePermissionStore } from '@/store/permission'
import type { SiteSettings } from '@/types/system'

const permissionStore = usePermissionStore()
const canEdit = computed(() => permissionStore.hasPermission('system:setting'))

const loading = ref(false)
const saving = ref(false)
const resetting = ref(false)
const logoUploading = ref(false)
const avatarUploading = ref(false)
const formRef = ref<FormInstance>()

const form = reactive({
  siteName: '',
  siteDescription: '',
  logoUrl: null as string | null,
  defaultAvatar: null as string | null
})

const rules: FormRules = {
  siteName: [
    { required: true, message: '请输入平台名称', trigger: 'blur' },
    { max: 50, message: '平台名称不能超过 50 位', trigger: 'blur' }
  ]
}

function applySettings(settings: SiteSettings) {
  form.siteName = settings.siteName
  form.siteDescription = settings.siteDescription ?? ''
  form.logoUrl = settings.logoUrl
  form.defaultAvatar = settings.defaultAvatar
}

async function loadSettings() {
  loading.value = true
  try {
    applySettings(await fetchSettings())
  } finally {
    loading.value = false
  }
}

async function handleSave() {
  if (!canEdit.value) {
    return
  }
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) {
    return
  }
  saving.value = true
  try {
    const settings = await saveSettings({
      siteName: form.siteName.trim(),
      siteDescription: form.siteDescription.trim() || null,
      logoUrl: form.logoUrl,
      defaultAvatar: form.defaultAvatar
    })
    applySettings(settings)
    ElMessage.success('设置已保存')
  } catch {
    // 错误提示由请求拦截器统一展示
  } finally {
    saving.value = false
  }
}

async function handleReset() {
  if (!canEdit.value) {
    return
  }
  try {
    await ElMessageBox.confirm(
      '确定要恢复默认设置吗？平台描述、Logo 与默认头像将被清空。',
      '恢复默认设置',
      { type: 'warning', confirmButtonText: '重置', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  resetting.value = true
  try {
    const settings = await resetSettings()
    applySettings(settings)
    ElMessage.success('已恢复默认设置')
  } catch {
    // 错误提示由请求拦截器统一展示
  } finally {
    resetting.value = false
  }
}

function beforeUpload(file: UploadRawFile) {
  const allowed = ['image/jpeg', 'image/png'].includes(file.type)
  const sizeOk = file.size <= 5 * 1024 * 1024
  if (!allowed || !sizeOk) {
    ElMessage.error('仅支持 JPG/PNG 图片，且大小不超过 5MB')
    return false
  }
  return true
}

async function handleUpload(options: UploadRequestOptions, field: 'logo' | 'avatar') {
  if (!canEdit.value) {
    return
  }
  const uploading = field === 'logo' ? logoUploading : avatarUploading
  uploading.value = true
  try {
    const result = await uploadImage(options.file)
    if (field === 'logo') {
      form.logoUrl = result.url
    } else {
      form.defaultAvatar = result.url
    }
    options.onSuccess(result)
    ElMessage.success('图片上传成功，保存设置后生效')
  } catch {
    // 错误提示由请求拦截器统一展示
  } finally {
    uploading.value = false
  }
}

function uploadLogo(options: UploadRequestOptions) {
  return handleUpload(options, 'logo')
}

function uploadAvatar(options: UploadRequestOptions) {
  return handleUpload(options, 'avatar')
}

onMounted(loadSettings)
</script>

<template>
  <PageContainer title="系统设置" description="配置平台的基本信息与展示内容">
    <div v-loading="loading" class="settings-panel">
      <el-alert
        v-if="!canEdit"
        type="info"
        show-icon
        :closable="false"
        title="当前账号仅可查看设置，修改需要「系统设置」权限"
        class="permission-alert"
      />

      <div class="panel-title">基本信息设置</div>
      <div class="panel-desc">配置平台的基本信息与展示内容</div>

      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        :disabled="!canEdit"
        label-width="110px"
        class="settings-form"
      >
        <el-form-item label="平台名称" prop="siteName">
          <div class="field-block">
            <el-input v-model="form.siteName" maxlength="50" placeholder="请输入平台名称" />
            <div class="field-hint">显示在浏览器标题和页面 Logo 旁的名称</div>
          </div>
        </el-form-item>

        <el-form-item label="平台描述">
          <el-input
            v-model="form.siteDescription"
            type="textarea"
            :rows="4"
            maxlength="255"
            show-word-limit
            placeholder="请输入平台描述"
          />
        </el-form-item>

        <el-form-item label="Logo">
          <div class="upload-row">
            <div class="logo-preview">
              <img v-if="form.logoUrl" :src="form.logoUrl" alt="平台 Logo" />
              <span v-else class="brand-mark" aria-hidden="true"></span>
            </div>
            <div class="upload-meta">
              <el-upload
                :show-file-list="false"
                :http-request="uploadLogo"
                :before-upload="beforeUpload"
                accept="image/jpeg,image/png"
                :disabled="!canEdit"
              >
                <el-button :loading="logoUploading" :disabled="!canEdit">选择文件</el-button>
              </el-upload>
              <div class="field-hint">建议尺寸 256×256px，支持 JPG/PNG，不超过 5MB</div>
            </div>
          </div>
        </el-form-item>

        <el-form-item label="默认头像">
          <div class="upload-row">
            <div class="avatar-preview">
              <img v-if="form.defaultAvatar" :src="form.defaultAvatar" alt="默认头像" />
              <el-icon v-else :size="26"><UserFilled /></el-icon>
            </div>
            <div class="upload-meta">
              <el-upload
                :show-file-list="false"
                :http-request="uploadAvatar"
                :before-upload="beforeUpload"
                accept="image/jpeg,image/png"
                :disabled="!canEdit"
              >
                <el-button :loading="avatarUploading" :disabled="!canEdit">选择文件</el-button>
              </el-upload>
              <div class="field-hint">用户未设置头像时显示，支持 JPG/PNG，不超过 5MB</div>
            </div>
          </div>
        </el-form-item>
      </el-form>

      <div class="settings-footer">
        <el-button :icon="Refresh" :loading="resetting" :disabled="!canEdit" @click="handleReset">
          重置
        </el-button>
        <el-button
          type="primary"
          :icon="Check"
          :loading="saving"
          :disabled="!canEdit"
          @click="handleSave"
        >
          保存设置
        </el-button>
      </div>
    </div>
  </PageContainer>
</template>

<style scoped lang="scss">
.settings-panel {
  max-width: 860px;
}

.permission-alert {
  margin-bottom: 18px;
}

.panel-title {
  font-size: 18px;
  font-weight: 600;
}

.panel-desc {
  margin: 4px 0 24px;
  color: var(--text-secondary);
  font-size: 13px;
}

.settings-form {
  max-width: 720px;
}

.field-block {
  width: 100%;
}

.field-hint {
  margin-top: 6px;
  color: var(--text-secondary);
  font-size: 12px;
  line-height: 1.6;
}

.upload-row {
  display: flex;
  align-items: center;
  gap: 20px;
}

.upload-meta {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 8px;
}

.logo-preview {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 88px;
  height: 88px;
  flex: none;
  border: 1px dashed var(--border-color, #dcdfe6);
  border-radius: 12px;
  background: #fafbfd;
  overflow: hidden;

  .brand-mark {
    font-size: 36px;
  }

  img {
    width: 100%;
    height: 100%;
    object-fit: contain;
  }
}

.avatar-preview {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 76px;
  height: 76px;
  flex: none;
  border: 1px dashed var(--border-color, #dcdfe6);
  border-radius: 50%;
  background: #fafbfd;
  color: var(--text-secondary);
  overflow: hidden;

  img {
    width: 100%;
    height: 100%;
    object-fit: cover;
  }
}

.settings-footer {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
  margin-top: 28px;
  padding-top: 20px;
  border-top: 1px solid #f0f1f5;
}
</style>
