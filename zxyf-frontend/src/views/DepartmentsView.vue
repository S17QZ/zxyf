<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  Clock,
  Delete,
  Edit,
  OfficeBuilding,
  Plus,
  Refresh,
  RefreshRight,
  Search,
  Sort
} from '@element-plus/icons-vue'

import {
  createDepartment,
  deleteDepartment,
  fetchDepartment,
  fetchDepartments,
  updateDepartment
} from '@/api/dept'
import { fetchAllEmployees } from '@/api/emp'
import { pickGradient } from '@/constants'
import { iosConfirm } from '@/utils/confirm'
import { formatDate, formatDateTime, formatNumber, parseDate, relativeTime } from '@/utils/format'

import PageHeader from '@/components/PageHeader.vue'
import EmptyState from '@/components/EmptyState.vue'
import ErrorState from '@/components/ErrorState.vue'
import IosModal from '@/components/IosModal.vue'

const route = useRoute()
const router = useRouter()

/* ---------- 列表状态 ---------- */
const loading = ref(true)
const refreshing = ref(false)
const loadError = ref('')
const departments = ref([])
const employees = ref([])
const empStatsFailed = ref(false)
const keyword = ref('')
const sortBy = ref('updated')

function markStyle(name) {
  return { background: pickGradient(name || '部') }
}

function markText(name) {
  const text = (name || '部').trim()
  return text.slice(0, 1)
}

const empCounts = computed(() => {
  const counts = new Map()
  for (const emp of employees.value) {
    if (emp.deptId !== null && emp.deptId !== undefined) {
      counts.set(emp.deptId, (counts.get(emp.deptId) || 0) + 1)
    }
  }
  return counts
})

function memberCount(id) {
  return empCounts.value.get(id) || 0
}

function memberShare(id) {
  const total = employees.value.length
  return total ? Math.round((memberCount(id) / total) * 100) : 0
}

const unassignedCount = computed(() => {
  const ids = new Set(departments.value.map((dept) => dept.id))
  return employees.value.filter((emp) => !ids.has(emp.deptId)).length
})

const assignedCount = computed(() => employees.value.length - unassignedCount.value)

const summary = computed(() => {
  const list = departments.value
  const top = [...list].sort((a, b) => memberCount(b.id) - memberCount(a.id))[0]
  return {
    total: list.length,
    assigned: assignedCount.value,
    unassigned: unassignedCount.value,
    top: top && memberCount(top.id) > 0 ? { name: top.name, count: memberCount(top.id) } : null
  }
})

const filteredDepartments = computed(() => {
  const text = keyword.value.trim().toLowerCase()
  const list = text
    ? departments.value.filter((dept) => (dept.name || '').toLowerCase().includes(text))
    : [...departments.value]
  const time = (value) => parseDate(value)?.getTime() || 0
  if (sortBy.value === 'members') {
    list.sort((a, b) => memberCount(b.id) - memberCount(a.id) || time(b.updateTime) - time(a.updateTime))
  } else if (sortBy.value === 'name') {
    list.sort((a, b) => (a.name || '').localeCompare(b.name || '', 'zh-CN'))
  } else {
    list.sort((a, b) => time(b.updateTime) - time(a.updateTime) || Number(b.id) - Number(a.id))
  }
  return list
})

const hasKeyword = computed(() => Boolean(keyword.value.trim()))

async function load(silent = false) {
  if (!departments.value.length) loading.value = true
  loadError.value = ''
  const [deptResult, empResult] = await Promise.allSettled([
    fetchDepartments({ silent: true }),
    fetchAllEmployees({ silent: true })
  ])

  if (deptResult.status === 'fulfilled') {
    departments.value = deptResult.value || []
  } else {
    loadError.value = deptResult.reason?.message || '部门列表加载失败'
    if (!silent) ElMessage.error(loadError.value)
  }

  if (empResult.status === 'fulfilled') {
    employees.value = empResult.value || []
    empStatsFailed.value = false
  } else {
    employees.value = []
    empStatsFailed.value = true
  }

  loading.value = false
}

async function refresh() {
  refreshing.value = true
  await load(true)
  refreshing.value = false
}

/* ---------- 新增 / 编辑 ---------- */
const dialogVisible = ref(false)
const dialogMode = ref('create')
const editingId = ref(null)
const saving = ref(false)
const detailLoading = ref(false)
const formRef = ref(null)

