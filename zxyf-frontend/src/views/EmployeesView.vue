<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Delete, Plus, Refresh, RefreshLeft, Search } from '@element-plus/icons-vue'

import { deleteEmployees, fetchEmployees } from '@/api/emp'
import { fetchDepartments } from '@/api/dept'
import { GENDER_OPTIONS, resolveJobLabel, resolveJobTone } from '@/constants'
import { formatDate, formatDateTime, formatNumber, formatSalary, relativeTime } from '@/utils/format'
import { iosConfirm } from '@/utils/confirm'

import PageHeader from '@/components/PageHeader.vue'
import EmployeeAvatar from '@/components/EmployeeAvatar.vue'
import EmployeeFormModal from '@/components/EmployeeFormModal.vue'
import EmptyState from '@/components/EmptyState.vue'
import ErrorState from '@/components/ErrorState.vue'

const route = useRoute()
const router = useRouter()

/* ---------- 筛选条件 ---------- */
const filters = reactive({
  name: '',
  gender: null,
  page: 1,
  pageSize: 10
})
const dateRange = ref([])

/* ---------- 列表状态 ---------- */
const loading = ref(false)
const loadError = ref('')
const rows = ref([])
const total = ref(0)
const selectedRows = ref([])
const deleting = ref(false)
const refreshing = ref(false)
const tableKey = ref(0)

const departments = ref([])
const formVisible = ref(false)
const formId = ref(null)

const narrow = ref(false)
const paginationLayout = computed(() =>
  narrow.value ? 'prev, pager, next' : 'total, sizes, prev, pager, next, jumper'
)
const pageSizes = [10, 20, 50]

const hasActiveFilter = computed(
  () => Boolean(filters.name.trim() || filters.gender || dateRange.value?.length === 2)
)
const selectedCount = computed(() => selectedRows.value.length)

function syncViewport() {
  narrow.value = window.innerWidth <= 720
}

function buildParams() {
  const [begin, end] = dateRange.value || []
  const gender =
    filters.gender === null || filters.gender === undefined || filters.gender === ''
      ? undefined
      : filters.gender
  return {
    page: filters.page,
    pageSize: filters.pageSize,
    name: filters.name.trim() || undefined,
    gender,
    begin: begin || undefined,
    end: end || undefined
  }
}

async function load(silent = false) {
  loading.value = true
  loadError.value = ''
  try {
    let data = await fetchEmployees(buildParams(), { silent: true })
    const nextTotal = Number(data?.total) || 0
    const maxPage = Math.max(1, Math.ceil(nextTotal / filters.pageSize))
    if (filters.page > maxPage) {
      filters.page = maxPage
      data = await fetchEmployees(buildParams(), { silent: true })
    }
    rows.value = data?.rows || []
    total.value = Number(data?.total) || 0
    selectedRows.value = []
    tableKey.value += 1
  } catch (error) {
    rows.value = []
    total.value = 0
    loadError.value = error?.message || '员工列表加载失败'
    if (!silent) {
      ElMessage.error(loadError.value)
    }
  } finally {
    loading.value = false
  }
}

async function loadDepartments() {
  try {
    departments.value = (await fetchDepartments({ silent: true })) || []
  } catch {
    departments.value = []
  }
}

function search() {
  filters.page = 1
  load()
}

function resetFilters() {
  filters.name = ''
  filters.gender = null
  filters.page = 1
  dateRange.value = []
  load()
}

async function refresh() {
  refreshing.value = true
  await Promise.all([load(true), loadDepartments()])
  refreshing.value = false
}

function handleSizeChange() {
  filters.page = 1
  load()
}

function handleCurrentChange() {
  load()
}

function handleSelectionChange(selection) {
  selectedRows.value = selection
}

/* ---------- 新增 / 编辑 ---------- */
function openCreate() {
  formId.value = null
  formVisible.value = true
  if (!departments.value.length) loadDepartments()
}

function openEdit(row) {
  formId.value = row.id
  formVisible.value = true
  if (!departments.value.length) loadDepartments()
}

function handleSaved() {
  if (formId.value === null) {
    filters.page = 1
  }
  load(true)
}

/** 支持从概览页带参数跳转：/employees?action=create 或 ?action=edit&id=1 */
function handleRouteAction() {
  if (route.path !== '/employees') return
  const { action, id } = route.query
  if (action === 'create') {
    openCreate()
  } else if (action === 'edit' && id && /^\d+$/.test(String(id))) {
    formId.value = Number(id)
    formVisible.value = true
  } else {
    return
  }
  router.replace({ path: '/employees' })
}

