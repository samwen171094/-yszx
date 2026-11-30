<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { Lock, Plus, UserFilled } from '@element-plus/icons-vue'
import PageContainer from '@/components/PageContainer.vue'
import {
  createRole,
  deleteRole,
  fetchPermissionTree,
  fetchRoles,
  saveRolePermissions
} from '@/api/roles'
import type { PermissionGroup, RoleItem } from '@/types/system'

const loading = ref(false)
const roles = ref<RoleItem[]>([])
const permissionGroups = ref<PermissionGroup[]>([])

const createVisible = ref(false)
const creating = ref(false)
const createFormRef = ref<FormInstance>()
const createForm = reactive({
  name: '',
  code: '',
  description: ''
})

const permVisible = ref(false)
const permRole = ref<RoleItem | null>(null)
const permGroups = ref<PermissionGroup[]>([])
const permLoading = ref(false)
const saving = ref(false)
const checkedLeafIds = ref<Set<number>>(new Set())

const createRules: FormRules = {
  name: [
    { required: true, message: '请输入角色名称', trigger: 'blur' },
    { max: 50, message: '角色名称不能超过 50 位', trigger: 'blur' }
  ],
  code: [
    { required: true, message: '请输入角色编码', trigger: 'blur' },
    { max: 50, message: '角色编码不能超过 50 位', trigger: 'blur' }
  ],
  description: [{ max: 255, message: '角色描述不能超过 255 位', trigger: 'blur' }]
}

const description = computed(() => `共 ${roles.value.length} 个角色`)

const permissionLabelMap = computed(() => {
  const map = new Map<string, string>()
  for (const group of permissionGroups.value) {
    for (const permission of group.permissions) {
      map.set(permission.code, `${group.name}·${permission.name}`)
    }
  }
  return map
})

function permissionLabel(code: string) {
  return permissionLabelMap.value.get(code) ?? code
}

function permissionTags(role: RoleItem) {
  if (role.isSuperAdmin) {
    return ['全部权限']
  }
  if (role.permissions.length === 0) {
    return ['暂无权限']
  }
  return role.permissions.slice(0, 6).map(permissionLabel)
}

function extraPermissionCount(role: RoleItem) {
  if (role.isSuperAdmin) {
    return 0
  }
  return Math.max(0, role.permissions.length - 6)
}

async function loadAll() {
  loading.value = true
  try {
    const [roleList, groups] = await Promise.all([fetchRoles(), fetchPermissionTree()])
    roles.value = roleList
    permissionGroups.value = groups
  } finally {
    loading.value = false
  }
}

function openCreate() {
  createForm.name = ''
  createForm.code = ''
  createForm.description = ''
  createVisible.value = true
}

async function submitCreate() {
  const valid = await createFormRef.value?.validate().catch(() => false)
  if (!valid) {
    return
  }
  creating.value = true
  try {
    await createRole({
      name: createForm.name.trim(),
      code: createForm.code.trim(),
      description: createForm.description.trim() || null
    })
    ElMessage.success('角色创建成功')
    createVisible.value = false
    await loadAll()
  } catch {
    // 错误提示由请求拦截器统一展示
  } finally {
    creating.value = false
  }
}