const form = reactive({ id: null, name: '' })
const dialogTitle = computed(() => (dialogMode.value === 'edit' ? '编辑部门' : '新增部门'))

function validateName(rule, value, callback) {
  const name = (value || '').trim()
  if (!name) {
    callback(new Error('请输入部门名称'))
    return
  }
  if (name.length < 2 || name.length > 10) {
    callback(new Error('部门名称去除首尾空格后需为 2-10 位'))
    return
  }
  const duplicated = departments.value.some(
    (dept) =>
      dept.id !== editingId.value && (dept.name || '').toLowerCase() === name.toLowerCase()
  )
  if (duplicated) {
    callback(new Error('部门名称已存在'))
    return
  }
  callback()
}

const formRules = {
  name: [{ validator: validateName, trigger: ['blur', 'change'] }]
}

function resetForm() {
  form.id = null
  form.name = ''
  editingId.value = null
  nextTick(() => formRef.value?.clearValidate())
}

function openCreate() {
  dialogMode.value = 'create'
  resetForm()
  dialogVisible.value = true
}

async function openEdit(dept) {
  dialogMode.value = 'edit'
  editingId.value = dept.id
  form.id = dept.id
  form.name = dept.name || ''
  dialogVisible.value = true
  nextTick(() => formRef.value?.clearValidate())

  // 按接口约定通过 GET /depts/{id} 回显最新数据
  detailLoading.value = true
  try {
    const data = await fetchDepartment(dept.id)
    if (data && editingId.value === dept.id) {
      form.name = data.name || ''
    }
  } catch {
    dialogVisible.value = false
  } finally {
    detailLoading.value = false
  }
}

async function submitForm() {
  if (saving.value) return
  if (!formRef.value) return
  form.name = (form.name || '').trim()
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  saving.value = true
  try {
    if (dialogMode.value === 'edit') {
      await updateDepartment({ id: form.id, name: form.name })
      ElMessage.success('部门信息已更新')
    } else {
      await createDepartment({ name: form.name })
      ElMessage.success('部门已创建')
    }
    dialogVisible.value = false
    await load(true)
  } catch {
    // 错误提示已由请求层统一处理
  } finally {
    saving.value = false
  }
}

/* ---------- 删除 ---------- */
const deletingId = ref(null)

async function confirmDelete(dept) {
  if (deletingId.value) return
  const count = memberCount(dept.id)
  const description =
    count > 0
      ? `部门「${dept.name}」下还有 ${count} 名员工。删除后这些员工将变为“未分配部门”，其员工档案不会被删除。确定继续吗？`
      : `确定删除部门「${dept.name}」吗？此操作不可撤销。`
  try {
    await iosConfirm({
      title: '删除部门',
      message: description,
      confirmText: '确认删除',
      cancelText: '取消',
      tone: 'danger',
      icon: 'warning'
    })
  } catch {
    return
  }

  deletingId.value = dept.id
  try {
    await deleteDepartment(dept.id)
    ElMessage.success('部门已删除')
    await load(true)
  } catch {
    // 请求层已提示
  } finally {
    deletingId.value = null
  }
}

/* ---------- 路由动作 ---------- */
function handleRouteAction() {
  if (route.path !== '/departments') return
  if (route.query.action === 'create') {
    openCreate()
    router.replace({ path: '/departments' })
  }
}

function goEmployees() {
  router.push('/employees')
}

onMounted(() => {
  load()
  handleRouteAction()
})

watch(
  () => route.query.action,
  () => handleRouteAction()
)

onBeforeUnmount(() => {
  // 无需额外清理
})
</script>

