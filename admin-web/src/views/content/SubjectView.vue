<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { ArrowDownBold, ArrowUpBold, Delete, Edit, Plus } from '@element-plus/icons-vue'
import PageContainer from '@/components/PageContainer.vue'
import { usePermissionStore } from '@/store/permission'
import {
  createStage,
  createSubject,
  deleteStage,
  deleteSubject,
  fetchSubjectStats,
  fetchSubjects,
  sortStage,
  sortSubject,
  updateStage,
  updateStageStatus,
  updateSubject
} from '@/api/subjects'
import type { StageItem, SubjectItem, SubjectStats } from '@/types/content'

const THEME_COLORS = ['#667eea', '#43e97b', '#fa709a', '#fee140', '#4facfe', '#f093fb', '#a18cd1', '#f5576c']

const permissionStore = usePermissionStore()
const canEditStage = computed(() => permissionStore.hasPermission('subject:edit'))

const loading = ref(false)
const subjects = ref<SubjectItem[]>([])
const stats = ref<SubjectStats>({
  totalSubjects: 0,
  subjectsWithStages: 0,
  totalStages: 0,
  totalQuestions: 0
})

const statCards = computed(() => [
  { label: '总学科数', value: stats.value.totalSubjects, icon: '🎓', tone: 'blue' },
  { label: '有阶段的学科', value: stats.value.subjectsWithStages, icon: '📂', tone: 'green' },
  { label: '阶段总数', value: stats.value.totalStages, icon: '📁', tone: 'orange' },
  { label: '题目总数', value: stats.value.totalQuestions, icon: '📝', tone: 'purple' }
])

const subjectDialogVisible = ref(false)
const subjectMode = ref<'create' | 'edit'>('create')
const editingSubject = ref<SubjectItem | null>(null)
const subjectFormRef = ref<FormInstance>()
const subjectSaving = ref(false)
const subjectForm = reactive({
  name: '',
  icon: '',
  description: '',
  themeColor: THEME_COLORS[0],
  sortOrder: 1
})

const stageDialogVisible = ref(false)
const stageMode = ref<'create' | 'edit'>('create')
const stageSubject = ref<SubjectItem | null>(null)
const editingStage = ref<StageItem | null>(null)
const stageFormRef = ref<FormInstance>()
const stageSaving = ref(false)
const stageForm = reactive({
  name: '',
  icon: '',
  sortOrder: 1
})

const subjectDialogTitle = computed(() =>
  subjectMode.value === 'create' ? '新增学科' : '编辑学科'
)
const stageDialogTitle = computed(() => {
  const prefix = stageMode.value === 'create' ? '添加阶段' : '编辑阶段'
  return stageSubject.value ? `${prefix} - ${stageSubject.value.name}` : prefix
})

const subjectRules: FormRules = {
  name: [
    { required: true, message: '请输入学科名称', trigger: 'blur' },
    { max: 50, message: '学科名称不能超过 50 位', trigger: 'blur' }
  ],
  icon: [
    { required: true, message: '请输入学科图标', trigger: 'blur' },
    { max: 50, message: '学科图标不能超过 50 位', trigger: 'blur' }
  ],
  description: [
    { required: true, message: '请输入学科描述', trigger: 'blur' },
    { max: 255, message: '学科描述不能超过 255 位', trigger: 'blur' }
  ],
  themeColor: [{ required: true, message: '请选择主题颜色', trigger: 'change' }],
  sortOrder: [{ required: true, message: '请输入排序号', trigger: 'blur' }]
}

const stageRules: FormRules = {
  name: [
    { required: true, message: '请输入阶段名称', trigger: 'blur' },
    { max: 50, message: '阶段名称不能超过 50 位', trigger: 'blur' }
  ],
  sortOrder: [{ required: true, message: '请输入排序号', trigger: 'blur' }]
}

async function loadData() {
  loading.value = true
  try {
    const [statsResult, subjectList] = await Promise.all([fetchSubjectStats(), fetchSubjects()])
    stats.value = statsResult
    subjects.value = subjectList
  } finally {
    loading.value = false
  }
}

function openCreateSubject() {
  subjectMode.value = 'create'
  editingSubject.value = null
  subjectForm.name = ''
  subjectForm.icon = ''
  subjectForm.description = ''
  subjectForm.themeColor = THEME_COLORS[0]
  subjectForm.sortOrder = subjects.value.length + 1
  subjectDialogVisible.value = true
}

function openEditSubject(subject: SubjectItem) {
  subjectMode.value = 'edit'
  editingSubject.value = subject
  subjectForm.name = subject.name
  subjectForm.icon = subject.icon
  subjectForm.description = subject.description
  subjectForm.themeColor = subject.themeColor
  subjectForm.sortOrder = subject.sortOrder
  subjectDialogVisible.value = true
}