async function handleDelete(role: RoleItem) {
  if (role.isSuperAdmin || role.userCount > 0) {
    return
  }
  try {
    await ElMessageBox.confirm(
      `确定要删除角色「${role.name}」吗？此操作不可撤销。`,
      '删除角色',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  try {
    await deleteRole(role.id)
    ElMessage.success('角色已删除')
    await loadAll()
  } catch {
    // 错误提示由请求拦截器统一展示
  }
}

async function openPermissions(role: RoleItem) {
  if (role.isSuperAdmin) {
    return
  }
  permRole.value = role
  permVisible.value = true
  permLoading.value = true
  try {
    const groups = await fetchPermissionTree(role.id)
    permGroups.value = groups
    const checked = new Set<number>()
    for (const group of groups) {
      for (const permission of group.permissions) {
        if (permission.checked) {
          checked.add(permission.id)
        }
      }
    }
    checkedLeafIds.value = checked
  } finally {
    permLoading.value = false
  }
}

function isGroupChecked(group: PermissionGroup) {
  return (
    group.permissions.length > 0 &&
    group.permissions.every((permission) => checkedLeafIds.value.has(permission.id))
  )
}

function isGroupIndeterminate(group: PermissionGroup) {
  const checkedCount = group.permissions.filter((permission) =>
    checkedLeafIds.value.has(permission.id)
  ).length
  return checkedCount > 0 && checkedCount < group.permissions.length
}

function handleGroupCheckbox(group: PermissionGroup, value: unknown) {
  const next = new Set(checkedLeafIds.value)
  for (const permission of group.permissions) {
    if (Boolean(value)) {
      next.add(permission.id)
    } else {
      next.delete(permission.id)
    }
  }
  checkedLeafIds.value = next
}

function handleLeafCheckbox(id: number, value: unknown) {
  const next = new Set(checkedLeafIds.value)
  if (Boolean(value)) {
    next.add(id)
  } else {
    next.delete(id)
  }
  checkedLeafIds.value = next
}

async function submitPermissions() {
  if (!permRole.value) {
    return
  }
  saving.value = true
  try {
    await saveRolePermissions(permRole.value.id, [...checkedLeafIds.value])
    ElMessage.success('角色权限已保存')
    permVisible.value = false
    await loadAll()
  } catch {
    // 错误提示由请求拦截器统一展示
  } finally {
    saving.value = false
  }
}

onMounted(loadAll)
</script>

<template>
  <PageContainer title="角色管理" :description="description">
    <template #actions>
      <el-button type="primary" :icon="Plus" @click="openCreate">新增角色</el-button>
    </template>

    <div v-loading="loading" class="roles-grid">
      <article v-for="role in roles" :key="role.id" class="role-card">
        <div class="role-head">
          <div class="role-icon">
            <el-icon :size="22">
              <Lock v-if="role.isSuperAdmin" />
              <UserFilled v-else />
            </el-icon>
          </div>
          <div class="role-title">
            <h3>{{ role.name }}</h3>
            <code>{{ role.code }}</code>
          </div>
          <el-tag v-if="role.isSuperAdmin" type="warning" effect="plain">内置</el-tag>
        </div>

        <p class="role-desc">{{ role.description || '暂无描述' }}</p>

        <div class="role-meta">
          <span>用户数</span>
          <strong>{{ role.userCount }}</strong>
        </div>

        <div class="perm-tags">
          <el-tag
            v-for="tag in permissionTags(role)"
            :key="tag"
            size="small"
            effect="plain"
            :type="role.isSuperAdmin ? 'warning' : 'info'"
          >
            {{ tag }}
          </el-tag>
          <el-tag v-if="extraPermissionCount(role) > 0" size="small" type="info" effect="plain">
            +{{ extraPermissionCount(role) }}
          </el-tag>
        </div>

        <div class="role-footer">
          <el-button size="small" :disabled="role.isSuperAdmin" @click="openPermissions(role)">
            编辑权限
          </el-button>
          <el-button
            size="small"
            type="danger"
            plain
            :disabled="role.isSuperAdmin || role.userCount > 0"
            @click="handleDelete(role)"
          >
            删除
          </el-button>
        </div>
      </article>
    </div>

    <el-empty
      v-if="!loading && roles.length === 0"
      description="暂无角色数据，点击右上角新增角色"
    >
      <el-button type="primary" @click="openCreate">新增角色</el-button>
    </el-empty>

    <el-dialog v-model="createVisible" title="新增角色" width="520px" destroy-on-close>
      <el-form ref="createFormRef" :model="createForm" :rules="createRules" label-width="90px">
        <el-form-item label="角色名称" prop="name">
          <el-input v-model="createForm.name" maxlength="50" placeholder="请输入角色名称" />
        </el-form-item>
        <el-form-item label="角色编码" prop="code">
          <el-input v-model="createForm.code" maxlength="50" placeholder="如 editor、reviewer" />
        </el-form-item>
        <el-form-item label="角色描述" prop="description">
          <el-input
            v-model="createForm.description"
            type="textarea"
            :rows="3"
            maxlength="255"
            show-word-limit
            placeholder="选填"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="creating" @click="submitCreate">确定</el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="permVisible"
      :title="`编辑权限 - ${permRole?.name ?? ''}`"
      width="760px"
      destroy-on-close
    >
      <div v-loading="permLoading" class="perm-dialog">
        <div v-for="group in permGroups" :key="group.id" class="perm-group">
          <div class="perm-group-head">
            <el-checkbox
              :model-value="isGroupChecked(group)"
              :indeterminate="isGroupIndeterminate(group)"
              @change="handleGroupCheckbox(group, $event)"
            >
              {{ group.name }}
            </el-checkbox>
            <code>{{ group.code }}</code>
          </div>
          <div class="perm-leaves">
            <el-checkbox
              v-for="leaf in group.permissions"
              :key="leaf.id"
              :model-value="checkedLeafIds.has(leaf.id)"
              @change="handleLeafCheckbox(leaf.id, $event)"
            >
              {{ leaf.name }}
              <code>{{ leaf.code }}</code>
            </el-checkbox>
          </div>
        </div>
      </div>
      <template #footer>
        <el-button @click="permVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitPermissions">保存权限</el-button>
      </template>
    </el-dialog>
  </PageContainer>
</template>

<style scoped lang="scss">
.roles-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}

.role-card {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 20px;
  border-radius: var(--radius-lg);
  background: #fff;
  border: 1px solid var(--border-light);
  box-shadow: var(--shadow-sm);
  transition: var(--transition, all 0.2s ease);

  &:hover {
    box-shadow: var(--shadow-md);
    transform: translateY(-2px);
  }
}

.role-head {
  display: flex;
  align-items: flex-start;
  gap: 12px;
}

.role-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  flex: none;
  width: 44px;
  height: 44px;
  border-radius: 12px;
  color: #667eea;
  background: linear-gradient(135deg, #eef1ff, #f6efff);
}

.role-title {
  flex: 1;
  min-width: 0;

  h3 {
    margin: 0 0 2px;
    font-size: 16px;
  }

  code {
    color: var(--text-secondary);
    font-size: 12px;
  }
}

.role-desc {
  margin: 0;
  min-height: 40px;
  color: var(--text-secondary);
  font-size: 13px;
  line-height: 1.6;
}

.role-meta {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  padding: 8px 12px;
  border-radius: 8px;
  background: #f7f8fb;
  color: var(--text-secondary);
  font-size: 13px;

  strong {
    color: var(--text-primary);
    font-size: 18px;
  }
}

.perm-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  min-height: 26px;
}

.role-footer {
  display: flex;
  gap: 8px;
  margin-top: auto;
  padding-top: 8px;
  border-top: 1px solid #f0f1f5;
}

.perm-dialog {
  max-height: 58vh;
  overflow-y: auto;
  padding-right: 6px;
}

.perm-group {
  padding: 14px 16px;
  border-radius: 10px;
  background: #f8f9fc;

  & + & {
    margin-top: 12px;
  }
}

.perm-group-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
  padding-bottom: 8px;
  border-bottom: 1px solid #eceef4;

  code {
    color: var(--text-secondary);
    font-size: 12px;
  }
}

.perm-leaves {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px 18px;

  :deep(.el-checkbox) {
    margin-right: 0;
    height: auto;
    align-items: flex-start;
    white-space: normal;
  }

  :deep(.el-checkbox__label) {
    white-space: normal;
    line-height: 1.5;
  }

  code {
    margin-left: 4px;
    color: #b1b6c3;
    font-size: 11px;
  }
}

@media (max-width: 1200px) {
  .roles-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 720px) {
  .roles-grid {
    grid-template-columns: 1fr;
  }

  .perm-leaves {
    grid-template-columns: 1fr;
  }
}
</style>