<template>
  <div class="departments-page">
    <PageHeader title="部门管理" description="维护组织架构。删除部门不会删除员工，但相关员工将变为未分配部门。">
      <template #actions>
        <el-button :icon="Refresh" :loading="refreshing" @click="refresh">刷新</el-button>
        <el-button type="primary" :icon="Plus" @click="openCreate">新增部门</el-button>
      </template>
    </PageHeader>

    <!-- 组织概览 -->
    <section class="panel org-overview">
      <div class="overview-item">
        <span class="overview-icon overview-icon--indigo" aria-hidden="true">
          <el-icon :size="20"><OfficeBuilding /></el-icon>
        </span>
        <div>
          <strong>{{ formatNumber(summary.total) }}</strong>
          <span>部门总数</span>
        </div>
      </div>
      <div class="overview-divider" />
      <div class="overview-item">
        <span class="overview-icon overview-icon--emerald" aria-hidden="true">
          <el-icon :size="20"><UserFilled /></el-icon>
        </span>
        <div>
          <strong>{{ formatNumber(summary.assigned) }}</strong>
          <span>已分配部门的员工</span>
        </div>
      </div>
      <div class="overview-divider" />
      <div class="overview-item">
        <span class="overview-icon overview-icon--amber" aria-hidden="true">
          <el-icon :size="20"><User /></el-icon>
        </span>
        <div>
          <strong>{{ formatNumber(summary.unassigned) }}</strong>
          <span>未分配部门的员工</span>
        </div>
      </div>
      <div class="overview-divider overview-divider--wide" />
      <div class="overview-top">
        <span class="overview-top-label">成员最多的部门</span>
        <p class="overview-top-value">
          <template v-if="empStatsFailed">统计暂不可用</template>
          <template v-else-if="summary.top">{{ summary.top.name }} · {{ summary.top.count }} 人</template>
          <template v-else>暂无成员</template>
        </p>
      </div>
    </section>

    <!-- 工具条 -->
    <div class="toolbar">
      <div class="toolbar-search">
        <el-input
          v-model="keyword"
          placeholder="搜索部门名称"
          clearable
          :prefix-icon="Search"
          maxlength="20"
        />
      </div>
      <div class="toolbar-right">
        <el-select v-model="sortBy" class="sort-select" style="width: 150px">
          <template #prefix>
            <el-icon><Sort /></el-icon>
          </template>
          <el-option label="最近操作优先" value="updated" />
          <el-option label="成员数从多到少" value="members" />
          <el-option label="按名称排序" value="name" />
        </el-select>
        <span v-if="hasKeyword || sortBy !== 'updated'" class="toolbar-count">
          显示 {{ filteredDepartments.length }} / {{ departments.length }} 个部门
        </span>
      </div>
    </div>

    <div v-if="empStatsFailed && !loadError" class="notice-bar">
      <el-icon><WarningFilled /></el-icon>
      <span>员工成员统计加载失败，部门列表仍可正常使用。</span>
      <el-button link type="primary" @click="load(true)">重试</el-button>
    </div>

    <!-- 部门卡片 -->
    <div v-if="loading" class="dept-grid">
      <div v-for="n in 6" :key="n" class="skeleton-block dept-skeleton" />
    </div>

    <section v-else-if="loadError && !departments.length" class="panel">
      <ErrorState
        title="部门列表加载失败"
        :description="loadError"
        @retry="load()"
      />
    </section>

    <template v-else>
      <div v-if="filteredDepartments.length" class="dept-grid">
        <article v-for="dept in filteredDepartments" :key="dept.id" class="dept-card">
          <div class="dept-card-head">
            <span class="dept-mark" aria-hidden="true" :style="markStyle(dept.name)">{{ markText(dept.name) }}</span>
            <div class="dept-title">
              <h3 :title="dept.name">{{ dept.name }}</h3>
              <span class="dept-id">部门 ID · {{ dept.id }}</span>
            </div>
            <span v-if="memberCount(dept.id)" class="dept-badge">{{ memberCount(dept.id) }} 人</span>
          </div>

          <div class="dept-metrics">
            <div class="metric">
              <strong>{{ formatNumber(memberCount(dept.id)) }}</strong>
              <span>名成员</span>
            </div>
            <div class="metric">
              <strong>{{ memberShare(dept.id) }}%</strong>
              <span>人员占比</span>
            </div>
            <div class="metric metric--grow">
              <div
                class="share-track"
                role="progressbar"
                aria-valuemin="0"
                aria-valuemax="100"
                :aria-valuenow="memberShare(dept.id)"
                :aria-label="`${dept.name} 人员占比`"
              >
                <div class="share-fill" :style="{ width: `${Math.max(memberShare(dept.id), memberCount(dept.id) ? 4 : 0)}%` }" />
              </div>
            </div>
          </div>

          <div class="dept-meta">
            <p :title="formatDateTime(dept.createTime)">
              <el-icon><Clock /></el-icon>
              创建于 {{ formatDate(dept.createTime) }}
            </p>
            <p :title="formatDateTime(dept.updateTime)">
              <el-icon><RefreshRight /></el-icon>
              最后操作 {{ relativeTime(dept.updateTime) }}
            </p>
          </div>

          <div class="dept-actions">
            <el-button type="primary" plain :icon="Edit" @click="openEdit(dept)">编辑</el-button>
            <el-button
              type="danger"
              plain
              :icon="Delete"
              :loading="deletingId === dept.id"
              :disabled="Boolean(deletingId) && deletingId !== dept.id"
              @click="confirmDelete(dept)"
            >
              删除
            </el-button>
          </div>
        </article>
      </div>

      <section v-else class="panel empty-panel">
        <EmptyState
          v-if="hasKeyword"
          icon="Search"
          title="没有找到匹配的部门"
          :description="`没有名称包含「${keyword.trim()}」的部门，换个关键词试试。`"
        >
          <el-button @click="keyword = ''">清空搜索</el-button>
        </EmptyState>
        <EmptyState
          v-else
          icon="OfficeBuilding"
          title="还没有部门"
          description="创建第一个部门，开始搭建组织架构。"
        >
          <el-button type="primary" :icon="Plus" @click="openCreate">新增部门</el-button>
        </EmptyState>
      </section>

      <div v-if="departments.length && summary.unassigned > 0" class="unassigned-tip">
        <el-icon><InfoFilled /></el-icon>
        <span>有 {{ summary.unassigned }} 名员工尚未分配部门，</span>
        <el-button link type="primary" @click="goEmployees">前往员工管理分配</el-button>
      </div>
    </template>

    <!-- 新增 / 编辑部门 -->
    <IosModal
      v-model="dialogVisible"
      :title="dialogTitle"
      :width="680"
      :close-on-click-modal="false"
      :close-on-press-escape="!saving"
      @closed="resetForm"
    >
      <div v-loading="detailLoading" class="dept-form">
        <p class="ios-form-intro">
          {{
            dialogMode === 'edit'
              ? '修改部门名称并保存。保存后部门成员与历史操作记录保持不变。'
              : '填写部门名称并保存。创建后即可在员工管理中为成员分配该部门。'
          }}
        </p>
        <el-form
          ref="formRef"
          :model="form"
          :rules="formRules"
          label-position="top"
          @submit.prevent="submitForm"
        >
          <section class="ios-form-group">
            <h3 class="ios-form-group__title">基本信息</h3>
            <div class="ios-form-card">
              <div class="ios-form-grid">
                <el-form-item class="ios-span-2" label="部门名称" prop="name">
                  <el-input
                    v-model="form.name"
                    placeholder="请输入部门名称，如：教研部"
                    maxlength="10"
                    show-word-limit
                    clearable
                    @keyup.enter="submitForm"
                  />
                </el-form-item>
              </div>
            </div>
          </section>
        </el-form>
        <div class="ios-note ios-note--info dept-form__note">
          <el-icon><InfoFilled /></el-icon>
          <span>名称去除首尾空格后需为 2-10 位，且不能与已有部门重名。</span>
        </div>
      </div>
      <template #footer>
        <div class="ios-modal-actions">
          <el-button @click="dialogVisible = false">取消</el-button>
          <el-button
            type="primary"
            :loading="saving"
            :disabled="detailLoading"
            @click="submitForm"
          >
            {{ dialogMode === 'edit' ? '保存修改' : '创建部门' }}
          </el-button>
        </div>
      </template>
    </IosModal>
  </div>