async function submitSubject() {
  const valid = await subjectFormRef.value?.validate().catch(() => false)
  if (!valid) {
    return
  }
  subjectSaving.value = true
  try {
    const payload = {
      name: subjectForm.name.trim(),
      icon: subjectForm.icon.trim(),
      description: subjectForm.description.trim(),
      themeColor: subjectForm.themeColor,
      sortOrder: subjectForm.sortOrder
    }
    if (subjectMode.value === 'create') {
      await createSubject(payload)
      ElMessage.success('学科创建成功')
    } else if (editingSubject.value) {
      await updateSubject(editingSubject.value.id, payload)
      ElMessage.success('学科已更新')
    }
    subjectDialogVisible.value = false
    await loadData()
  } catch {
    // 错误提示由请求拦截器统一展示
  } finally {
    subjectSaving.value = false
  }
}

function openCreateStage(subject: SubjectItem) {
  stageMode.value = 'create'
  stageSubject.value = subject
  editingStage.value = null
  stageForm.name = ''
  stageForm.icon = ''
  stageForm.sortOrder = subject.stages.length + 1
  stageDialogVisible.value = true
}

function openEditStage(subject: SubjectItem, stage: StageItem) {
  stageMode.value = 'edit'
  stageSubject.value = subject
  editingStage.value = stage
  stageForm.name = stage.name
  stageForm.icon = stage.icon ?? ''
  stageForm.sortOrder = stage.sortOrder
  stageDialogVisible.value = true
}

async function submitStage() {
  const valid = await stageFormRef.value?.validate().catch(() => false)
  if (!valid || !stageSubject.value) {
    return
  }
  stageSaving.value = true
  try {
    const payload = {
      name: stageForm.name.trim(),
      icon: stageForm.icon.trim() || null,
      sortOrder: stageForm.sortOrder
    }
    if (stageMode.value === 'create') {
      await createStage(stageSubject.value.id, payload)
      ElMessage.success('阶段创建成功')
    } else if (editingStage.value) {
      await updateStage(stageSubject.value.id, editingStage.value.id, payload)
      ElMessage.success('阶段已更新')
    }
    stageDialogVisible.value = false
    await loadData()
  } catch {
    // 错误提示由请求拦截器统一展示
  } finally {
    stageSaving.value = false
  }
}

async function moveSubject(subject: SubjectItem, index: number, move: 'up' | 'down') {
  if ((move === 'up' && index === 0) || (move === 'down' && index === subjects.value.length - 1)) {
    return
  }
  try {
    await sortSubject({ id: subject.id, move })
    await loadData()
  } catch {
    // 错误提示由请求拦截器统一展示
  }
}

async function moveStage(
  subject: SubjectItem,
  stage: StageItem,
  index: number,
  move: 'up' | 'down'
) {
  if ((move === 'up' && index === 0) || (move === 'down' && index === subject.stages.length - 1)) {
    return
  }
  try {
    await sortStage(subject.id, { id: stage.id, move })
    await loadData()
  } catch {
    // 错误提示由请求拦截器统一展示
  }
}

function onStageStatusChange(
  subject: SubjectItem,
  stage: StageItem,
  value: string | number | boolean
) {
  void toggleStageStatus(subject, stage, value)
}

async function toggleStageStatus(subject: SubjectItem, stage: StageItem, value: unknown) {
  const status = Number(value)
  try {
    await updateStageStatus(subject.id, stage.id, status)
    ElMessage.success(status === 1 ? '阶段已启用' : '阶段已禁用')
    await loadData()
  } catch {
    await loadData()
  }
}

