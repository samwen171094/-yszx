<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, Download, Refresh, Search } from '@element-plus/icons-vue'
import PageContainer from '@/components/PageContainer.vue'
import { clearLogs, exportLogs, fetchLogDetail, fetchLogs } from '@/api/logs'
import type { LogQueryParams, OperationLogItem } from '@/types/system'
import { formatDateTime } from '@/utils/format'

const loading = ref(false)
const rows = ref<OperationLogItem[]>([])
const total = ref(0)

const query = reactive({
  keyword: '',
  operationType: '',
  dateRange: [] as string[],
  page: 1,
  pageSize: 10
})

const operationOptions = [
  { label: '全部操作', value: '' },
  { label: '登录', value: '登录' },
  { label: '新增/创建/上传', value: '新增|创建|上传' },
  { label: '修改/编辑', value: '修改|更新|编辑' },
  { label: '删除', value: '删除' },
  { label: '禁用/启用', value: '禁用|启用' },
  { label: '其他', value: '其他' }
]

const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<OperationLogItem | null>(null)

function buildParams(includePage: boolean): LogQueryParams {
  return {
    keyword: query.keyword.trim() || undefined,
    operationType: query.operationType || undefined,
    startDate: query.dateRange[0] || undefined,
    endDate: query.dateRange[1] || undefined,
    ...(includePage ? { page: query.page, pageSize: query.pageSize } : {})
  }
}

async function loadLogs() {
  loading.value = true
  try {
    const result = await fetchLogs(buildParams(true))
    rows.value = result.list
    total.value = result.total
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  query.page = 1
  loadLogs()
}

function handleReset() {
  query.keyword = ''
  query.operationType = ''
  query.dateRange = []
  query.page = 1
  loadLogs()
}

function handleSizeChange() {
  query.page = 1
  loadLogs()
}

async function openDetail(row: OperationLogItem) {
  detailVisible.value = true
  detailLoading.value = true
  detail.value = null
  try {
    detail.value = await fetchLogDetail(row.id)
  } finally {
    detailLoading.value = false
  }
}

async function handleExport() {
  try {
    await exportLogs(buildParams(false))
    ElMessage.success('导出已开始')
  } catch {
    // 错误提示由请求拦截器统一展示
  }
}

async function handleClear() {
  try {
    await ElMessageBox.confirm('确定要清空全部操作日志吗？此操作不可恢复。', '清空操作日志', {
      type: 'warning',
      confirmButtonText: '清空',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  try {
    await clearLogs()
    ElMessage.success('操作日志已清空')
    query.page = 1
    await loadLogs()
  } catch {
    // 错误提示由请求拦截器统一展示
  }
}

function actionTagType(action: string) {
  switch (action) {
    case '登录':
      return 'success'
    case '新增':
    case '创建':
    case '上传':
      return 'success'
    case '修改':
    case '更新':
    case '编辑':
    case '禁用启用':
      return 'warning'
    case '删除':
      return 'danger'
    default:
      return 'info'
  }
}

onMounted(loadLogs)
</script>

<template>
  <PageContainer title="操作日志" description="查看后台写操作、登录登出与数据导出记录">
    <template #actions>
      <el-button :icon="Download" @click="handleExport">导出日志</el-button>
      <el-button type="danger" plain :icon="Delete" @click="handleClear">清空日志</el-button>
    </template>

    <div class="filter-bar">
      <el-input
        v-model="query.keyword"
        class="filter-input"
        placeholder="搜索用户/操作/目标..."
        clearable
        @keyup.enter="handleSearch"
        @clear="handleSearch"
      >
        <template #prefix><el-icon><Search /></el-icon></template>
      </el-input>

      <el-select
        v-model="query.operationType"
        class="filter-select"
        placeholder="全部操作"
        @change="handleSearch"
      >
        <el-option
          v-for="option in operationOptions"
          :key="option.value"
          :label="option.label"
          :value="option.value"
        />
      </el-select>

      <el-date-picker
        v-model="query.dateRange"
        type="daterange"
        class="date-range"
        value-format="YYYY-MM-DD"
        range-separator="至"
        start-placeholder="开始日期"
        end-placeholder="结束日期"
        @change="handleSearch"
      />

      <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
      <el-button :icon="Refresh" @click="handleReset">重置</el-button>
    </div>

    <el-table
      v-loading="loading"
      :data="rows"
      empty-text="暂无匹配的日志记录"
      class="log-table"
      @row-click="openDetail"
    >
      <el-table-column prop="username" label="用户" width="140" />
      <el-table-column label="操作" width="110">
        <template #default="{ row }">
          <el-tag :type="actionTagType(row.action)" effect="light" size="small">
            {{ row.action }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="目标" min-width="240">
        <template #default="{ row }">
          <span class="target-cell">{{ row.targetType }} / {{ row.targetName }}</span>
        </template>
      </el-table-column>
      <el-table-column prop="ip" label="IP地址" width="140" />
      <el-table-column label="时间" width="180">
        <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
      </el-table-column>
    </el-table>

    <div class="pagination">
      <el-pagination
        v-model:current-page="query.page"
        v-model:page-size="query.pageSize"
        :total="total"
        :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next, jumper"
        @current-change="loadLogs"
        @size-change="handleSizeChange"
      />
    </div>

    <el-dialog v-model="detailVisible" title="操作日志详情" width="560px">
      <div v-loading="detailLoading" class="detail-body">
        <el-descriptions v-if="detail" :column="1" border>
          <el-descriptions-item label="操作用户">{{ detail.username }}</el-descriptions-item>
          <el-descriptions-item label="操作类型">
            <el-tag :type="actionTagType(detail.action)" effect="light" size="small">
              {{ detail.action }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="操作对象">
            {{ detail.targetType }} / {{ detail.targetName }}
          </el-descriptions-item>
          <el-descriptions-item label="IP地址">
            <code class="detail-code">{{ detail.ip }}</code>
          </el-descriptions-item>
          <el-descriptions-item label="操作时间">
            {{ formatDateTime(detail.createdAt) }}
          </el-descriptions-item>
          <el-descriptions-item label="日志ID">
            <code class="detail-code">{{ detail.id }}</code>
          </el-descriptions-item>
        </el-descriptions>
      </div>
      <template #footer>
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
  width: 250px;
}

.filter-select {
  width: 170px;
}

.date-range {
  width: 260px;
}

.log-table :deep(tbody tr) {
  cursor: pointer;
}

.target-cell {
  color: var(--text-regular);
}

.pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.detail-body {
  min-height: 120px;
}

.detail-code {
  padding: 4px 8px;
  border-radius: 4px;
  background: #f5f7fa;
  font-size: 13px;
}
</style>