</template>

<style scoped>
.departments-page {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

/* ---------- 组织概览（iOS 分组统计卡） ---------- */
.org-overview {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 18px 20px;
  margin-bottom: 18px;
  padding: 18px 22px;
}

.overview-item {
  display: flex;
  align-items: center;
  gap: 12px;
  min-width: 0;
}

.overview-icon {
  display: grid;
  place-items: center;
  flex: 0 0 auto;
  width: 44px;
  height: 44px;
  border-radius: 14px;
  color: #fff;
  box-shadow:
    0 14px 24px -16px rgba(15, 23, 42, 0.55),
    inset 0 1px 0 rgba(255, 255, 255, 0.4);
}

.overview-icon--indigo {
  background: linear-gradient(145deg, #5aa9ff, #007aff);
}

.overview-icon--emerald {
  background: linear-gradient(145deg, #5fe08a, #2fbf55);
}

.overview-icon--amber {
  background: linear-gradient(145deg, #ffb44d, #ff9500);
}

.overview-item div {
  display: flex;
  flex-direction: column;
  min-width: 0;
  line-height: 1.28;
}

.overview-item strong {
  font-size: 22px;
  font-weight: 750;
  letter-spacing: -0.03em;
  color: var(--c-ink);
  font-variant-numeric: tabular-nums;
}

.overview-item span {
  margin-top: 2px;
  font-size: 12px;
  color: var(--c-text-2);
}

.overview-divider {
  width: 1px;
  height: 34px;
  background: rgba(60, 60, 67, 0.12);
}

.overview-top {
  display: flex;
  flex: 1;
  flex-direction: column;
  align-items: flex-end;
  gap: 4px;
  min-width: 160px;
  text-align: right;
}

.overview-top-label {
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.06em;
  color: var(--c-text-3);
}

.overview-top-value {
  font-size: 14px;
  font-weight: 650;
  color: var(--c-ink);
  font-variant-numeric: tabular-nums;
}

/* ---------- 工具条（玻璃胶囊） ---------- */
.toolbar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 16px;
  padding: 12px 14px;
  border: 1px solid var(--glass-border);
  border-radius: var(--radius-lg);
  background: var(--glass-bg);
  box-shadow: var(--glass-shadow), var(--glass-highlight);
  backdrop-filter: var(--glass-blur);
  -webkit-backdrop-filter: var(--glass-blur);
}

.toolbar-search {
  flex: 0 1 330px;
  min-width: 0;
}

.toolbar-right {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.toolbar-count {
  font-size: 12.5px;
  color: var(--c-text-2);
  white-space: nowrap;
  font-variant-numeric: tabular-nums;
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

/* ---------- 部门卡片（iOS 小组件） ---------- */
.dept-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(286px, 1fr));
  gap: 16px;
}

.dept-skeleton {
  height: 238px;
  border-radius: 24px;
}

.dept-card {
  position: relative;
  display: flex;
  flex-direction: column;
  min-width: 0;
  padding: 20px;
  border: 1px solid var(--glass-border);
  border-radius: 24px;
  background:
    radial-gradient(115% 85% at 100% 0%, rgba(0, 122, 255, 0.12), transparent 60%),
    var(--glass-bg);
  box-shadow: var(--glass-shadow), var(--glass-highlight);
  backdrop-filter: var(--glass-blur);
  -webkit-backdrop-filter: var(--glass-blur);
  transition:
    transform var(--dur-2) var(--ease-ios),
    box-shadow var(--dur-2) var(--ease-out),
    border-color var(--dur-2) var(--ease-out);
  /* backwards（而非 both）：动画结束后不持续占用 transform，保证卡片 hover 上浮生效 */
  animation: ios-rise-in 0.46s var(--ease-ios) backwards;
}

@media (hover: hover) {
  .dept-card:hover {
    transform: translateY(-3px);
    border-color: rgba(255, 255, 255, 0.92);
    box-shadow:
      0 2px 2px rgba(15, 23, 42, 0.03),
      0 26px 60px -30px rgba(15, 23, 42, 0.42),
      var(--glass-highlight);
  }
}

.dept-card:focus-within {
  border-color: rgba(0, 122, 255, 0.32);
}

.dept-card-head {
  display: flex;
  align-items: center;
  gap: 12px;
}

.dept-mark {
  display: grid;
  place-items: center;
  flex: 0 0 auto;
  width: 48px;
  height: 48px;
  border-radius: 16px;
  color: #fff;
  font-size: 19px;
  font-weight: 750;
  box-shadow:
    0 16px 28px -16px rgba(15, 23, 42, 0.55),
    inset 0 1px 0 rgba(255, 255, 255, 0.35);
}

.dept-title {
  flex: 1;
  min-width: 0;
  line-height: 1.32;
}

.dept-title h3 {
  font-size: 15.5px;
  font-weight: 700;
  letter-spacing: -0.015em;
  color: var(--c-ink);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.dept-id {
  margin-top: 2px;
  font-size: 11.5px;
  color: var(--c-text-3);
  font-variant-numeric: tabular-nums;
}

.dept-badge {
  flex: 0 0 auto;
  padding: 4px 10px;
  border-radius: 999px;
  background: linear-gradient(135deg, rgba(0, 122, 255, 0.16), rgba(88, 86, 214, 0.12));
  color: var(--ios-blue-active);
  font-size: 12px;
  font-weight: 650;
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.dept-metrics {
  display: flex;
  align-items: flex-end;
  gap: 18px;
  margin-top: 18px;
}

.metric {
  display: flex;
  flex-direction: column;
  line-height: 1.2;
}

.metric strong {
  font-size: 23px;
  font-weight: 750;
  letter-spacing: -0.03em;
  color: var(--c-ink);
  font-variant-numeric: tabular-nums;
}

.metric span {
  margin-top: 3px;
  font-size: 11.5px;
  color: var(--c-text-2);
}

.metric--grow {
  flex: 1;
  align-self: center;
  min-width: 40px;
}

.share-track {
  height: 7px;
  border-radius: 999px;
  background: rgba(120, 120, 128, 0.14);
  box-shadow: inset 0 1px 2px rgba(15, 23, 42, 0.05);
  overflow: hidden;
}

.share-fill {
  height: 100%;
  border-radius: inherit;
  background: linear-gradient(90deg, #5aa9ff 0%, #007aff 58%, #0062cc 100%);
  box-shadow: 0 4px 10px -4px rgba(0, 122, 255, 0.55);
  transition: width var(--dur-4) var(--ease-ios);
}

.dept-meta {
  display: flex;
  flex-direction: column;
  gap: 6px;
  margin-top: 16px;
  padding: 12px 0;
  border-top: 1px solid rgba(60, 60, 67, 0.08);
  border-bottom: 1px solid rgba(60, 60, 67, 0.08);
}

.dept-meta p {
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 12px;
  color: var(--c-text-2);
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.dept-meta .el-icon {
  flex: 0 0 auto;
  color: rgba(60, 60, 67, 0.36);
}

.dept-actions {
  display: flex;
  gap: 8px;
  margin-top: 14px;
}

.dept-actions :deep(.el-button) {
  flex: 1;
  margin-left: 0;
  height: 38px;
  border-radius: 13px;
}

.empty-panel {
  padding: 8px;
}

.unassigned-tip {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px;
  margin-top: 16px;
  padding: 10px 16px;
  border: 1px solid rgba(0, 122, 255, 0.18);
  border-radius: var(--radius-md);
  background: rgba(0, 122, 255, 0.08);
  font-size: 12.5px;
  color: var(--c-text-2);
}

.unassigned-tip .el-icon {
  color: var(--ios-blue);
  margin-right: 4px;
}

.unassigned-tip .el-button {
  padding-left: 0;
  padding-right: 0;
}

/* ---------- 新增 / 编辑部门弹窗 ---------- */
.dept-form {
  min-width: 0;
}

.dept-form .ios-form-intro {
  margin-bottom: 14px;
}

.dept-form__note {
  margin-bottom: 0;
}

/* ---------- 响应式 ---------- */
@media (max-width: 900px) {
  .org-overview {
    gap: 14px 20px;
    padding: 18px;
  }

  .overview-divider--wide {
    display: none;
  }

  .overview-top {
    flex: 1 1 100%;
    align-items: flex-start;
    padding-top: 12px;
    border-top: 1px solid rgba(60, 60, 67, 0.08);
    text-align: left;
  }
}

@media (max-width: 640px) {
  .org-overview {
    gap: 12px 14px;
    padding: 16px;
  }

  .overview-divider {
    display: none;
  }

  .overview-item {
    flex: 1 1 40%;
  }

  .overview-icon {
    width: 40px;
    height: 40px;
    border-radius: 12px;
  }

  .overview-item strong {
    font-size: 20px;
  }

  .toolbar {
    padding: 12px;
    border-radius: var(--radius-md);
  }

  .toolbar-search {
    flex: 1 1 100%;
  }

  .toolbar-right {
    width: 100%;
    justify-content: space-between;
  }

  .dept-grid {
    grid-template-columns: minmax(0, 1fr);
    gap: 14px;
  }

  .dept-card {
    padding: 18px;
    border-radius: 22px;
  }

  .dept-actions :deep(.el-button) {
    height: 40px;
  }
}

/* ---------- 无 backdrop-filter 回退 ---------- */
@supports not ((backdrop-filter: blur(1px)) or (-webkit-backdrop-filter: blur(1px))) {
  .toolbar,
  .dept-card {
    background: rgba(255, 255, 255, 0.94);
  }
}
</style>
