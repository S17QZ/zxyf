<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Delete, Plus, Refresh, RefreshLeft, Search } from '@element-plus/icons-vue'

import { addStudentViolation, deleteStudents, fetchStudents } from '@/api/student'
import { fetchAllClasses } from '@/api/clazz'
import { DEGREE_OPTIONS, resolveDegreeLabel, resolveDegreeTone } from '@/constants'
import { formatDateTime, formatNumber, relativeTime } from '@/utils/format'
import { iosConfirm } from '@/utils/confirm'

import PageHeader from '@/components/PageHeader.vue'
import EmployeeAvatar from '@/components/EmployeeAvatar.vue'
import StudentFormModal from '@/components/StudentFormModal.vue'
import IosModal from '@/components/IosModal.vue'
import EmptyState from '@/components/EmptyState.vue'
import ErrorState from '@/components/ErrorState.vue'

const route = useRoute()
const router = useRouter()

/* ---------- 筛选条件 ---------- */
const filters = reactive({
  name: '',
  degree: null,
  clazzId: null,
  page: 1,
  pageSize: 10
})

/* ---------- 列表状态 ---------- */
const loading = ref(false)
const loadError = ref('')
const rows = ref([])
const total = ref(0)
const selectedRows = ref([])
const deleting = ref(false)
const refreshing = ref(false)
const tableKey = ref(0)

const classes = ref([])
const classesFailed = ref(false)
const modalVisible = ref(false)
const modalId = ref(null)

const narrow = ref(false)
const paginationLayout = computed(() =>
  narrow.value ? 'prev, pager, next' : 'total, sizes, prev, pager, next, jumper'
)
const pageSizes = [10, 20, 50]

const hasActiveFilter = computed(() => {
  const degreeActive =
    filters.degree !== null && filters.degree !== undefined && filters.degree !== ''
  const clazzActive =
    filters.clazzId !== null && filters.clazzId !== undefined && filters.clazzId !== ''
  return Boolean(filters.name.trim()) || degreeActive || clazzActive
})
const selectedCount = computed(() => selectedRows.value.length)

function syncViewport() {
  narrow.value = window.innerWidth <= 720
}

function buildParams() {
  const degree =
    filters.degree === null || filters.degree === undefined || filters.degree === ''
      ? undefined
      : filters.degree
  const clazzId =
    filters.clazzId === null || filters.clazzId === undefined || filters.clazzId === ''
      ? undefined
      : filters.clazzId
  return {
    page: filters.page,
    pageSize: filters.pageSize,
    name: filters.name.trim() || undefined,
    degree,
    clazzId
  }
}

async function load(silent = false) {
  loading.value = true
  loadError.value = ''
  try {
    let data = await fetchStudents(buildParams(), { silent: true })
    const nextTotal = Number(data?.total) || 0
    const maxPage = Math.max(1, Math.ceil(nextTotal / filters.pageSize))
    if (filters.page > maxPage) {
      filters.page = maxPage
      data = await fetchStudents(buildParams(), { silent: true })
    }
    rows.value = data?.rows || []
    total.value = Number(data?.total) || 0
    selectedRows.value = []
    tableKey.value += 1
  } catch (error) {
    rows.value = []
    total.value = 0
    loadError.value = error?.message || '学员列表加载失败'
    if (!silent) {
      ElMessage.error(loadError.value)
    }
  } finally {
    loading.value = false
  }
}

async function loadClasses() {
  try {
    classes.value = (await fetchAllClasses({ silent: true })) || []
    classesFailed.value = false
  } catch {
    classes.value = []
    classesFailed.value = true
  }
}

function search() {
  filters.page = 1
  load()
}

function resetFilters() {
  filters.name = ''
  filters.degree = null
  filters.clazzId = null
  filters.page = 1
  load()
}

async function refresh() {
  refreshing.value = true
  await Promise.all([load(true), loadClasses()])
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
  modalId.value = null
  modalVisible.value = true
  if (!classes.value.length) loadClasses()
}

function openEdit(row) {
  modalId.value = row.id
  modalVisible.value = true
  if (!classes.value.length) loadClasses()
}

