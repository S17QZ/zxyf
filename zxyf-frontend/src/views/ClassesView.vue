<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Delete, Plus, Refresh, RefreshLeft, Search } from '@element-plus/icons-vue'

import { deleteClass, fetchClasses } from '@/api/clazz'
import { fetchAllEmployees } from '@/api/emp'
import { iosConfirm } from '@/utils/confirm'
import {
  pickGradient,
  resolveClassStatusTone,
  resolveSubjectLabel,
  resolveSubjectTone
} from '@/constants'
import { formatDate, formatDateTime, formatNumber, relativeTime } from '@/utils/format'

import PageHeader from '@/components/PageHeader.vue'
import ClassFormModal from '@/components/ClassFormModal.vue'
import EmptyState from '@/components/EmptyState.vue'
import ErrorState from '@/components/ErrorState.vue'

const route = useRoute()
const router = useRouter()

/* ---------- 筛选条件 ---------- */
const filters = reactive({
  name: '',
  page: 1,
  pageSize: 10
})
const dateRange = ref([])

/* ---------- 列表状态 ---------- */
const loading = ref(false)
const loadError = ref('')
const rows = ref([])
const total = ref(0)
const deletingId = ref(null)
const refreshing = ref(false)

const employees = ref([])
const employeesFailed = ref(false)
const formVisible = ref(false)
const formId = ref(null)

const narrow = ref(false)
const paginationLayout = computed(() =>
  narrow.value ? 'prev, pager, next' : 'total, sizes, prev, pager, next, jumper'
)
const pageSizes = [10, 20, 50]

const hasActiveFilter = computed(
  () => Boolean(filters.name.trim() || dateRange.value?.length === 2)
)

function syncViewport() {
  narrow.value = window.innerWidth <= 720
}

function buildParams() {
  const [begin, end] = dateRange.value || []
  return {
    page: filters.page,
    pageSize: filters.pageSize,
    name: filters.name.trim() || undefined,
    begin: begin || undefined,
    end: end || undefined
  }
}

async function load(silent = false) {
  loading.value = true
  loadError.value = ''
  try {
    let data = await fetchClasses(buildParams(), { silent: true })
    const nextTotal = Number(data?.total) || 0
    const maxPage = Math.max(1, Math.ceil(nextTotal / filters.pageSize))
    if (filters.page > maxPage) {
      filters.page = maxPage
      data = await fetchClasses(buildParams(), { silent: true })
    }
    rows.value = data?.rows || []
    total.value = Number(data?.total) || 0
  } catch (error) {
    rows.value = []
    total.value = 0
    loadError.value = error?.message || '班级列表加载失败'
    if (!silent) {
      ElMessage.error(loadError.value)
    }
  } finally {
    loading.value = false
  }
}

async function loadEmployees() {
  try {
    employees.value = (await fetchAllEmployees({ silent: true })) || []
    employeesFailed.value = false
  } catch {
    employees.value = []
    employeesFailed.value = true
  }
}

function search() {
  filters.page = 1
  load()
}

function resetFilters() {
  filters.name = ''
  filters.page = 1
  dateRange.value = []
  load()
}

async function refresh() {
  refreshing.value = true
  await Promise.all([load(true), loadEmployees()])
  refreshing.value = false
}

function handleSizeChange() {
  filters.page = 1
  load()
}

function handleCurrentChange() {
  load()
}

/* ---------- 新增 / 编辑 ---------- */
function openCreate() {
  formId.value = null
  formVisible.value = true
  if (!employees.value.length) loadEmployees()
}

function openEdit(row) {
  formId.value = row.id
  formVisible.value = true
  if (!employees.value.length) loadEmployees()
}

function handleSaved() {
  if (formId.value === null) {
    filters.page = 1
  }
  load(true)
}

/** 支持 /classes?action=create 或 ?action=edit&id=1 直接打开班级表单窗口（与员工页一致） */
function handleRouteAction() {
  if (route.path !== '/classes') return
  const { action, id } = route.query
  if (action === 'create') {
    openCreate()
  } else if (action === 'edit' && id && /^\d+$/.test(String(id))) {
    formId.value = Number(id)
    formVisible.value = true
    if (!employees.value.length) loadEmployees()
  } else {
    return
  }
  router.replace({ path: '/classes' })
}

/* ---------- 删除（后端在班级下有学员时会拒绝，提示由请求层统一弹出） ---------- */
async function handleDelete(row) {
  if (!row || deletingId.value) return
  try {
    await iosConfirm({
      title: '删除班级',
      message: `确定删除班级「${row.name}」吗？若班级下仍有学员将无法删除，此操作不可撤销。`,
      confirmText: '确认删除',
      cancelText: '取消',
      tone: 'danger'
    })
  } catch {
    return
  }

  deletingId.value = row.id
  try {
    await deleteClass(row.id)
    ElMessage.success('班级已删除')
    if (rows.value.length <= 1 && filters.page > 1) {
      filters.page -= 1
    }
    await load(true)
  } catch {
    // 请求层已统一提示（如：该班级下存在学员，无法删除），这里不吞掉也不重复提示
  } finally {
    deletingId.value = null
  }
}