/* ---------- 删除 ---------- */
async function confirmAndDelete(ids, label) {
  if (!ids.length || deleting.value) return
  const description =
    ids.length === 1
      ? `确定删除员工「${label}」吗？该员工的工作经历将一并删除，此操作不可撤销。`
      : `确定删除选中的 ${ids.length} 名员工吗？他们的工作经历将一并删除，此操作不可撤销。`
  try {
    await iosConfirm({
      title: ids.length === 1 ? '删除员工' : '批量删除员工',
      message: description,
      confirmText: '确认删除',
      cancelText: '取消',
      tone: 'danger',
      icon: 'warning'
    })
  } catch {
    return
  }

  deleting.value = true
  try {
    await deleteEmployees(ids)
    ElMessage.success(ids.length === 1 ? '员工已删除' : `已删除 ${ids.length} 名员工`)
    if (rows.value.length <= ids.length && filters.page > 1) {
      filters.page -= 1
    }
    await load(true)
  } catch {
    // 请求层已统一提示错误原因
  } finally {
    deleting.value = false
  }
}

function handleDelete(row) {
  confirmAndDelete([row.id], row.name)
}

function handleBatchDelete() {
  if (!selectedRows.value.length) return
  confirmAndDelete(
    selectedRows.value.map((row) => row.id),
    ''
  )
}

function genderLabel(gender) {
  return gender === 1 ? '男' : gender === 2 ? '女' : '—'
}

onMounted(() => {
  syncViewport()
  window.addEventListener('resize', syncViewport)
  load()
  loadDepartments()
  handleRouteAction()
})

watch(
  () => [route.query.action, route.query.id],
  () => handleRouteAction()
)

onBeforeUnmount(() => window.removeEventListener('resize', syncViewport))
</script>