function handleSaved() {
  if (modalId.value === null) {
    filters.page = 1
  }
  load(true)
}

/** 支持 /students?action=create 或 ?action=edit&id=1 直接打开学员编辑窗口（与员工页一致） */
function handleRouteAction() {
  if (route.path !== '/students') return
  const { action, id } = route.query
  if (action === 'create') {
    openCreate()
  } else if (action === 'edit' && id && /^\d+$/.test(String(id))) {
    modalId.value = Number(id)
    modalVisible.value = true
    if (!classes.value.length) loadClasses()
  } else {
    return
  }
  router.replace({ path: '/students' })
}

/* ---------- 删除（单删 / 批量删） ---------- */
async function confirmAndDelete(ids, label) {
  if (!ids.length || deleting.value) return
  const description =
    ids.length === 1
      ? `确定删除学员「${label}」吗？此操作不可撤销。`
      : `确定删除选中的 ${ids.length} 名学员吗？此操作不可撤销。`
  try {
    await iosConfirm({
      title: ids.length === 1 ? '删除学员' : '批量删除学员',
      message: description,
      confirmText: '确认删除',
      cancelText: '取消',
      tone: 'danger'
    })
  } catch {
    return
  }

  deleting.value = true
  try {
    await deleteStudents(ids)
    ElMessage.success(ids.length === 1 ? '学员已删除' : `已删除 ${ids.length} 名学员`)
    if (rows.value.length <= ids.length && filters.page > 1) {
      filters.page -= 1
    }
    await load(true)
  } catch {
    // 请求层已统一提示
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

/* ---------- 违纪处理 ---------- */
const violationVisible = ref(false)
const violationTarget = ref(null)
const violationScore = ref(1)
const violationSubmitting = ref(false)
const violationError = ref('')

watch(violationScore, () => {
  violationError.value = ''
})

function openViolation(row) {
  violationTarget.value = row
  violationScore.value = 1
  violationError.value = ''
  violationVisible.value = true
}

function handleViolationClosed() {
  violationTarget.value = null
  violationScore.value = 1
  violationError.value = ''
}

async function submitViolation() {
  if (violationSubmitting.value || !violationTarget.value) return
  const score = Number(violationScore.value)
  if (!Number.isInteger(score) || score < 1) {
    violationError.value = '违纪扣分必须为大于 0 的正整数'
    return
  }
  const target = violationTarget.value
  violationSubmitting.value = true
  try {
    await addStudentViolation(target.id, score)
    ElMessage.success(`已记录「${target.name}」违纪，扣 ${score} 分`)
    violationVisible.value = false
    await load(true)
  } catch {
    // 请求层已统一提示（如：学员不存在、违纪扣分必须大于0）
  } finally {
    violationSubmitting.value = false
  }
}

function genderLabel(gender) {
  return gender === 1 ? '男' : gender === 2 ? '女' : '—'
}

onMounted(() => {
  syncViewport()
  window.addEventListener('resize', syncViewport)
  load()
  loadClasses()
  handleRouteAction()
})

watch(
  () => [route.query.action, route.query.id],
  () => handleRouteAction()
)

onBeforeUnmount(() => window.removeEventListener('resize', syncViewport))
</script>

<template>
  <div class="students-page">
    <PageHeader
      title="学员管理"
      description="维护学员档案、学历与班级归属，支持违纪处理、单条删除与批量删除。"
    >
      <template #actions>
        <el-button :icon="Refresh" :loading="refreshing" @click="refresh">刷新</el-button>
        <el-button type="primary" :icon="Plus" @click="openCreate">新增学员</el-button>
      </template>
    </PageHeader>

    <!-- 筛选区 -->
    <section class="panel filter-panel">
      <div class="filter-grid">
        <div class="filter-field">
          <label for="student-name-filter">姓名</label>
          <el-input
            id="student-name-filter"
            v-model="filters.name"
            placeholder="输入学员姓名关键字，如：张"
            clearable
            maxlength="20"
            :prefix-icon="Search"
            @keyup.enter="search"
            @clear="search"
          />
        </div>
        <div class="filter-field">
          <label>学历</label>
          <el-select v-model="filters.degree" placeholder="全部" clearable style="width: 100%" @change="search">
            <el-option v-for="item in DEGREE_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </div>
        <div class="filter-field">
          <label>所属班级</label>
          <el-select
            v-model="filters.clazzId"
            placeholder="全部班级"
            clearable
            filterable
            style="width: 100%"
            @change="search"
          >
            <el-option v-for="clazz in classes" :key="clazz.id" :label="clazz.name" :value="clazz.id" />
          </el-select>
        </div>
        <div class="filter-actions">
          <el-button type="primary" :icon="Search" @click="search">查询</el-button>
          <el-button :icon="RefreshLeft" :disabled="!hasActiveFilter" @click="resetFilters">重置</el-button>
        </div>
      </div>
    </section>

    <div v-if="classesFailed && !loadError" class="notice-bar">
      <el-icon><WarningFilled /></el-icon>
      <span>班级列表加载失败，班级筛选与分班下拉暂不可用，学员列表仍可正常使用。</span>
      <el-button link type="primary" @click="loadClasses">重试</el-button>
    </div>

    <!-- 列表区 -->
    <section class="panel table-panel">
      <div class="table-toolbar">
        <div class="toolbar-title">
          <h2>学员列表</h2>
          <span class="count-badge">共 {{ formatNumber(total) }} 人</span>
          <span v-if="hasActiveFilter" class="filtered-hint">已应用筛选条件</span>
        </div>
        <div class="toolbar-actions">
          <el-button
            v-if="selectedCount"
            type="danger"
            plain
            :icon="Delete"
            :loading="deleting"
            @click="handleBatchDelete"
          >
            批量删除（{{ selectedCount }}）
          </el-button>
        </div>
      </div>

      <ErrorState
        v-if="loadError && !loading"
        class="table-state"
        title="学员列表加载失败"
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
          class="student-table"
          @selection-change="handleSelectionChange"
        >
          <el-table-column type="selection" width="46" :selectable="() => !deleting" />

          <el-table-column label="学员" min-width="180">
            <template #default="{ row }">
              <div class="student-cell">
                <EmployeeAvatar :name="row.name" :size="38" />
                <div class="student-cell-text">
                  <span class="student-name">{{ row.name }}</span>
                  <span class="student-no">学号 {{ row.no }}</span>
                </div>
              </div>
            </template>
          </el-table-column>

          <el-table-column label="性别" width="68" align="center">
            <template #default="{ row }">
              <span class="soft-tag" :data-tone="row.gender === 2 ? 'pink' : 'sky'">
                {{ genderLabel(row.gender) }}
              </span>
            </template>
          </el-table-column>

          <el-table-column label="手机号" min-width="118">
            <template #default="{ row }">
              <span class="phone-text">{{ row.phone || '—' }}</span>
            </template>
          </el-table-column>

          <el-table-column label="学历" min-width="86">
            <template #default="{ row }">
              <span
                v-if="row.degree"
                class="soft-tag"
                :data-tone="resolveDegreeTone(row.degree)"
              >
                {{ resolveDegreeLabel(row.degree) || '未知' }}
              </span>
              <span v-else class="muted-text">未填写</span>
            </template>
          </el-table-column>

          <el-table-column label="所属班级" min-width="140">
            <template #default="{ row }">
              <span
                v-if="row.clazzName"
                class="soft-tag class-text"
                data-tone="indigo"
                :title="row.clazzName"
              >{{ row.clazzName }}</span>
              <span v-else class="muted-text">未分班</span>
            </template>
          </el-table-column>

          <el-table-column label="违纪情况" min-width="122">
            <template #default="{ row }">
              <span
                v-if="row.violationCount || row.violationScore"
                class="soft-tag violation-text violation-text--active"
                data-tone="amber"
              >
                {{ row.violationCount }} 次 · {{ row.violationScore }} 分
              </span>
              <span v-else class="muted-text">无违纪</span>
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

          <el-table-column label="操作" width="168" fixed="right">
            <template #default="{ row }">
              <div class="row-actions">
                <el-button link type="warning" size="small" @click="openViolation(row)">违纪处理</el-button>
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
              icon="UserFilled"
              :title="hasActiveFilter ? '没有符合条件的学员' : '还没有学员'"
              :description="
                hasActiveFilter
                  ? '试试调整姓名、学历或所属班级后重新查询。'
                  : '添加第一位学员，开始建立学员档案。'
              "
            >
              <el-button v-if="hasActiveFilter" :icon="RefreshLeft" @click="resetFilters">
                清空筛选条件
              </el-button>
              <el-button v-else type="primary" :icon="Plus" @click="openCreate">新增学员</el-button>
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

    <StudentFormModal
      v-model="modalVisible"
      :student-id="modalId"
      :classes="classes"
      :classes-failed="classesFailed"
      @saved="handleSaved"
    />

    <!-- 违纪处理（居中模态窗口，统一使用 IosModal） -->
    <IosModal
      v-model="violationVisible"
      title="违纪处理"
      :width="680"
      :close-on-click-modal="false"
      :close-on-press-escape="!violationSubmitting"
      @closed="handleViolationClosed"
    >
      <div class="violation-body">
        <p class="ios-form-intro">
          为学员登记本次违纪扣分；确认后立即计入学员档案，且不可撤销。
        </p>

        <div class="violation-student">
          <EmployeeAvatar :name="violationTarget?.name || '学员'" :size="42" />
          <div class="violation-student-text">
            <strong>{{ violationTarget?.name || '学员' }}</strong>
            <span>
              学号 {{ violationTarget?.no || '—' }} ·
              {{ violationTarget?.clazzName || '未分班' }}
            </span>
          </div>
        </div>

        <div class="violation-current">
          <div class="violation-metric">
            <strong>{{ violationTarget?.violationCount ?? 0 }}</strong>
            <span>当前违纪次数</span>
          </div>
          <div class="violation-metric">
            <strong>{{ violationTarget?.violationScore ?? 0 }}</strong>
            <span>当前累计扣分</span>
          </div>
        </div>

        <section class="ios-form-group violation-group">
          <h3 class="ios-form-group__title">本次违纪</h3>
          <div class="ios-form-card">
            <div class="violation-field">
              <label for="violation-score-input">本次违纪扣分</label>
              <el-input-number
                id="violation-score-input"
                v-model="violationScore"
                class="violation-score"
                :min="1"
                :max="9999"
                :step="1"
                :precision="0"
                :controls="false"
                placeholder="请输入正整数"
                style="width: 100%"
              />
              <p v-if="violationError" class="violation-error">{{ violationError }}</p>
            </div>
          </div>
        </section>

        <div class="ios-note ios-note--info">
          <el-icon><InfoFilled /></el-icon>
          <span>
            扣分必须为大于 0 的正整数；确认后违纪次数 +1，累计扣分累加本次分值。
          </span>
        </div>
      </div>
      <template #footer>
        <div class="ios-modal-actions">
          <el-button :disabled="violationSubmitting" @click="violationVisible = false">取消</el-button>
          <el-button type="danger" :loading="violationSubmitting" @click="submitViolation">
            确认处理
          </el-button>
        </div>
      </template>
    </IosModal>
  </div>
</template>

<style scoped>
.students-page {
  min-width: 0;
}

/* ---------- 筛选区（玻璃卡） ---------- */
.filter-panel {
  margin-bottom: 18px;
  padding: 18px 22px;
}

.filter-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 0.72fr) minmax(0, 0.95fr) auto;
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

.notice-bar {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 16px;
  padding: 11px 16px;
  border: 1px solid rgba(255, 149, 0, 0.26);
  border-radius: var(--radius-md);
  background: rgba(255, 149, 0, 0.1);
  font-size: 13px;
  color: #9a5b00;
}

.notice-bar .el-icon {
  color: var(--ios-orange);
}

.notice-bar .el-button {
  margin-left: auto;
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

.toolbar-actions {
  display: flex;
  gap: 8px;
}

.toolbar-actions :deep(.el-button) {
  border-radius: 999px;
}

.table-state {
  border-top: 1px solid rgba(60, 60, 67, 0.08);
}

.student-table {
  width: 100%;
}

/* 横向滚动时固定操作列需要实体底色，避免下方单元格文字透出 */
.student-table:not(.is-scrolling-none) :deep(.el-table__header-wrapper th.el-table-fixed-column--right) {
  background: rgba(255, 255, 255, 0.74);
}

.student-table:not(.is-scrolling-none) :deep(.el-table__body-wrapper td.el-table-fixed-column--right) {
  background: rgba(255, 255, 255, 0.86);
}

.student-table:not(.is-scrolling-none)
  :deep(.el-table__body-wrapper .el-table__body tr:hover > td.el-table-fixed-column--right) {
  background: rgba(238, 246, 255, 0.96);
}

.student-cell {
  display: flex;
  align-items: center;
  gap: 11px;
  min-width: 0;
}

.student-cell-text {
  display: flex;
  flex-direction: column;
  min-width: 0;
  line-height: 1.35;
}

.student-name {
  font-weight: 650;
  color: var(--c-ink);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.student-no {
  margin-top: 2px;
  font-size: 11.5px;
  color: var(--c-text-3);
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.class-text {
  display: block;
  width: fit-content;
  max-width: 100%;
  height: 24px;
  line-height: 24px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  vertical-align: middle;
}

.muted-text {
  color: var(--c-text-3);
}

.phone-text,
.date-text,
.time-text {
  color: var(--c-text-2);
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.time-text {
  cursor: default;
}

.violation-text {
  font-size: 12px;
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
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

/* ---------- 违纪处理窗口（IosModal 内） ---------- */
.violation-body {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding-top: 2px;
}

.violation-student {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 14px;
  border: 1px solid rgba(60, 60, 67, 0.06);
  border-radius: 18px;
  background: rgba(255, 255, 255, 0.96);
  box-shadow: 0 1px 2px rgba(15, 23, 42, 0.03);
}

.violation-student-text {
  display: flex;
  flex-direction: column;
  min-width: 0;
  line-height: 1.4;
}

.violation-student-text strong {
  font-size: 15px;
  font-weight: 700;
  color: var(--c-ink);
}

.violation-student-text span {
  margin-top: 2px;
  font-size: 12px;
  color: var(--c-text-2);
  font-variant-numeric: tabular-nums;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.violation-current {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.violation-metric {
  display: flex;
  flex-direction: column;
  gap: 3px;
  padding: 12px 14px;
  border: 1px solid rgba(255, 149, 0, 0.18);
  border-radius: 16px;
  background: rgba(255, 149, 0, 0.08);
}

.violation-metric:nth-child(2) {
  border-color: rgba(255, 59, 48, 0.16);
  background: rgba(255, 59, 48, 0.07);
}

.violation-metric strong {
  font-size: 24px;
  font-weight: 750;
  line-height: 1.2;
  letter-spacing: -0.03em;
  color: var(--ios-orange);
  font-variant-numeric: tabular-nums;
}

.violation-metric:nth-child(2) strong {
  color: var(--ios-red);
}

.violation-metric span {
  font-size: 12px;
  color: var(--c-text-2);
}

.violation-field {
  display: flex;
  flex-direction: column;
  gap: 7px;
  padding-bottom: 14px;
}

.violation-field label {
  font-size: 12.5px;
  font-weight: 600;
  color: var(--c-text-2);
}

.violation-field :deep(.el-input__wrapper) {
  min-height: 48px;
  border-radius: 14px;
}

.violation-field :deep(.el-input__inner) {
  font-size: 16px;
  font-weight: 650;
  font-variant-numeric: tabular-nums;
}

.violation-error {
  display: inline-flex;
  align-items: center;
  align-self: flex-start;
  margin: 0;
  padding: 5px 10px;
  border-radius: 999px;
  background: rgba(255, 59, 48, 0.1);
  font-size: 12px;
  font-weight: 550;
  color: var(--ios-red);
}

.violation-group {
  margin-bottom: 0;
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
    flex-wrap: wrap;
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
