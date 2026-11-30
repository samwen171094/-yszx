<script setup lang="ts">
import { onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Download, Refresh, Search } from '@element-plus/icons-vue'
import PageContainer from '@/components/PageContainer.vue'
import {
  batchDeleteStudents,
  batchStudentStatus,
  deleteStudent,
  exportStudents,
  fetchStudentDetail,
  fetchStudentInterviews,
  fetchStudents,
  updateStudentStatus
} from '@/api/students'
import type { PageResult } from '@/types/api'
import type { StudentDetail, StudentInterviewRecord, StudentListItem } from '@/types/student'

const loading = ref(false)
const rows = ref<StudentListItem[]>([])
const total = ref(0)
const selectedRows = ref<StudentListItem[]>([])
const exporting = ref(false)

const query = reactive({
  keyword: '',
  status: undefined as number | undefined,
  page: 1,
  pageSize: 10
})

// ---------- 详情弹窗 ----------
const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<StudentDetail | null>(null)
const interviewRows = ref<StudentInterviewRecord[]>([])
const interviewTotal = ref(0)
const interviewPage = ref(1)
const interviewPageSize = ref(5)
const interviewLoading = ref(false)

let searchTimer: ReturnType<typeof setTimeout> | undefined

function statusText(status: number) {
  return status === 1 ? '已启用' : '已禁用'
}

function statusTagType(status: number) {
  return status === 1 ? 'success' : 'danger'
}

function genderText(gender: number) {
  return { 0: '保密', 1: '男', 2: '女' }[gender] ?? '保密'
}

function difficultyText(difficulty: number) {
  return { 1: '简单', 2: '中等', 3: '困难' }[difficulty] ?? '未知'
}

/** UTC 存储 → Asia/Shanghai 展示（03 §3.5）。 */
function formatTime(value: string | null) {
  if (!value) {
    return '-'
  }
  const shifted = new Date(`${value.replace(' ', 'T')}Z`).getTime() + 8 * 3600 * 1000
  return new Date(shifted).toISOString().slice(0, 19).replace('T', ' ')
}

function scoreText(score: number | null) {
  return score == null ? '-' : score.toFixed(1)
}