<template>
  <div class="employees-page">
    <PageHeader title="员工管理" description="维护员工档案、任职信息与工作经历，支持条件筛选与批量操作。">
      <template #actions>
        <el-button :icon="Refresh" :loading="refreshing" @click="refresh">刷新</el-button>
        <el-button type="primary" :icon="Plus" @click="openCreate">添加员工</el-button>
      </template>
    </PageHeader>

    <!-- 筛选区 -->
    <section class="panel filter-panel">
      <div class="filter-grid">
        <div class="filter-field">
          <label for="emp-name-filter">姓名</label>
          <el-input
            id="emp-name-filter"
            v-model="filters.name"
            placeholder="输入姓名关键字，如：张"
            clearable
            maxlength="20"
            :prefix-icon="Search"
            @keyup.enter="search"
            @clear="search"
          />
        </div>
        <div class="filter-field">
          <label>性别</label>
          <el-select v-model="filters.gender" placeholder="全部" clearable style="width: 100%" @change="search">
            <el-option v-for="item in GENDER_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </div>
        <div class="filter-field filter-range">
          <label>入职日期</label>
          <el-date-picker
            v-model="dateRange"
            type="daterange"
            value-format="YYYY-MM-DD"
            format="YYYY-MM-DD"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            style="width: 100%"
            @change="search"
          />
        </div>
        <div class="filter-actions">
          <el-button type="primary" :icon="Search" @click="search">查询</el-button>
          <el-button :icon="RefreshLeft" :disabled="!hasActiveFilter" @click="resetFilters">重置</el-button>
        </div>
      </div>
    </section>

    <!-- 列表区 -->
    <section class="panel table-panel">
      <div class="table-toolbar">
        <div class="toolbar-title">
          <span class="toolbar-glyph" aria-hidden="true">
            <el-icon :size="15"><User /></el-icon>
          </span>
          <h2>员工列表</h2>
          <span class="count-badge">共 {{ formatNumber(total) }} 人</span>
          <span v-if="hasActiveFilter" class="filtered-hint">已应用筛选条件</span>
        </div>
        <div class="toolbar-actions">
          <div v-if="selectedCount" class="batch-bar">
            <el-button
              type="danger"
              plain
              class="batch-delete-btn"
              :icon="Delete"
              :loading="deleting"
              @click="handleBatchDelete"
            >
              批量删除（{{ selectedCount }}）
            </el-button>
          </div>
        </div>
      </div>

      <ErrorState
        v-if="loadError && !loading"
        class="table-state"
        title="员工列表加载失败"
        :description="loadError"
        @retry="load()"
      />

      <template v-else>
        <p v-if="rows.length" class="table-scroll-hint">左右滑动查看完整表格</p>
        <el-table
          :key="tableKey"
          v-loading="loading"
          :data="rows"
          row-key="id"
          class="emp-table"
          @selection-change="handleSelectionChange"
        >
          <el-table-column type="selection" width="46" :selectable="() => !deleting" />

          <el-table-column label="员工" min-width="196">
            <template #default="{ row }">
              <div class="emp-cell">
                <EmployeeAvatar :name="row.name" :src="row.image" :size="40" />
                <div class="emp-cell-text">
                  <span class="emp-name">{{ row.name }}</span>
                  <span class="emp-username">@{{ row.username }}</span>
                </div>
              </div>
            </template>
          </el-table-column>

          <el-table-column label="性别" width="72" align="center">
            <template #default="{ row }">
              <span class="soft-tag" :data-tone="row.gender === 2 ? 'pink' : 'sky'">
                {{ genderLabel(row.gender) }}
              </span>
            </template>
          </el-table-column>

          <el-table-column label="部门" min-width="96">
            <template #default="{ row }">
              <span v-if="row.deptName" class="dept-text">{{ row.deptName }}</span>
              <span v-else class="muted-text">未分配</span>
            </template>
          </el-table-column>

          <el-table-column label="职位" min-width="116">
            <template #default="{ row }">
              <span v-if="resolveJobLabel(row)" class="soft-tag" :data-tone="resolveJobTone(row)">
                {{ resolveJobLabel(row) }}
              </span>
              <span v-else class="muted-text">未设置</span>
            </template>
          </el-table-column>

          <el-table-column label="薪资" min-width="100" align="right">
            <template #default="{ row }">
              <span class="salary-text">{{ formatSalary(row.salary) }}</span>
            </template>
          </el-table-column>

          <el-table-column label="入职日期" min-width="104">
            <template #default="{ row }">
              <span class="date-text">{{ row.entryDate ? formatDate(row.entryDate) : '—' }}</span>
            </template>
          </el-table-column>

          <el-table-column label="手机号" min-width="118">
            <template #default="{ row }">
              <span class="phone-text">{{ row.phone || '—' }}</span>
            </template>
          </el-table-column>

          <el-table-column label="最后操作时间" min-width="104">
            <template #default="{ row }">
              <el-tooltip
                :content="formatDateTime(row.updateTime)"
                placement="top"
                :show-after="300"
              >
                <span class="time-text">{{ relativeTime(row.updateTime) }}</span>
              </el-tooltip>
            </template>
          </el-table-column>

          <el-table-column label="操作" width="120" fixed="right">
            <template #default="{ row }">
              <div class="row-actions">
                <el-button link type="primary" size="small" @click="openEdit(row)">编辑</el-button>
                <el-button
                  link
                  type="danger"
                  size="small"
                  :disabled="deleting"
                  @click="handleDelete(row)"
                >
                  删除
                </el-button>
              </div>
            </template>
          </el-table-column>

          <template #empty>
            <EmptyState
              v-if="!loading"
              icon="User"
              :title="hasActiveFilter ? '没有符合条件的员工' : '还没有员工'"
              :description="
                hasActiveFilter
                  ? '试试调整姓名、性别或入职日期范围后重新查询。'
                  : '添加第一位员工，开始搭建团队档案。'
              "
            >
              <el-button v-if="hasActiveFilter" :icon="RefreshLeft" @click="resetFilters">
                清空筛选条件
              </el-button>
              <el-button v-else type="primary" :icon="Plus" @click="openCreate">添加员工</el-button>
            </EmptyState>
          </template>
        </el-table>

        <div v-if="total > 0" class="table-footer">
          <span class="footer-summary">第 {{ (filters.page - 1) * filters.pageSize + 1 }}–{{ Math.min(filters.page * filters.pageSize, total) }} 条，共 {{ formatNumber(total) }} 条</span>
          <el-pagination
            v-model:current-page="filters.page"
            v-model:page-size="filters.pageSize"
            :total="total"
            :page-sizes="pageSizes"
            :layout="paginationLayout"
            background
            @size-change="handleSizeChange"
            @current-change="handleCurrentChange"
          />
        </div>
      </template>
    </section>

    <EmployeeFormModal
      v-model="formVisible"
      :employee-id="formId"
      :departments="departments"
      @saved="handleSaved"
    />
  </div>
