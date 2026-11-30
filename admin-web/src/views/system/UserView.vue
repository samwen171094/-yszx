<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import PageContainer from '@/components/PageContainer.vue'
import { useUserStore } from '@/store/user'
import {
  batchDeleteUsers,
  batchUpdateUserStatus,
  createUser,
  deleteUser,
  fetchRoleOptions,
  fetchUserDetail,
  fetchUsers,
  resetUserPassword,
  updateUser
} from '@/api/users'
import type { AdminUserDetail, AdminUserItem, RoleOption } from '@/types/system'
import { formatDateTime, statusText } from '@/utils/format'

const userStore = useUserStore()

const loading = ref(false)
const rows = ref<AdminUserItem[]>([])
const total = ref(0)
const roleOptions = ref<RoleOption[]>([])
const selectedIds = ref<number[]>([])
const tableRef = ref<{ clearSelection: () => void }>()

const query = reactive({
  keyword: '',
  roleId: undefined as number | undefined,
  status: undefined as number | undefined,
  page: 1,
  pageSize: 10
})

const dialogVisible = ref(false)
const dialogMode = ref<'create' | 'edit'>('create')
const editingRow = ref<AdminUserItem | null>(null)
const submitting = ref(false)
const formRef = ref<FormInstance>()
const form = reactive({
  username: '',
  mobile: '',
  email: '',
  roleId: undefined as number | undefined,
  password: '',
  newPassword: '',
  status: 1
})

const drawerVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<AdminUserDetail | null>(null)

const dialogTitle = computed(() => (dialogMode.value === 'create' ? '新增用户' : '编辑用户'))
const isEditingBuiltin = computed(
  () => dialogMode.value === 'edit' && editingRow.value?.isBuiltin === 1
)

const rules: FormRules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { max: 50, message: '用户名长度不能超过 50 位', trigger: 'blur' }
  ],
  mobile: [
    { required: true, message: '请输入手机号', trigger: 'blur' },
    { pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }
  ],
  email: [{ type: 'email', message: '邮箱格式不正确', trigger: 'blur' }],
  roleId: [{ required: true, message: '请选择角色', trigger: 'change' }],
  password: [
    {
      validator: (_rule, value: string, callback) => {
        if (dialogMode.value === 'create' && !value) {
          callback(new Error('请输入密码'))
          return
        }
        if (value && (value.length < 6 || value.length > 20)) {
          callback(new Error('密码长度为 6~20 位'))
          return
        }
        callback()
      },
      trigger: 'blur'
    }
  ],
  newPassword: [
    {
      validator: (_rule, value: string, callback) => {
        if (value && (value.length < 6 || value.length > 20)) {
          callback(new Error('新密码长度为 6~20 位'))
          return
        }
        callback()
      },
      trigger: 'blur'
    }
  ]
}

async function loadUsers() {
  loading.value = true
  try {
    const result = await fetchUsers({
      keyword: query.keyword.trim() || undefined,
      roleId: typeof query.roleId === 'number' ? query.roleId : undefined,
      status: query.status === 0 || query.status === 1 ? query.status : undefined,
      page: query.page,
      pageSize: query.pageSize
    })
    rows.value = result.list
    total.value = result.total
  } finally {
    loading.value = false
  }
}

async function loadRoleOptions() {
  roleOptions.value = await fetchRoleOptions()
}

function handleSearch() {
  query.page = 1
  loadUsers()
}

function handleReset() {
  query.keyword = ''
  query.roleId = undefined
  query.status = undefined
  query.page = 1
  loadUsers()
}

function handleSizeChange() {
  query.page = 1
  loadUsers()
}

function handleSelectionChange(selection: AdminUserItem[]) {
  selectedIds.value = selection.map((item) => item.id)
}

function canSelect(row: AdminUserItem) {
  return row.id !== userStore.user?.id
}

function clearSelection() {
  tableRef.value?.clearSelection()
  selectedIds.value = []
}

function openCreate() {
  dialogMode.value = 'create'
  editingRow.value = null
  form.username = ''
  form.mobile = ''
  form.email = ''
  form.roleId = roleOptions.value[0]?.id
  form.password = ''
  form.newPassword = ''
  form.status = 1
  dialogVisible.value = true
}