async function handleDeleteSubject(subject: SubjectItem) {
  const associations: string[] = []
  if (subject.stages.length > 0) {
    associations.push(`${subject.stages.length} 个阶段`)
  }
  if (subject.questionCount > 0) {
    associations.push(`${subject.questionCount} 道题目`)
  }
  if (subject.courseCount > 0) {
    associations.push(`${subject.courseCount} 门课程`)
  }
  if (subject.routeCount > 0) {
    associations.push(`${subject.routeCount} 条路线`)
  }

  if (associations.length > 0) {
    await ElMessageBox.alert(
      `该学科仍关联 ${associations.join('、')}，请先处理关联内容后再删除。`,
      '无法删除',
      { type: 'warning', confirmButtonText: '知道了' }
    ).catch(() => undefined)
    return
  }

  try {
    await ElMessageBox.confirm(`确定要删除学科「${subject.name}」吗？此操作不可撤销。`, '删除学科', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  try {
    await deleteSubject(subject.id)
    ElMessage.success('学科已删除')
    await loadData()
  } catch {
    // 错误提示由请求拦截器统一展示
  }
}

async function handleDeleteStage(subject: SubjectItem, stage: StageItem) {
  if (stage.questionCount > 0) {
    await ElMessageBox.alert(
      `阶段「${stage.name}」下有 ${stage.questionCount} 道题目，请先处理题目后再删除。`,
      '无法删除',
      { type: 'warning', confirmButtonText: '知道了' }
    ).catch(() => undefined)
    return
  }
  try {
    await ElMessageBox.confirm(`确定要删除阶段「${stage.name}」吗？此操作不可撤销。`, '删除阶段', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  try {
    await deleteStage(subject.id, stage.id)
    ElMessage.success('阶段已删除')
    await loadData()
  } catch {
    // 错误提示由请求拦截器统一展示
  }
}

function hexToRgba(hex: string, alpha: number) {
  const match = /^#([0-9a-fA-F]{6})$/.exec(hex)
  if (!match) {
    return `rgba(102, 126, 234, ${alpha})`
  }
  const value = match[1]
  const r = parseInt(value.slice(0, 2), 16)
  const g = parseInt(value.slice(2, 4), 16)
  const b = parseInt(value.slice(4, 6), 16)
  return `rgba(${r}, ${g}, ${b}, ${alpha})`
}

onMounted(loadData)
</script>

<template>
  <PageContainer title="学科管理" description="维护学科、阶段与内容归属">
    <template #actions>
      <el-button type="primary" :icon="Plus" v-permission="'subject:add'" @click="openCreateSubject">
        新增学科
      </el-button>
    </template>

    <div class="stat-grid">
      <div v-for="card in statCards" :key="card.label" class="stat-card">
        <div class="stat-icon" :class="card.tone">{{ card.icon }}</div>
        <div class="stat-info">
          <div class="stat-value">{{ card.value }}</div>
          <div class="stat-label">{{ card.label }}</div>
        </div>
      </div>
    </div>

    <div v-loading="loading" class="subjects-grid">
      <article
        v-for="(subject, index) in subjects"
        :key="subject.id"
        class="subject-card"
        :style="{ borderTopColor: subject.themeColor }"
      >
        <div class="subject-head">
          <div
            class="subject-icon"
            :style="{ background: hexToRgba(subject.themeColor, 0.14) }"
          >
            {{ subject.icon }}
          </div>
          <div class="subject-title">
            <h3>
              {{ subject.name }}
              <span class="sort-badge">第{{ index + 1 }}位</span>
            </h3>
            <p>{{ subject.description }}</p>
          </div>
          <div class="subject-actions">
            <el-button
              link
              title="上移"
              :icon="ArrowUpBold"
              :disabled="index === 0"
              v-permission="'subject:edit'"
              @click="moveSubject(subject, index, 'up')"
            />
            <el-button
              link
              title="下移"
              :icon="ArrowDownBold"
              :disabled="index === subjects.length - 1"
              v-permission="'subject:edit'"
              @click="moveSubject(subject, index, 'down')"
            />
            <el-button
              link
              title="编辑学科"
              :icon="Edit"
              v-permission="'subject:edit'"
              @click="openEditSubject(subject)"
            />
            <el-button
              link
              type="danger"
              title="删除学科"
              :icon="Delete"
              v-permission="'subject:delete'"
              @click="handleDeleteSubject(subject)"
            />
          </div>
        </div>

        <div class="subject-stats">
          <span>🎬 课程 <strong>{{ subject.courseCount }}</strong></span>
          <span>🗺️ 路线 <strong>{{ subject.routeCount }}</strong></span>
          <span>📝 题目 <strong>{{ subject.questionCount }}</strong></span>
        </div>

        <div class="stage-section">
          <div class="stage-title">
            <span>阶段</span>
            <span class="stage-count-badge">{{ subject.stages.length }}</span>
          </div>

          <div v-if="subject.stages.length === 0" class="stage-empty">
            暂无阶段，点击下方按钮添加
          </div>

          <div v-else class="stage-list">
            <div v-for="(stage, stageIndex) in subject.stages" :key="stage.id" class="stage-item">
              <span class="stage-icon">{{ stage.icon || '📁' }}</span>
              <div class="stage-info">
                <div class="stage-name">
                  {{ stage.name }}
                  <span class="stage-sort">{{ stage.sortOrder }}</span>
                </div>
                <div class="stage-question-count">{{ stage.questionCount }} 道题目</div>
              </div>
              <div class="stage-actions">
                <el-button
                  link
                  title="上移"
                  :icon="ArrowUpBold"
                  :disabled="stageIndex === 0"
                  v-permission="'subject:edit'"
                  @click="moveStage(subject, stage, stageIndex, 'up')"
                />
                <el-button
                  link
                  title="下移"
                  :icon="ArrowDownBold"
                  :disabled="stageIndex === subject.stages.length - 1"
                  v-permission="'subject:edit'"
                  @click="moveStage(subject, stage, stageIndex, 'down')"
                />
                <el-switch
                  v-if="canEditStage"
                  :model-value="stage.status"
                  :active-value="1"
                  :inactive-value="0"
                  size="small"
                  @change="onStageStatusChange(subject, stage, $event)"
                />
                <el-tag v-else size="small" :type="stage.status === 1 ? 'success' : 'info'">
                  {{ stage.status === 1 ? '启用' : '停用' }}
                </el-tag>
                <el-button
                  link
                  title="编辑阶段"
                  :icon="Edit"
                  v-permission="'subject:edit'"
                  @click="openEditStage(subject, stage)"
                />
                <el-button
                  link
                  type="danger"
                  title="删除阶段"
                  :icon="Delete"
                  v-permission="'subject:delete'"
                  @click="handleDeleteStage(subject, stage)"
                />
              </div>
            </div>
          </div>

          <el-button
            class="add-stage-btn"
            :icon="Plus"
            v-permission="'subject:add'"
            @click="openCreateStage(subject)"
          >
            添加阶段
          </el-button>
        </div>
      </article>

      <button type="button" class="add-subject-card" v-permission="'subject:add'" @click="openCreateSubject">
        <span class="plus-icon">＋</span>
        <span class="add-label">新增学科</span>
        <span class="add-hint">点击创建新学科</span>
      </button>
    </div>

    <el-dialog v-model="subjectDialogVisible" :title="subjectDialogTitle" width="580px" destroy-on-close>
      <el-form ref="subjectFormRef" :model="subjectForm" :rules="subjectRules" label-width="90px">
        <el-form-item label="学科名称" prop="name">
          <el-input v-model="subjectForm.name" maxlength="50" placeholder="请输入学科名称" />
        </el-form-item>
        <el-form-item label="学科图标" prop="icon">
          <el-input v-model="subjectForm.icon" maxlength="50" placeholder="例如：☕、🌐、🐍">
            <template #prepend>
              <span class="emoji-preview">{{ subjectForm.icon || '🎓' }}</span>
            </template>
          </el-input>
          <div class="field-hint">填写一个 Emoji 作为学科图标</div>
        </el-form-item>
        <el-form-item label="学科描述" prop="description">
          <el-input
            v-model="subjectForm.description"
            type="textarea"
            :rows="3"
            maxlength="255"
            show-word-limit
            placeholder="请输入学科描述"
          />
        </el-form-item>
        <el-form-item label="排序号" prop="sortOrder">
          <el-input-number v-model="subjectForm.sortOrder" :min="0" :max="9999" />
          <span class="field-hint-inline">数字越小排序越靠前</span>
        </el-form-item>
        <el-form-item label="主题颜色" prop="themeColor">
          <div class="color-palette">
            <button
              v-for="color in THEME_COLORS"
              :key="color"
              type="button"
              class="color-option"
              :class="{ selected: subjectForm.themeColor === color }"
              :style="{ background: color }"
              @click="subjectForm.themeColor = color"
            ></button>
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="subjectDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="subjectSaving" @click="submitSubject">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="stageDialogVisible" :title="stageDialogTitle" width="500px" destroy-on-close>
      <el-form ref="stageFormRef" :model="stageForm" :rules="stageRules" label-width="90px">
        <el-form-item label="阶段名称" prop="name">
          <el-input v-model="stageForm.name" maxlength="50" placeholder="请输入阶段名称" />
        </el-form-item>
        <el-form-item label="阶段图标">
          <el-input v-model="stageForm.icon" maxlength="50" placeholder="留空默认 📁" />
        </el-form-item>
        <el-form-item label="排序号" prop="sortOrder">
          <el-input-number v-model="stageForm.sortOrder" :min="0" :max="9999" />
          <span class="field-hint-inline">数字越小排序越靠前</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="stageDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="stageSaving" @click="submitStage">保存</el-button>
      </template>
    </el-dialog>
  </PageContainer>
</template>

<style scoped lang="scss">
.stat-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
  margin-bottom: 20px;
}

.stat-card {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 18px 20px;
  border-radius: var(--radius-lg);
  background: #fff;
  border: 1px solid var(--border-light);
  box-shadow: var(--shadow-sm);
}

.stat-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  flex: none;
  width: 46px;
  height: 46px;
  border-radius: 14px;
  font-size: 22px;

  &.blue {
    background: #ecf5ff;
  }

  &.green {
    background: #f0f9eb;
  }

  &.orange {
    background: #fdf6ec;
  }

  &.purple {
    background: #f2efff;
  }
}

.stat-value {
  font-size: 26px;
  font-weight: 700;
  line-height: 1.2;
}

.stat-label {
  color: var(--text-secondary);
  font-size: 13px;
}

.subjects-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 18px;
  min-height: 200px;
}

.subject-card {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 20px;
  border-radius: var(--radius-lg);
  background: #fff;
  border: 1px solid var(--border-light);
  border-top: 3px solid transparent;
  box-shadow: var(--shadow-sm);
}

.subject-head {
  display: flex;
  align-items: flex-start;
  gap: 14px;
}

.subject-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  flex: none;
  width: 50px;
  height: 50px;
  border-radius: 14px;
  font-size: 26px;
}