</template>

<style scoped>
.employees-page {
  min-width: 0;
}

/* ---------- 筛选玻璃卡（不覆盖 .panel 背景/边框/阴影） ---------- */
.filter-panel {
  position: relative;
  margin-bottom: 18px;
  padding: 20px 22px;
  overflow: hidden;
  transition: transform var(--dur-3) var(--ease-ios);
}

/* 卡片内的环境光：让毛玻璃有色彩可折射 */
.filter-panel::before {
  content: '';
  position: absolute;
  top: -120px;
  right: -70px;
  width: 320px;
  height: 240px;
  border-radius: 50%;
  pointer-events: none;
  background: radial-gradient(
    circle at 35% 35%,
    rgba(0, 122, 255, 0.18),
    rgba(175, 82, 222, 0.1) 46%,
    transparent 72%
  );
  filter: blur(14px);
}

@media (hover: hover) {
  .filter-panel:hover {
    transform: translateY(-2px);
  }
}

.filter-panel:focus-within {
  transform: none;
}

.filter-grid {
  position: relative;
  z-index: 1;
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 0.72fr) minmax(0, 1.35fr) auto;
  gap: 14px 16px;
  align-items: end;
}

.filter-field {
  display: flex;
  flex-direction: column;
  gap: 7px;
  min-width: 0;
}

.filter-field label {
  padding-left: 4px;
  font-size: 12px;
  font-weight: 650;
  letter-spacing: 0.01em;
  color: var(--c-text-2);
}

.filter-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.filter-actions :deep(.el-button + .el-button) {
  margin-left: 0;
}

.filter-actions :deep(.el-button) {
  height: 42px;
  min-height: 42px;
  padding: 0 18px;
  border-radius: 14px;
}

/* 日期区间聚焦蓝光环（全局已覆盖输入/选择，这里补齐区间选择器） */
.filter-panel :deep(.el-range-editor.is-active),
.filter-panel :deep(.el-date-editor.is-active) {
  background-color: rgba(255, 255, 255, 0.92);
  box-shadow:
    0 0 0 2px var(--ios-blue) inset,
    0 0 0 5px rgba(0, 122, 255, 0.12) !important;
}

/* ---------- 列表区（.panel 玻璃容器只加 padding/overflow/布局） ---------- */
.table-panel {
  padding: 6px 0 4px;
  overflow: hidden;
}

.table-toolbar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 16px 22px 12px;
}