function openEdit(row: AdminUserItem) {
  dialogMode.value = 'edit'
  editingRow.value = row
  form.username = row.username
  form.mobile = row.mobile
  form.email = row.email ?? ''
  form.roleId = row.roleId
  form.password = ''
  form.newPassword = ''
  form.status = row.status
  dialogVisible.value = true
}

async function handleSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) {
    return
  }
  submitting.value = true
  try {
    if (dialogMode.value === 'create') {
      await createUser({
        username: form.username.trim(),
        mobile: form.mobile.trim(),
        email: form.email.trim() || null,
        roleId: form.roleId as number,
        password: form.password,
        status: form.status
      })
      ElMessage.success('用户创建成功')
    } else if (editingRow.value) {
      await updateUser(editingRow.value.id, {
        username: form.username.trim(),
        mobile: form.mobile.trim(),
        email: form.email.trim() || null,
        roleId: form.roleId as number,
        newPassword: form.newPassword || undefined,
        status: form.status
      })
      ElMessage.success('用户信息已更新')
    }
    dialogVisible.value = false
    await loadUsers()
  } catch {
    // 错误提示由请求拦截器统一展示
  } finally {
    submitting.value = false
  }
}

async function toggleStatus(row: AdminUserItem) {
  if (row.id === userStore.user?.id) {
    return
  }
  const nextStatus = row.status === 1 ? 0 : 1
  const action = nextStatus === 1 ? '启用' : '禁用'
  try {
    await ElMessageBox.confirm(`确定要${action}用户「${row.username}」吗？`, '状态变更', {
      type: 'warning',
      confirmButtonText: action,
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  try {
    await batchUpdateUserStatus({ ids: [row.id], status: nextStatus })
    ElMessage.success(`已${action}`)
    await loadUsers()
  } catch {
    // 错误提示由请求拦截器统一展示
  }
}

async function handleResetPassword(row: AdminUserItem) {
  try {
    await ElMessageBox.confirm(
      `确定将用户「${row.username}」的密码重置为默认密码吗？`,
      '重置密码',
      { type: 'warning', confirmButtonText: '重置', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  try {
    const result = await resetUserPassword(row.id)
    await ElMessageBox.alert(`新的默认密码为：${result.defaultPassword}`, '重置成功', {
      confirmButtonText: '知道了'
    })
  } catch {
    // 错误提示由请求拦截器统一展示
  }
}

async function handleDelete(row: AdminUserItem) {
  try {
    await ElMessageBox.confirm(`确定要删除用户「${row.username}」吗？`, '删除用户', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  try {
    await deleteUser(row.id)
    ElMessage.success('用户已删除')
    await loadUsers()
  } catch {
    // 错误提示由请求拦截器统一展示
  }
}

async function batchAction(action: 'enable' | 'disable' | 'delete') {
  if (selectedIds.value.length === 0) {
    ElMessage.warning('请先选择用户')
    return
  }
  const actionText = action === 'enable' ? '启用' : action === 'disable' ? '禁用' : '删除'
  try {
    await ElMessageBox.confirm(
      `确定要${actionText}选中的 ${selectedIds.value.length} 个用户吗？`,
      `批量${actionText}`,
      { type: 'warning', confirmButtonText: actionText, cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  try {
    if (action === 'delete') {
      await batchDeleteUsers({ ids: selectedIds.value })
    } else {
      await batchUpdateUserStatus({
        ids: selectedIds.value,
        status: action === 'enable' ? 1 : 0
      })
    }
    ElMessage.success(`已批量${actionText}`)
    clearSelection()
    await loadUsers()
  } catch {
    // 错误提示由请求拦截器统一展示
  }
}

async function openDetail(row: AdminUserItem) {
  drawerVisible.value = true
  detailLoading.value = true
  detail.value = null
  try {
    detail.value = await fetchUserDetail(row.id)
  } finally {
    detailLoading.value = false
  }
}

onMounted(async () => {
  await Promise.all([loadUsers(), loadRoleOptions()])
})
</script>

<template>
  <PageContainer title="用户管理" description="维护后台账号、角色与启用状态">
    <div class="filter-bar">
      <el-input
        v-model="query.keyword"
        class="filter-input"
        placeholder="搜索用户名/手机号"
        clearable
        @keyup.enter="handleSearch"
        @clear="handleSearch"
      >
        <template #prefix><el-icon><Search /></el-icon></template>
      </el-input>

      <el-select
        v-model="query.roleId"
        class="filter-select"
        placeholder="全部角色"
        clearable
        @change="handleSearch"
        @clear="query.roleId = undefined"
      >
        <el-option v-for="role in roleOptions" :key="role.id" :label="role.name" :value="role.id" />
      </el-select>

      <el-select
        v-model="query.status"
        class="filter-select"
        placeholder="全部状态"
        clearable
        @change="handleSearch"
        @clear="query.status = undefined"
      >
        <el-option label="已启用" :value="1" />
        <el-option label="已禁用" :value="0" />
      </el-select>

      <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
      <el-button :icon="Refresh" @click="handleReset">重置</el-button>
    </div>

    <div class="toolbar">
      <div class="batch-actions">
        <span v-if="selectedIds.length" class="selected-text">
          已选择 {{ selectedIds.length }} 项
        </span>
        <el-button size="small" v-permission="'user:edit'" @click="batchAction('enable')">
          批量启用
        </el-button>
        <el-button size="small" v-permission="'user:edit'" @click="batchAction('disable')">
          批量禁用
        </el-button>
        <el-button size="small" type="danger" plain v-permission="'user:disable'" @click="batchAction('delete')">
          批量删除
        </el-button>
      </div>
      <el-button type="primary" :icon="Plus" v-permission="'user:add'" @click="openCreate">
        新增用户
      </el-button>
    </div>

    <el-table
      ref="tableRef"
      v-loading="loading"
      :data="rows"
      row-key="id"
      empty-text="没有找到匹配的用户"
      @selection-change="handleSelectionChange"
    >
      <el-table-column type="selection" width="48" reserve-selection :selectable="canSelect" />

      <el-table-column label="用户" min-width="210">
        <template #default="{ row }">
          <div class="user-cell">
            <el-avatar :size="34" :src="row.avatarUrl || undefined">
              {{ row.username.slice(0, 1) }}
            </el-avatar>
            <div class="user-meta">
              <button type="button" class="user-link" @click="openDetail(row)">
                {{ row.username }}
              </button>
              <span class="user-sub">
                <el-tag v-if="row.isBuiltin === 1" size="small" type="warning" effect="plain">
                  内置
                </el-tag>
                <span>{{ row.email || '未填写邮箱' }}</span>
              </span>
            </div>
          </div>
        </template>
      </el-table-column>

      <el-table-column prop="mobile" label="手机号" width="130" />
      <el-table-column label="角色" width="120">
        <template #default="{ row }">
          <el-tag effect="plain">{{ row.roleName || '-' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'" effect="light">
            {{ statusText(row.status) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="最后登录" width="172">
        <template #default="{ row }">{{ formatDateTime(row.lastLoginAt) }}</template>
      </el-table-column>

      <el-table-column label="操作" width="300" fixed="right">
        <template #default="{ row }">
          <div class="row-actions">
            <el-button link type="primary" v-permission="'user:edit'" @click="openEdit(row)">
              编辑
            </el-button>
            <el-button
              link
              type="primary"
              v-permission="'user:edit'"
              :disabled="row.id === userStore.user?.id"
              @click="toggleStatus(row)"
            >
              {{ row.status === 1 ? '禁用' : '启用' }}
            </el-button>
            <el-button
              link
              type="primary"
              v-permission="'user:edit'"
              @click="handleResetPassword(row)"
            >
              重置密码
            </el-button>
            <el-button
              link
              type="danger"
              v-permission="'user:disable'"
              :disabled="row.id === userStore.user?.id || row.isBuiltin === 1"
              @click="handleDelete(row)"
            >
              删除
            </el-button>
          </div>
        </template>
      </el-table-column>
    </el-table>

    <div class="pagination">
      <el-pagination
        v-model:current-page="query.page"
        v-model:page-size="query.pageSize"
        :total="total"
        :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next, jumper"
        @current-change="loadUsers"
        @size-change="handleSizeChange"
      />
    </div>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="620px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="用户名" prop="username">
              <el-input v-model="form.username" maxlength="50" placeholder="请输入用户名" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="手机号" prop="mobile">
              <el-input v-model="form.mobile" maxlength="11" placeholder="请输入手机号" />
            </el-form-item>
          </el-col>
        </el-row>

        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="邮箱" prop="email">
              <el-input v-model="form.email" maxlength="100" placeholder="选填" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="角色" prop="roleId">
              <el-select v-model="form.roleId" class="full-width" :disabled="isEditingBuiltin">
                <el-option
                  v-for="role in roleOptions"
                  :key="role.id"
                  :label="role.name"
                  :value="role.id"
                />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>

        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item v-if="dialogMode === 'create'" label="密码" prop="password">
              <el-input
                v-model="form.password"
                type="password"
                show-password
                maxlength="20"
                placeholder="6~20 位"
              />
            </el-form-item>
            <el-form-item v-else label="新密码" prop="newPassword">
              <el-input
                v-model="form.newPassword"
                type="password"
                show-password
                maxlength="20"
                placeholder="留空则不修改"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态">
              <el-switch
                v-model="form.status"
                :active-value="1"
                :inactive-value="0"
                active-text="已启用"
                inactive-text="已禁用"
              />
            </el-form-item>
          </el-col>
        </el-row>

        <div v-if="isEditingBuiltin" class="builtin-hint">内置账号的角色不可修改</div>
      </el-form>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleSubmit">保存</el-button>
      </template>
    </el-dialog>

    <el-drawer v-model="drawerVisible" title="用户详情" size="480px">
      <div v-loading="detailLoading" class="detail-body">
        <template v-if="detail">
          <div class="detail-head">
            <el-avatar :size="56" :src="detail.avatarUrl || undefined">
              {{ detail.username.slice(0, 1) }}
            </el-avatar>
            <div class="detail-head-text">
              <h3>{{ detail.username }}</h3>
              <el-tag :type="detail.status === 1 ? 'success' : 'info'" size="small">
                {{ statusText(detail.status) }}
              </el-tag>
            </div>
          </div>

          <el-descriptions :column="1" border>
            <el-descriptions-item label="角色">{{ detail.roleName || '-' }}</el-descriptions-item>
            <el-descriptions-item label="手机号">{{ detail.mobile }}</el-descriptions-item>
            <el-descriptions-item label="邮箱">{{ detail.email || '-' }}</el-descriptions-item>
            <el-descriptions-item label="创建时间">
              {{ formatDateTime(detail.createdAt) }}
            </el-descriptions-item>
            <el-descriptions-item label="最后登录">
              {{ formatDateTime(detail.lastLoginAt) }}
            </el-descriptions-item>
          </el-descriptions>

          <div class="recent-title">最近操作</div>
          <div v-if="detail.recentOperations.length" class="recent-list">
            <div v-for="op in detail.recentOperations" :key="op.id" class="recent-item">
              <el-tag size="small" effect="plain">{{ op.action }}</el-tag>
              <span class="recent-target">{{ op.targetType }} / {{ op.targetName }}</span>
              <span class="recent-time">{{ formatDateTime(op.createdAt) }}</span>
            </div>
          </div>
          <el-empty v-else description="暂无操作记录" :image-size="80" />
        </template>
      </div>
    </el-drawer>
  </PageContainer>
</template>

<style scoped lang="scss">
.filter-bar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 12px;
  margin-bottom: 16px;
}

.filter-input {
  width: 260px;
}

.filter-select {
  width: 150px;
}

.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 12px;
}

.batch-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.selected-text {
  color: var(--text-secondary);
  font-size: 13px;
}

.user-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}

.user-meta {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.user-link {
  padding: 0;
  border: none;
  background: transparent;
  color: var(--text-primary);
  font-size: 14px;
  font-weight: 600;
  text-align: left;
  cursor: pointer;

  &:hover {
    color: var(--primary-color);
  }
}

.user-sub {
  display: flex;
  align-items: center;
  gap: 6px;
  color: var(--text-secondary);
  font-size: 12px;
}

.row-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 2px;
}

.pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.full-width {
  width: 100%;
}

.builtin-hint {
  margin: -4px 0 0 90px;
  color: var(--text-secondary);
  font-size: 12px;
}

.detail-body {
  min-height: 240px;
}

.detail-head {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-bottom: 20px;
}

.detail-head-text {
  display: flex;
  flex-direction: column;
  gap: 6px;

  h3 {
    margin: 0;
    font-size: 18px;
  }
}

.recent-title {
  margin: 24px 0 12px;
  font-weight: 600;
}

.recent-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.recent-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 12px;
  border-radius: 8px;
  background: #f7f8fb;
}

.recent-target {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: var(--text-regular);
  font-size: 13px;
}

.recent-time {
  color: var(--text-secondary);
  font-size: 12px;
  white-space: nowrap;
}
</style>