.subject-title {
  flex: 1;
  min-width: 0;

  h3 {
    display: flex;
    align-items: center;
    gap: 8px;
    margin: 0 0 4px;
    font-size: 17px;
  }

  p {
    margin: 0;
    color: var(--text-secondary);
    font-size: 13px;
    line-height: 1.6;
  }
}

.sort-badge,
.stage-sort {
  padding: 1px 7px;
  border-radius: 999px;
  background: #f2f3f7;
  color: var(--text-secondary);
  font-size: 11px;
  font-weight: 400;
  white-space: nowrap;
}

.subject-actions,
.stage-actions {
  display: flex;
  align-items: center;
  gap: 2px;
  flex: none;
}

.subject-stats {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;

  span {
    padding: 6px 10px;
    border-radius: 8px;
    background: #f7f8fb;
    color: var(--text-secondary);
    font-size: 12px;
  }

  strong {
    margin-left: 2px;
    color: var(--text-primary);
    font-size: 14px;
  }
}

.stage-section {
  padding-top: 4px;
}

.stage-title {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 10px;
  font-size: 13px;
  font-weight: 600;
}

.stage-count-badge {
  padding: 0 7px;
  border-radius: 999px;
  background: #eef1ff;
  color: #667eea;
  font-size: 11px;
}