.toolbar-title {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.toolbar-glyph {
  display: grid;
  place-items: center;
  flex: 0 0 auto;
  width: 30px;
  height: 30px;
  border-radius: 10px;
  color: #fff;
  background: linear-gradient(145deg, #5fe08a, #34c759);
  box-shadow:
    0 8px 16px -10px rgba(52, 199, 89, 0.85),
    inset 0 1px 0 rgba(255, 255, 255, 0.45);
}

.toolbar-title h2 {
  font-size: 15px;
  font-weight: 700;
  letter-spacing: -0.01em;
  color: var(--c-ink);
}

.count-badge {
  display: inline-flex;
  align-items: center;
  height: 24px;
  padding: 0 10px;
  border: 1px solid rgba(0, 122, 255, 0.12);
  border-radius: var(--radius-pill);
  background: rgba(0, 122, 255, 0.1);
  color: var(--ios-blue-active);
  font-size: 12px;
  font-weight: 650;
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.filtered-hint {
  display: inline-flex;
  align-items: center;
  height: 24px;
  padding: 0 10px;
  border-radius: var(--radius-pill);
  background: rgba(255, 149, 0, 0.13);
  color: #b26a00;
  font-size: 11.5px;
  font-weight: 600;
  white-space: nowrap;
}

.toolbar-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

/* 已选提示 / 批量删除条：蓝色玻璃胶囊 */
.batch-bar {
  display: inline-flex;
  align-items: center;
  max-width: 100%;
  padding: 3px;
  border: 1px solid rgba(0, 122, 255, 0.2);
  border-radius: var(--radius-pill);
  background: linear-gradient(135deg, rgba(0, 122, 255, 0.16), rgba(0, 122, 255, 0.07));
  box-shadow:
    inset 0 1px 0 rgba(255, 255, 255, 0.72),
    0 12px 26px -22px rgba(0, 122, 255, 0.95);
  animation: ios-rise-in 0.28s var(--ease-out) both;
}

.batch-bar .batch-delete-btn {
  --el-button-bg-color: transparent;
  --el-button-border-color: transparent;
  --el-button-text-color: var(--ios-blue-active);
  --el-button-hover-bg-color: rgba(0, 122, 255, 0.12);
  --el-button-hover-border-color: transparent;
  --el-button-hover-text-color: var(--ios-blue-active);
  --el-button-active-bg-color: rgba(0, 122, 255, 0.2);
  --el-button-active-border-color: transparent;
  --el-button-active-text-color: var(--ios-blue-active);
  height: 34px;
  min-height: 34px;
  margin: 0;
  padding: 0 14px;
  border-radius: var(--radius-pill);
  box-shadow: none;
  font-size: 13px;
}

.emp-table {
  width: 100%;
}

.emp-table :deep(.el-table__header th.el-table__cell) {
  padding: 11px 0;
}

.emp-table :deep(.el-table__body td.el-table__cell) {
  padding: 13px 0;
}

.table-state {
  border-top: 1px solid var(--c-border);
}

.emp-cell {
  display: flex;
  align-items: center;
  gap: 11px;
  min-width: 0;
}

.emp-cell-text {
  display: flex;
  flex-direction: column;
  min-width: 0;
  line-height: 1.35;
}

.emp-name {
  font-weight: 650;
  color: var(--c-ink);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.emp-username {
  margin-top: 2px;
  font-family: var(--font-mono);
  font-size: 11.5px;
  color: var(--c-text-3);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.dept-text {
  color: var(--c-text);
  font-weight: 550;
}

.muted-text {
  color: var(--c-text-3);
}

.salary-text {
  font-weight: 650;
  color: var(--c-ink);
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.date-text,
.phone-text,
.time-text {
  color: var(--c-text-2);
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.time-text {
  color: var(--c-text-2);
  cursor: default;
}

.row-actions {
  display: flex;
  align-items: center;
  gap: 2px;
}

.row-actions :deep(.el-button + .el-button) {
  margin-left: 0;
}

.row-actions :deep(.el-button.is-link) {
  height: 28px;
  min-height: 28px;
  padding: 0 8px;
  border-radius: 9px;
  font-size: 13px;
}

.table-footer {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 14px 22px 16px;
  border-top: 1px solid var(--c-border);
}

.footer-summary {
  font-size: 12.5px;
  color: var(--c-text-2);
  white-space: nowrap;
  font-variant-numeric: tabular-nums;
}

.table-footer :deep(.el-pagination) {
  flex-wrap: wrap;
  justify-content: flex-end;
  row-gap: 6px;
  max-width: 100%;
}

@media (max-width: 1100px) {
  .filter-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .filter-actions {
    grid-column: 1 / -1;
    justify-content: flex-end;
  }
}

@media (max-width: 720px) {
  .filter-panel {
    padding: 16px;
  }

  .filter-grid {
    grid-template-columns: minmax(0, 1fr);
    gap: 12px;
  }

  .filter-actions {
    justify-content: stretch;
  }

  .filter-actions :deep(.el-button) {
    flex: 1;
  }

  .table-toolbar {
    flex-wrap: wrap;
    padding: 14px 16px 10px;
  }

  .toolbar-title {
    gap: 8px;
  }

  .toolbar-glyph {
    width: 28px;
    height: 28px;
    border-radius: 9px;
  }

  .emp-table :deep(.el-table__header th.el-table__cell) {
    padding: 10px 0;
  }

  .emp-table :deep(.el-table__body td.el-table__cell) {
    padding: 11px 0;
  }

  .emp-table :deep(.cell) {
    padding: 0 10px;
  }

  .row-actions :deep(.el-button.is-link) {
    padding: 0 6px;
  }

  .table-footer {
    flex-direction: column;
    align-items: stretch;
    padding: 14px 16px;
  }

  .table-footer :deep(.el-pagination) {
    justify-content: center;
  }

  .table-footer :deep(.el-pagination.is-background .el-pager li),
  .table-footer :deep(.el-pagination.is-background .btn-prev),
  .table-footer :deep(.el-pagination.is-background .btn-next) {
    min-width: 30px;
    height: 30px;
    margin: 0 1px;
    border-radius: 9px;
  }

  .footer-summary {
    text-align: center;
    white-space: normal;
  }
}
</style>