// ---------- 列表 ----------
async function loadStudents() {
  loading.value = true
  try {
    const result = await fetchStudents({
      keyword: query.keyword.trim() || undefined,
      status: query.status,
      page: query.page,
      pageSize: query.pageSize
    })
    rows.value = result.list
    total.value = result.total
    selectedRows.value = []
  } catch {
    // 错误提示由请求拦截器统一展示
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  query.page = 1
  loadStudents()
}

function handleKeywordInput() {
  if (searchTimer) {
    clearTimeout(searchTimer)
  }
  searchTimer = setTimeout(handleSearch, 300)
}

function handleReset() {
  query.keyword = ''
  query.status = undefined
  query.page = 1
  loadStudents()
}

function handleSizeChange() {
  query.page = 1
  loadStudents()
}

function handleSelectionChange(selection: StudentListItem[]) {
  selectedRows.value = selection
}

// ---------- 状态与删除 ----------
async function handleToggleStatus(row: StudentListItem) {
  const enabling = row.status !== 1
  try {
    await ElMessageBox.confirm(
      enabling ? `确定启用学员「${row.nickname}」吗？` : `确定禁用学员「${row.nickname}」吗？禁用后该学员不可登录。`,
      enabling ? '启用学员' : '禁用学员',
      { type: 'warning', confirmButtonText: '确定', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  try {
    await updateStudentStatus(row.id, enabling ? 1 : 0)
    ElMessage.success(enabling ? '学员已启用' : '学员已禁用')
    await loadStudents()
  } catch {
    // 错误提示由请求拦截器统一展示
  }
}

async function handleDelete(row: StudentListItem) {
  try {
    await ElMessageBox.confirm(
      `确定要删除学员「${row.nickname}」吗？删除后不可恢复（练习/面试记录保留）。`,
      '删除学员',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  try {
    await deleteStudent(row.id)
    ElMessage.success('学员已删除')
    detailVisible.value = false
    await loadStudents()
  } catch {
    // 错误提示由请求拦截器统一展示
  }
}

async function handleBatchStatus(status: 0 | 1) {
  const ids = selectedRows.value.map((row) => row.id)
  if (!ids.length) {
    return
  }
  try {
    await ElMessageBox.confirm(
      status === 1 ? `确定批量启用选中的 ${ids.length} 个学员吗？` : `确定批量禁用选中的 ${ids.length} 个学员吗？`,
      '批量操作',
      { type: 'warning', confirmButtonText: '确定', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  try {
    await batchStudentStatus(ids, status)
    ElMessage.success('批量操作成功')
    await loadStudents()
  } catch {
    // 错误提示由请求拦截器统一展示
  }
}

async function handleBatchDelete() {
  const ids = selectedRows.value.map((row) => row.id)
  if (!ids.length) {
    return
  }
  try {
    await ElMessageBox.confirm(
      `确定批量删除选中的 ${ids.length} 个学员吗？删除后不可恢复（练习/面试记录保留）。`,
      '批量删除',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  try {
    await batchDeleteStudents(ids)
    ElMessage.success('批量删除成功')
    await loadStudents()
  } catch {
    // 错误提示由请求拦截器统一展示
  }
}

// ---------- 详情与面试记录 ----------
async function loadInterviews() {
  if (!detail.value) {
    return
  }
  interviewLoading.value = true
  try {
    const result: PageResult<StudentInterviewRecord> = await fetchStudentInterviews(
      detail.value.id,
      interviewPage.value,
      interviewPageSize.value
    )
    interviewRows.value = result.list
    interviewTotal.value = result.total
  } catch {
    // 错误提示由请求拦截器统一展示
  } finally {
    interviewLoading.value = false
  }
}

async function openDetail(row: StudentListItem) {
  detailLoading.value = true
  detailVisible.value = true
  interviewPage.value = 1
  interviewRows.value = []
  interviewTotal.value = 0
  try {
    detail.value = await fetchStudentDetail(row.id)
    await loadInterviews()
  } catch {
    detailVisible.value = false
  } finally {
    detailLoading.value = false
  }
}

function handleInterviewPageChange() {
  loadInterviews()
}

// ---------- 导出 ----------
async function handleExport() {
  exporting.value = true
  try {
    await exportStudents({
      keyword: query.keyword.trim() || undefined,
      status: query.status
    })
    ElMessage.success('导出已开始')
  } catch {
    // 错误提示由请求拦截器统一展示
  } finally {
    exporting.value = false
  }
}

onMounted(loadStudents)

onBeforeUnmount(() => {
  if (searchTimer) {
    clearTimeout(searchTimer)
  }
})
</script>

<template>
  <PageContainer title="学员管理" description="查看学员信息、学习数据与账号状态">
    <template #actions>
      <el-button :icon="Download" :loading="exporting" v-permission="'student:view'" @click="handleExport">
        导出
      </el-button>
    </template>

    <div class="filter-bar">
      <el-input
        v-model="query.keyword"
        class="filter-input"
        placeholder="搜索昵称 / 手机号..."
        clearable
        @input="handleKeywordInput"
        @keyup.enter="handleSearch"
        @clear="handleSearch"
      >
        <template #prefix><el-icon><Search /></el-icon></template>
      </el-input>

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

    <div v-if="selectedRows.length" class="batch-bar">
      <span class="batch-count">已选 {{ selectedRows.length }} 项</span>
      <el-button size="small" v-permission="'student:edit'" @click="handleBatchStatus(1)">批量启用</el-button>
      <el-button size="small" v-permission="'student:edit'" @click="handleBatchStatus(0)">批量禁用</el-button>
      <el-button size="small" type="danger" v-permission="'student:delete'" @click="handleBatchDelete">
        批量删除
      </el-button>
    </div>

    <el-table
      v-loading="loading"
      :data="rows"
      empty-text="没有找到匹配的学员"
      @selection-change="handleSelectionChange"
    >
      <el-table-column type="selection" width="46" />

      <el-table-column label="学员" min-width="160">
        <template #default="{ row }">
          <div class="student-cell">
            <img v-if="row.avatar" :src="row.avatar" class="avatar" alt="头像" />
            <div v-else class="avatar avatar-fallback">{{ row.nickname.slice(0, 1) }}</div>
            <span class="nickname">{{ row.nickname }}</span>
          </div>
        </template>
      </el-table-column>

      <el-table-column prop="mobile" label="手机号" width="130" />

      <el-table-column label="注册时间" width="170">
        <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
      </el-table-column>

      <el-table-column prop="studyDays" label="学习天数" width="90" align="center" />

      <el-table-column label="刷题·面试" width="130" align="center">
        <template #default="{ row }">{{ row.practiceCount }} 题 / {{ row.interviewCount }} 次</template>
      </el-table-column>

      <el-table-column label="状态" width="96" align="center">
        <template #default="{ row }">
          <el-tag :type="statusTagType(row.status)" size="small">{{ statusText(row.status) }}</el-tag>
        </template>
      </el-table-column>

      <el-table-column label="操作" width="200" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" v-permission="'student:view'" @click="openDetail(row)">
            查看详情
          </el-button>
          <el-button
            :link="true"
            :type="row.status === 1 ? 'warning' : 'success'"
            v-permission="'student:edit'"
            @click="handleToggleStatus(row)"
          >
            {{ row.status === 1 ? '禁用' : '启用' }}
          </el-button>
          <el-button link type="danger" v-permission="'student:delete'" @click="handleDelete(row)">
            删除
          </el-button>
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
        @current-change="loadStudents"
        @size-change="handleSizeChange"
      />
    </div>

    <!-- 详情 -->
    <el-dialog v-model="detailVisible" title="学员详情" width="820px" destroy-on-close>
      <div v-loading="detailLoading">
        <template v-if="detail">
          <div class="profile-row">
            <img v-if="detail.avatar" :src="detail.avatar" class="avatar-lg" alt="头像" />
            <div v-else class="avatar-lg avatar-fallback">{{ detail.nickname.slice(0, 1) }}</div>
            <el-descriptions :column="2" border class="profile-desc">
              <el-descriptions-item label="昵称">{{ detail.nickname }}</el-descriptions-item>
              <el-descriptions-item label="状态">
                <el-tag :type="statusTagType(detail.status)" size="small">{{ statusText(detail.status) }}</el-tag>
              </el-descriptions-item>
              <el-descriptions-item label="手机号">{{ detail.mobile }}</el-descriptions-item>
              <el-descriptions-item label="邮箱">{{ detail.email || '-' }}</el-descriptions-item>
              <el-descriptions-item label="性别">{{ genderText(detail.gender) }}</el-descriptions-item>
              <el-descriptions-item label="注册时间">{{ formatTime(detail.createdAt) }}</el-descriptions-item>
              <el-descriptions-item label="最后登录">{{ formatTime(detail.lastLoginAt) }}</el-descriptions-item>
            </el-descriptions>
          </div>

          <div class="detail-section">
            <div class="section-title">学习统计</div>
            <div class="study-stats">
              <div class="study-stat">
                <div class="study-value">{{ detail.studyDays }}</div>
                <div class="study-label">学习天数</div>
              </div>
              <div class="study-stat">
                <div class="study-value">{{ detail.courseCount }}</div>
                <div class="study-label">已学课程</div>
              </div>
              <div class="study-stat">
                <div class="study-value">{{ detail.practiceCount }}</div>
                <div class="study-label">刷题总数</div>
              </div>
              <div class="study-stat">
                <div class="study-value">{{ detail.accuracyRate }}%</div>
                <div class="study-label">正确率</div>
              </div>
            </div>
          </div>

          <div class="detail-section">
            <div class="section-title">面试记录（累计 {{ detail.interviewCount }} 次）</div>
            <el-table v-loading="interviewLoading" :data="interviewRows" height="240" empty-text="暂无面试记录">
              <el-table-column label="面试时间" width="170">
                <template #default="{ row }">{{ formatTime(row.completedAt) }}</template>
              </el-table-column>
              <el-table-column prop="subjectName" label="学科" min-width="150" show-overflow-tooltip />
              <el-table-column label="难度" width="80" align="center">
                <template #default="{ row }">{{ difficultyText(row.difficulty) }}</template>
              </el-table-column>
              <el-table-column prop="questionCount" label="题数" width="70" align="center" />
              <el-table-column label="综合评分" width="90" align="center">
                <template #default="{ row }">{{ scoreText(row.overallScore) }}</template>
              </el-table-column>
            </el-table>
            <div class="interview-pagination">
              <el-pagination
                v-model:current-page="interviewPage"
                :page-size="interviewPageSize"
                :total="interviewTotal"
                layout="total, prev, pager, next"
                small
                @current-change="handleInterviewPageChange"
              />
            </div>
          </div>
        </template>
      </div>

      <template #footer>
        <template v-if="detail">
          <el-button
            :type="detail.status === 1 ? 'warning' : 'success'"
            v-permission="'student:edit'"
            @click="handleToggleStatus(detail)"
          >
            {{ detail.status === 1 ? '禁用' : '启用' }}
          </el-button>
          <el-button type="danger" v-permission="'student:delete'" @click="handleDelete(detail)">
            删除
          </el-button>
        </template>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>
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
  width: 240px;
}

.filter-select {
  width: 140px;
}

.batch-bar {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 12px;
  padding: 10px 14px;
  border-radius: var(--radius-md);
  background: #ecf5ff;
  border: 1px solid #d9ecff;
}

.batch-count {
  color: var(--primary-color);
  font-weight: 600;
  font-size: 13px;
}

.student-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}

.avatar {
  width: 34px;
  height: 34px;
  border-radius: 50%;
  object-fit: cover;
  flex: none;
}

.avatar-lg {
  width: 64px;
  height: 64px;
  border-radius: 50%;
  object-fit: cover;
  flex: none;
  font-size: 24px;
}

.avatar-fallback {
  display: flex;
  align-items: center;
  justify-content: center;
  background: #ecf5ff;
  color: var(--primary-color);
  font-weight: 600;
}

.nickname {
  font-weight: 500;
}

.pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.profile-row {
  display: flex;
  align-items: flex-start;
  gap: 16px;
}

.profile-desc {
  flex: 1;
}

.detail-section {
  margin-top: 18px;
}

.section-title {
  margin-bottom: 10px;
  font-weight: 600;
  font-size: 14px;
}

.study-stats {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.study-stat {
  padding: 14px;
  border-radius: var(--radius-md);
  background: #f7f8fa;
  text-align: center;
}

.study-value {
  font-size: 22px;
  font-weight: 700;
}

.study-label {
  margin-top: 2px;
  color: var(--text-secondary);
  font-size: 12px;
}

.interview-pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 10px;
}
</style>