.stage-empty {
  padding: 14px;
  border-radius: 8px;
  background: #f8f9fc;
  color: var(--text-secondary);
  font-size: 12px;
  text-align: center;
}

.stage-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.stage-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 9px 12px;
  border-radius: 8px;
  background: #f8f9fc;
}

.stage-icon {
  flex: none;
  width: 24px;
  text-align: center;
  font-size: 16px;
}

.stage-info {
  flex: 1;
  min-width: 0;
}

.stage-name {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  font-weight: 600;
}

.stage-question-count {
  margin-top: 2px;
  color: var(--text-secondary);
  font-size: 11px;
}

.add-stage-btn {
  width: 100%;
  margin-top: 10px;
  border-style: dashed;
}

.add-subject-card {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  min-height: 200px;
  border: 1px dashed #d7dbe8;
  border-radius: var(--radius-lg);
  background: #fbfcff;
  color: var(--text-secondary);
  cursor: pointer;
  transition: all 0.2s ease;

  &:hover {
    border-color: #667eea;
    color: #667eea;
    background: #f5f7ff;
  }

  .plus-icon {
    font-size: 34px;
    line-height: 1;
  }

  .add-label {
    font-size: 15px;
    font-weight: 600;
  }

  .add-hint {
    font-size: 12px;
  }
}

.emoji-preview {
  font-size: 16px;
}

.field-hint {
  margin-top: 4px;
  color: var(--text-secondary);
  font-size: 12px;
}

.field-hint-inline {
  margin-left: 10px;
  color: var(--text-secondary);
  font-size: 12px;
}

.color-palette {
  display: flex;
  align-items: center;
  gap: 10px;
}

.color-option {
  width: 26px;
  height: 26px;
  border: 2px solid transparent;
  border-radius: 50%;
  cursor: pointer;
  outline: none;
  box-shadow: 0 0 0 1px rgba(0, 0, 0, 0.06);

  &.selected {
    border-color: #fff;
    box-shadow: 0 0 0 2px #303133;
  }
}

@media (max-width: 1100px) {
  .stat-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .subjects-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 640px) {
  .stat-grid {
    grid-template-columns: 1fr;
  }

  .subject-head {
    flex-wrap: wrap;
  }
}
</style>