function markText(name) {
  return ((name || '班').trim() || '班').slice(0, 1)
}

onMounted(() => {
  syncViewport()
  window.addEventListener('resize', syncViewport)
  load()
  loadEmployees()
  handleRouteAction()
})

watch(
  () => [route.query.action, route.query.id],
  () => handleRouteAction()
)

onBeforeUnmount(() => window.removeEventListener('resize', syncViewport))
</script>

<template>
  <div class="classes-page">
    <PageHeader
      title="班级管理"
      description="维护班级基础信息、班主任与开班安排；班级状态由后端按当天日期自动计算。"
    >
      <template #actions>
        <el-button :icon="Refresh" :loading="refreshing" @click="refresh">刷新</el-button>
        <el-button type="primary" :icon="Plus" @click="openCreate">新增班级</el-button>
      </template>
    </PageHeader>

    <!-- 筛选区 -->
    <section class="panel filter-panel">
      <div class="filter-grid">
        <div class="filter-field">
          <label for="class-name-filter">班级名称</label>
          <el-input
            id="class-name-filter"
            v-model="filters.name"
            placeholder="输入班级名称关键字，如：Java"
            clearable
            maxlength="30"
            :prefix-icon="Search"
            @keyup.enter="search"
            @clear="search"
          />
        </div>
        <div class="filter-field filter-range">
          <label>开班日期</label>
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
          <h2>班级列表</h2>
          <span class="count-badge">共 {{ formatNumber(total) }} 个</span>
          <span v-if="hasActiveFilter" class="filtered-hint">已应用筛选条件</span>
        </div>
        <div class="toolbar-note">
          <el-icon><InfoFilled /></el-icon>
          <span>状态按当天日期自动计算</span>
        </div>
      </div>

      <ErrorState
        v-if="loadError && !loading"
        class="table-state"
        title="班级列表加载失败"
        :description="loadError"
        @retry="load()"
      />

      <template v-else>
        <p v-if="rows.length" class="table-scroll-hint">左右滑动查看完整表格</p>
        <el-table v-loading="loading" :data="rows" row-key="id" class="class-table">
          <el-table-column label="班级" min-width="184">
            <template #default="{ row }">
              <div class="class-cell">
                <span class="class-mark" aria-hidden="true" :style="{ background: pickGradient(row.name) }">
                  {{ markText(row.name) }}
                </span>
                <div class="class-cell-text">
                  <span class="class-name">{{ row.name }}</span>
                  <span class="class-id">班级 ID · {{ row.id }}</span>
                </div>
              </div>
            </template>
          </el-table-column>

          <el-table-column label="学科" min-width="98">
            <template #default="{ row }">
              <span
                v-if="row.subject"
                class="soft-tag"
                :data-tone="resolveSubjectTone(row.subject)"
              >
                {{ resolveSubjectLabel(row.subject) || '未知学科' }}
              </span>
              <span v-else class="muted-text">未设置</span>
            </template>
          </el-table-column>

          <el-table-column label="班主任" min-width="96">
            <template #default="{ row }">
              <span v-if="row.masterName" class="soft-tag master-text" data-tone="indigo">{{ row.masterName }}</span>
              <span v-else class="muted-text">未分配</span>
            </template>
          </el-table-column>

          <el-table-column label="教室" min-width="76">
            <template #default="{ row }">
              <span v-if="row.room" class="room-text">{{ row.room }}</span>
              <span v-else class="muted-text">—</span>
            </template>
          </el-table-column>

          <el-table-column label="开班日期" min-width="104">
            <template #default="{ row }">
              <span class="date-text">{{ row.beginDate ? formatDate(row.beginDate) : '—' }}</span>
            </template>
          </el-table-column>

          <el-table-column label="结课日期" min-width="104">
            <template #default="{ row }">
              <span class="date-text">{{ row.endDate ? formatDate(row.endDate) : '—' }}</span>
            </template>
          </el-table-column>

          <el-table-column label="状态" min-width="88" align="center">
            <template #default="{ row }">
              <span
                v-if="row.status"
                class="soft-tag"
                :data-tone="resolveClassStatusTone(row.status)"
              >
                {{ row.status }}
              </span>
              <span v-else class="muted-text">—</span>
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

          <el-table-column label="操作" width="112" fixed="right">
            <template #default="{ row }">
              <div class="row-actions">
                <el-button link type="primary" size="small" @click="openEdit(row)">编辑</el-button>
                <el-button
                  link
                  type="danger"
                  size="small"
                  :loading="deletingId === row.id"
                  :disabled="Boolean(deletingId) && deletingId !== row.id"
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
              icon="School"
              :title="hasActiveFilter ? '没有符合条件的班级' : '还没有班级'"
              :description="
                hasActiveFilter
                  ? '试试调整班级名称或开班日期范围后重新查询。'
                  : '创建第一个班级，开始安排开班计划。'
              "
            >
              <el-button v-if="hasActiveFilter" :icon="RefreshLeft" @click="resetFilters">
                清空筛选条件
              </el-button>
              <el-button v-else type="primary" :icon="Plus" @click="openCreate">新增班级</el-button>
            </EmptyState>
          </template>
        </el-table>

        <div v-if="total > 0" class="table-footer">
          <span class="footer-summary">
            第 {{ (filters.page - 1) * filters.pageSize + 1 }}–{{
              Math.min(filters.page * filters.pageSize, total)
            }}
            条，共 {{ formatNumber(total) }} 条
          </span>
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

    <ClassFormModal
      v-model="formVisible"
      :class-id="formId"
      :employees="employees"
      :employees-failed="employeesFailed"
      @saved="handleSaved"
    />
  </div>
</template>

<style scoped>
.classes-page {
  min-width: 0;
}

/* ---------- 筛选区（玻璃卡） ---------- */
.filter-panel {
  margin-bottom: 18px;
  padding: 18px 22px;
}

.filter-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1.35fr) auto;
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
  font-size: 12.5px;
  font-weight: 600;
  letter-spacing: 0.01em;
  color: var(--c-text-2);
}

.filter-actions {
  display: flex;
  gap: 8px;
}

.filter-actions :deep(.el-button + .el-button) {
  margin-left: 0;
}

/* ---------- 列表区（玻璃卡 + 圆角表格） ---------- */
.table-panel {
  padding: 6px 0 4px;
  overflow: hidden;
}

.table-toolbar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px 12px;
  padding: 16px 22px 12px;
}

.toolbar-title {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.toolbar-title h2 {
  font-size: 17px;
  font-weight: 700;
  letter-spacing: -0.02em;
  color: var(--c-ink);
}

.count-badge {
  padding: 3px 10px;
  border-radius: 999px;
  background: linear-gradient(135deg, rgba(0, 122, 255, 0.16), rgba(88, 86, 214, 0.12));
  color: var(--ios-blue-active);
  font-size: 12px;
  font-weight: 650;
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.filtered-hint {
  font-size: 12px;
  color: var(--c-text-3);
  white-space: nowrap;
}

.toolbar-note {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  color: var(--c-text-3);
  white-space: nowrap;
}

.toolbar-note .el-icon {
  color: var(--ios-blue);
}

.table-state {
  border-top: 1px solid rgba(60, 60, 67, 0.08);
}

.class-table {
  width: 100%;
}

/* 横向滚动时固定操作列需要实体底色，避免下方单元格文字透出 */
.class-table:not(.is-scrolling-none) :deep(.el-table__header-wrapper th.el-table-fixed-column--right) {
  background: rgba(255, 255, 255, 0.74);
}

.class-table:not(.is-scrolling-none) :deep(.el-table__body-wrapper td.el-table-fixed-column--right) {
  background: rgba(255, 255, 255, 0.86);
}

.class-table:not(.is-scrolling-none)
  :deep(.el-table__body-wrapper .el-table__body tr:hover > td.el-table-fixed-column--right) {
  background: rgba(238, 246, 255, 0.96);
}

.class-cell {
  display: flex;
  align-items: center;
  gap: 11px;
  min-width: 0;
}

.class-mark {
  display: grid;
  place-items: center;
  flex: 0 0 auto;
  width: 42px;
  height: 42px;
  border-radius: 14px;
  color: #fff;
  font-size: 16px;
  font-weight: 700;
  box-shadow:
    0 14px 24px -16px rgba(15, 23, 42, 0.55),
    inset 0 1px 0 rgba(255, 255, 255, 0.32);
}

.class-cell-text {
  display: flex;
  flex-direction: column;
  min-width: 0;
  line-height: 1.35;
}

.class-name {
  font-weight: 650;
  color: var(--c-ink);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.class-id {
  margin-top: 2px;
  font-size: 11.5px;
  color: var(--c-text-3);
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.master-text {
  font-weight: 550;
}

.room-text {
  color: var(--c-ink);
  font-variant-numeric: tabular-nums;
}

.muted-text {
  color: var(--c-text-3);
}

.date-text,
.time-text {
  color: var(--c-text-2);
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.time-text {
  cursor: default;
}

.row-actions {
  display: flex;
  align-items: center;
  gap: 4px;
}

.row-actions :deep(.el-button + .el-button) {
  margin-left: 0;
}

.row-actions :deep(.el-button) {
  transition:
    transform var(--dur-1) var(--ease-out),
    background-color var(--dur-2) var(--ease-out),
    color var(--dur-2) var(--ease-out);
}

.row-actions :deep(.el-button:not(.is-disabled):active) {
  transform: scale(0.94);
}

.table-footer {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 16px 22px 14px;
  border-top: 1px solid rgba(60, 60, 67, 0.08);
}

.footer-summary {
  font-size: 12.5px;
  color: var(--c-text-2);
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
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
    margin-bottom: 14px;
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
    padding: 14px 16px 10px;
  }

  .table-footer {
    flex-direction: column;
    align-items: stretch;
    padding: 14px 16px 12px;
  }

  .footer-summary {
    text-align: center;
  }
}
</style>
