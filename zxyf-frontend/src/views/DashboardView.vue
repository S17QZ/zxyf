<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ArrowRight, OfficeBuilding, Plus } from '@element-plus/icons-vue'

import { fetchHealth } from '@/api/health'
import { fetchAllEmployees } from '@/api/emp'
import { fetchDepartments } from '@/api/dept'
import { formatNumber, formatSalary, formatToday, parseDate, relativeTime } from '@/utils/format'
import { authState } from '@/utils/auth'
import { JOB_COLORS, resolveJobLabel, resolveJobTone } from '@/constants'

import PageHeader from '@/components/PageHeader.vue'
import GeometryArtwork from '@/components/GeometryArtwork.vue'
import StatCard from '@/components/StatCard.vue'
import EmployeeAvatar from '@/components/EmployeeAvatar.vue'
import EmptyState from '@/components/EmptyState.vue'
import ErrorState from '@/components/ErrorState.vue'

const router = useRouter()

const loading = ref(true)
const loadError = ref('')
const partialError = ref(false)

const health = ref(null)
const employees = ref([])
const departments = ref([])

async function load() {
  loading.value = true
  loadError.value = ''
  partialError.value = false

  const [healthResult, empResult, deptResult] = await Promise.allSettled([
    fetchHealth({ silent: true }),
    fetchAllEmployees({ silent: true }),
    fetchDepartments({ silent: true })
  ])

  health.value = healthResult.status === 'fulfilled' ? healthResult.value : null

  if (empResult.status === 'fulfilled') {
    employees.value = empResult.value || []
  } else {
    employees.value = []
  }
  if (deptResult.status === 'fulfilled') {
    departments.value = deptResult.value || []
  } else {
    departments.value = []
  }

  const empFailed = empResult.status === 'rejected'
  const deptFailed = deptResult.status === 'rejected'
  partialError.value = (empFailed || deptFailed) && !(empFailed && deptFailed)
  if (empFailed && deptFailed) {
    loadError.value = '无法获取员工与部门数据，请确认后端服务已启动'
  }

  loading.value = false
}

onMounted(load)

/* ---------- 概览数据 ---------- */
const online = computed(() => health.value?.status === 'UP')
const greeting = computed(() => {
  const hour = new Date().getHours()
  if (hour < 6) return '夜深了'
  if (hour < 12) return '上午好'
  if (hour < 14) return '中午好'
  if (hour < 18) return '下午好'
  return '晚上好'
})
const currentName = computed(
  () => authState.user?.name || authState.user?.username || '管理员'
)
const today = formatToday()
const statusLine = computed(() => {
  if (online.value) return '服务运行中 · 数据库已连接'
  if (health.value) return '服务响应异常'
  return '服务未连接 · 请启动后端'
})

const empCount = computed(() => health.value?.empCount ?? employees.value.length)
const deptCount = computed(() => health.value?.departmentCount ?? departments.value.length)

const salarySummary = computed(() => {
  const values = employees.value
    .map((item) => Number(item.salary))
    .filter((value) => Number.isFinite(value) && value > 0)
  if (!values.length) return { average: null, count: 0 }
  return {
    average: values.reduce((sum, value) => sum + value, 0) / values.length,
    count: values.length
  }
})

const stats = computed(() => [
  {
    label: '员工总数',
    value: formatNumber(empCount.value),
    hint: '在册员工总人数',
    icon: 'UserFilled',
    tone: 'indigo'
  },
  {
    label: '部门数量',
    value: formatNumber(deptCount.value),
    hint: '当前组织部门数',
    icon: 'OfficeBuilding',
    tone: 'sky'
  },
  {
    label: '平均薪资',
    value: salarySummary.value.average == null ? '—' : formatSalary(Math.round(salarySummary.value.average)),
    hint:
      salarySummary.value.count > 0
        ? `基于 ${salarySummary.value.count} 名有薪资记录的员工`
        : '暂无薪资记录',
    icon: 'Money',
    tone: 'emerald'
  },
  {
    label: '工作经历',
    value: health.value ? formatNumber(health.value.empWorkExperienceCount) : '—',
    hint: '员工累计工作经历条数',
    icon: 'Briefcase',
    tone: 'amber'
  }
])

/* ---------- 职位分布（环形图） ---------- */
const EXTRA_COLORS = [
  'var(--ios-pink)',
  'var(--ios-green)',
  'var(--ios-yellow)',
  'var(--ios-blue)',
  'var(--ios-purple)',
  'var(--ios-red)',
  'var(--ios-teal)',
  'var(--ios-orange)'
]
const OTHER_COLOR = '#8e8e93'
const MAX_JOB_SEGMENTS = 8

const jobStats = computed(() => {
  // 标准职位按职位编码归类，历史非标准职位按其 position 文本归类
  const grouped = new Map()
  for (const emp of employees.value) {
    const label = resolveJobLabel(emp) || '未设置职位'
    let entry = grouped.get(label)
    if (!entry) {
      entry = { label, job: emp.job && JOB_COLORS[emp.job] ? emp.job : null, count: 0 }
      grouped.set(label, entry)
    }
    entry.count += 1
  }
  const total = employees.value.length
  const sorted = [...grouped.values()].sort((a, b) => b.count - a.count || a.label.localeCompare(b.label, 'zh-CN'))
  const extras = sorted.filter((item) => !item.job)
  const extrasWithColor = new Map()
  let paletteIndex = 0
  for (const item of extras) {
    extrasWithColor.set(item.label, EXTRA_COLORS[paletteIndex % EXTRA_COLORS.length])
    paletteIndex += 1
  }
  let items = sorted.map((item) => ({
    label: item.label,
    count: item.count,
    color: item.job ? JOB_COLORS[item.job] : extrasWithColor.get(item.label)
  }))
  if (items.length > MAX_JOB_SEGMENTS) {
    const head = items.slice(0, MAX_JOB_SEGMENTS)
    const restCount = items.slice(MAX_JOB_SEGMENTS).reduce((sum, item) => sum + item.count, 0)
    items = [...head, { label: '其他职位', count: restCount, color: OTHER_COLOR }]
  }
  return items.map((item) => ({
    ...item,
    value: item.label,
    percent: total ? (item.count / total) * 100 : 0
  }))
})

const ringStyle = computed(() => {
  const items = jobStats.value
  const total = items.reduce((sum, item) => sum + item.count, 0)
  if (!total) return { background: 'rgba(120, 120, 128, 0.14)' }
  let passed = 0
  const segments = items.map((item) => {
    const start = (passed / total) * 360
    passed += item.count
    const end = (passed / total) * 360
    return `${item.color} ${start}deg ${end}deg`
  })
  return { background: `conic-gradient(${segments.join(', ')})` }
})

/* ---------- 部门人员分布 ---------- */
const deptStats = computed(() => {
  const counts = new Map()
  for (const emp of employees.value) {
    if (emp.deptId !== null && emp.deptId !== undefined) {
      counts.set(emp.deptId, (counts.get(emp.deptId) || 0) + 1)
    }
  }
  const total = employees.value.length || 1
  const rows = departments.value.map((dept) => ({
    id: dept.id,
    name: dept.name,
    count: counts.get(dept.id) || 0
  }))
  const max = Math.max(1, ...rows.map((row) => row.count))
  return rows
    .sort((a, b) => b.count - a.count || a.id - b.id)
    .map((row) => ({
      ...row,
      width: row.count ? Math.max((row.count / max) * 100, 5) : 0,
      percent: (row.count / total) * 100
    }))
})

/* ---------- 最近更新的员工 ---------- */
const recentEmployees = computed(() => {
  const time = (value) => parseDate(value)?.getTime() || 0
  return [...employees.value].sort((a, b) => time(b.updateTime) - time(a.updateTime)).slice(0, 5)
})

/* ---------- 交互 ---------- */
function openCreateEmployee() {
  router.push({ path: '/employees', query: { action: 'create' } })
}

function openCreateDepartment() {
  router.push({ path: '/departments', query: { action: 'create' } })
}

function editEmployee(row) {
  router.push({ path: '/employees', query: { action: 'edit', id: row.id } })
}

function goDepartments() {
  router.push('/departments')
}
</script>

<template>
  <div class="dashboard">
    <template v-if="loading">
      <div class="skeleton-block hero-skeleton" />
      <div class="stats-grid">
        <div v-for="n in 4" :key="n" class="skeleton-block stat-skeleton" />
      </div>
      <div class="dashboard-grid">
        <div class="skeleton-block panel-skeleton" />
        <div class="skeleton-block panel-skeleton" />
      </div>
    </template>

    <div v-else-if="loadError" class="panel error-wrap">
      <ErrorState :description="loadError" @retry="load" />
    </div>

    <template v-else>
      <div v-if="partialError" class="notice-bar">
        <el-icon><WarningFilled /></el-icon>
        <span>部分数据加载失败，页面内容可能不完整。</span>
        <el-button link type="primary" @click="load">重新加载</el-button>
      </div>

      <section class="hero">
        <div class="hero-art" aria-hidden="true"><GeometryArtwork /></div>
        <div class="hero-copy">
          <p class="hero-eyebrow">工作台 · 数据概览</p>
          <h1>{{ greeting }}，{{ currentName }}</h1>
          <p class="hero-desc">
            这里是今天的人事数据概览。快速了解员工与部门情况，或从添加一位新同事开始。
          </p>
          <div class="hero-actions">
            <el-button class="hero-btn-primary" size="large" :icon="Plus" @click="openCreateEmployee">
              添加员工
            </el-button>
            <el-button class="hero-btn-ghost" size="large" :icon="OfficeBuilding" @click="openCreateDepartment">
              新增部门
            </el-button>
          </div>
        </div>

        <div class="hero-side">
          <p class="hero-date">{{ today }}</p>
          <div class="hero-status" :class="{ online }">
            <span class="pulse-dot" />
            {{ statusLine }}
          </div>
          <div class="hero-mini">
            <div>
              <strong>{{ formatNumber(empCount) }}</strong>
              <span>员工</span>
            </div>
            <i />
            <div>
              <strong>{{ formatNumber(deptCount) }}</strong>
              <span>部门</span>
            </div>
            <i />
            <div>
              <strong>{{ health ? formatNumber(health.empWorkExperienceCount) : '—' }}</strong>
              <span>经历</span>
            </div>
          </div>
        </div>
      </section>

      <div class="stats-grid">
        <StatCard
          v-for="item in stats"
          :key="item.label"
          :label="item.label"
          :value="item.value"
          :hint="item.hint"
          :icon="item.icon"
          :tone="item.tone"
        />
      </div>

      <div class="dashboard-grid">
        <section class="panel chart-panel">
          <div class="panel-head">
            <div>
              <h2>职位分布</h2>
              <p>按员工当前职位统计</p>
            </div>
            <span class="panel-extra">共 {{ formatNumber(empCount) }} 人</span>
          </div>

          <div v-if="jobStats.length" class="chart-body">
            <div class="donut" :style="ringStyle">
              <div class="donut-hole">
                <strong>{{ formatNumber(employees.length) }}</strong>
                <span>员工总数</span>
              </div>
            </div>
            <ul class="legend">
              <li v-for="item in jobStats" :key="item.value" class="legend-item">
                <span class="legend-dot" :style="{ background: item.color }" />
                <span class="legend-name">{{ item.label }}</span>
                <span class="legend-count">{{ item.count }}</span>
                <span class="legend-percent">{{ item.percent.toFixed(1) }}%</span>
              </li>
            </ul>
          </div>
          <EmptyState
            v-else
            icon="PieChart"
            title="暂无员工数据"
            description="添加员工后，这里会展示职位分布情况。"
          />
        </section>

        <section class="panel dept-panel">
          <div class="panel-head">
            <div>
              <h2>部门人员分布</h2>
              <p>各部门员工人数与占比</p>
            </div>
            <span class="panel-extra">{{ formatNumber(deptCount) }} 个部门</span>
          </div>

          <div v-if="deptStats.length" class="dept-list">
            <div v-for="row in deptStats.slice(0, 6)" :key="row.id" class="dept-row">
              <span class="dept-name" :title="row.name">{{ row.name }}</span>
              <div class="bar-track">
                <div class="bar-fill" :style="{ '--bar-scale': row.width / 100 }" />
              </div>
              <span class="dept-count">
                {{ row.count }} 人<em>{{ row.percent.toFixed(0) }}%</em>
              </span>
            </div>
            <div v-if="deptStats.length > 6" class="dept-more">
              <span>仅显示成员数前 6 的部门</span>
              <el-button link type="primary" @click="goDepartments">查看全部部门</el-button>
            </div>
          </div>
          <EmptyState
            v-else
            icon="OfficeBuilding"
            title="暂无部门数据"
            description="创建部门后，这里会展示人员分布情况。"
          >
            <el-button type="primary" :icon="Plus" @click="openCreateDepartment">新增部门</el-button>
          </EmptyState>
        </section>

        <section class="panel recent-panel">
          <div class="panel-head">
            <div>
              <h2>最近更新的员工</h2>
              <p>按最后操作时间排序，点击可快速编辑</p>
            </div>
            <el-button link type="primary" @click="router.push('/employees')">
              查看全部
              <el-icon class="link-icon"><ArrowRight /></el-icon>
            </el-button>
          </div>

          <div v-if="recentEmployees.length" class="recent-list">
            <button
              v-for="emp in recentEmployees"
              :key="emp.id"
              type="button"
              class="recent-row"
              @click="editEmployee(emp)"
            >
              <EmployeeAvatar :name="emp.name" :src="emp.image" :size="38" />
              <span class="recent-main">
                <span class="recent-name">
                  {{ emp.name }}
                  <em>@{{ emp.username }}</em>
                </span>
                <span class="recent-sub">
                  {{ resolveJobLabel(emp) || '未设置职位' }} · {{ emp.deptName || '未分配部门' }}
                </span>
              </span>
              <span class="soft-tag recent-tag" :data-tone="resolveJobTone(emp)">
                {{ resolveJobLabel(emp) || '未设置' }}
              </span>
              <span class="recent-time">{{ relativeTime(emp.updateTime) }}</span>
              <el-icon class="recent-arrow"><ArrowRight /></el-icon>
            </button>
          </div>
          <EmptyState
            v-else
            icon="User"
            title="还没有员工"
            description="添加第一位员工，开始搭建团队档案。"
          >
            <el-button type="primary" :icon="Plus" @click="openCreateEmployee">添加员工</el-button>
          </EmptyState>
        </section>
      </div>
    </template>
  </div>
</template>

<style scoped>
.dashboard {
  width: 100%;
  min-width: 0;
}

/* ---------- 骨架 ---------- */
.hero-skeleton {
  height: 258px;
  margin-bottom: 18px;
  border-radius: var(--radius-xl);
}

.stat-skeleton {
  height: 146px;
}

.panel-skeleton {
  height: 320px;
}

/* ---------- 提示条 ---------- */
.notice-bar {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 16px;
  padding: 10px 14px;
  border: 1px solid rgba(255, 149, 0, 0.26);
  border-radius: 16px;
  background: rgba(255, 246, 230, 0.78);
  box-shadow: 0 12px 28px -24px rgba(180, 100, 0, 0.4);
  backdrop-filter: blur(18px) saturate(160%);
  -webkit-backdrop-filter: blur(18px) saturate(160%);
  font-size: 13px;
  line-height: 1.5;
  color: #9a5b00;
}

.notice-bar .el-icon {
  flex: 0 0 auto;
  font-size: 16px;
  color: var(--ios-orange);
}

.notice-bar .el-button {
  flex: 0 0 auto;
  margin-left: auto;
}

/* ---------- Hero ---------- */
.hero {
  position: relative;
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto 286px;
  grid-template-areas: 'copy art side';
  align-items: center;
  gap: 22px;
  margin-bottom: 18px;
  padding: 34px 34px 32px;
  overflow: hidden;
  color: var(--c-ink);
  border: 1px solid rgba(255, 255, 255, 0.78);
  border-radius: 30px;
  background:
    radial-gradient(120% 150% at 0% 0%, rgba(0, 122, 255, 0.15), transparent 56%),
    radial-gradient(90% 120% at 100% 100%, rgba(175, 82, 222, 0.12), transparent 58%),
    linear-gradient(150deg, rgba(255, 255, 255, 0.88), rgba(255, 255, 255, 0.56));
  box-shadow:
    0 1px 1px rgba(15, 23, 42, 0.03),
    0 30px 70px -40px rgba(15, 23, 42, 0.44),
    inset 0 1px 0 rgba(255, 255, 255, 0.92);
  backdrop-filter: blur(30px) saturate(180%);
  -webkit-backdrop-filter: blur(30px) saturate(180%);
}

.hero::before,
.hero::after {
  content: '';
  position: absolute;
  border-radius: 50%;
  pointer-events: none;
}

.hero::before {
  top: -150px;
  left: 24%;
  width: 340px;
  height: 340px;
  background: radial-gradient(circle at 50% 50%, rgba(0, 122, 255, 0.26), transparent 68%);
  filter: blur(6px);
}

.hero::after {
  right: 6%;
  bottom: -190px;
  width: 380px;
  height: 380px;
  background: radial-gradient(circle at 50% 50%, rgba(255, 45, 85, 0.14), transparent 68%);
  filter: blur(8px);
}

.hero-art {
  grid-area: art;
  position: relative;
  z-index: 1;
  justify-self: center;
  width: clamp(140px, 13vw, 200px);
  max-width: 100%;
  pointer-events: none;
  animation: hero-art-float 10s ease-in-out infinite alternate;
}

@keyframes hero-art-float {
  from {
    transform: translateY(5px);
  }
  to {
    transform: translateY(-5px);
  }
}

.hero-copy {
  grid-area: copy;
  position: relative;
  z-index: 1;
  min-width: 0;
  max-width: 640px;
}

.hero-eyebrow {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 5px 11px;
  border: 1px solid rgba(255, 255, 255, 0.78);
  border-radius: 999px;
  background: rgba(0, 122, 255, 0.1);
  font-size: 12px;
  font-weight: 650;
  letter-spacing: 0.03em;
  color: var(--ios-blue);
}

.hero-eyebrow::before {
  content: '';
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--ios-blue);
  box-shadow: 0 0 0 3px rgba(0, 122, 255, 0.14);
}

.hero-copy h1 {
  margin-top: 14px;
  font-size: clamp(32px, 2.6vw, 36px);
  font-weight: 750;
  letter-spacing: -0.032em;
  line-height: 1.16;
  color: var(--c-ink);
  overflow-wrap: anywhere;
}

.hero-desc {
  max-width: 520px;
  margin-top: 12px;
  font-size: 14.5px;
  line-height: 1.68;
  color: var(--c-text-2);
}

.hero-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 22px;
}

.hero-actions :deep(.el-button + .el-button) {
  margin-left: 0;
}

.hero-actions :deep(.el-button) {
  height: 46px;
  min-height: 46px;
  padding: 0 22px;
  border-radius: 999px;
  font-size: 14.5px;
  font-weight: 650;
  letter-spacing: -0.01em;
}

.hero-btn-primary {
  border: none;
  background: linear-gradient(150deg, #3d9bff 0%, #007aff 60%, #0062cc 100%);
  color: #fff;
  box-shadow:
    0 14px 28px -14px rgba(0, 122, 255, 0.8),
    inset 0 1px 0 rgba(255, 255, 255, 0.38);
}

.hero-btn-primary:hover,
.hero-btn-primary:focus {
  background: linear-gradient(150deg, #4da3ff 0%, #0a84ff 60%, #006fe6 100%);
  color: #fff;
}

.hero-btn-ghost {
  border: 1px solid rgba(255, 255, 255, 0.82);
  background: rgba(255, 255, 255, 0.58);
  color: var(--c-ink);
  box-shadow:
    0 12px 26px -20px rgba(15, 23, 42, 0.45),
    inset 0 1px 0 rgba(255, 255, 255, 0.9);
  backdrop-filter: blur(18px) saturate(160%);
  -webkit-backdrop-filter: blur(18px) saturate(160%);
}

.hero-btn-ghost:hover,
.hero-btn-ghost:focus {
  border-color: rgba(255, 255, 255, 0.95);
  background: rgba(255, 255, 255, 0.82);
  color: var(--c-ink);
}

.hero-side {
  grid-area: side;
  position: relative;
  z-index: 1;
  display: flex;
  flex-direction: column;
  gap: 12px;
  min-width: 0;
  padding: 18px;
  border: 1px solid rgba(255, 255, 255, 0.8);
  border-radius: 22px;
  background: linear-gradient(160deg, rgba(255, 255, 255, 0.8), rgba(255, 255, 255, 0.56));
  box-shadow:
    0 20px 44px -32px rgba(15, 23, 42, 0.42),
    inset 0 1px 0 rgba(255, 255, 255, 0.92);
  backdrop-filter: blur(24px) saturate(180%);
  -webkit-backdrop-filter: blur(24px) saturate(180%);
}

.hero-date {
  padding: 0 2px;
  font-size: 12.5px;
  font-weight: 600;
  letter-spacing: 0.01em;
  color: var(--c-text-2);
  font-variant-numeric: tabular-nums;
}

.hero-status {
  display: inline-flex;
  align-items: center;
  align-self: flex-start;
  gap: 8px;
  max-width: 100%;
  padding: 7px 12px;
  border-radius: 999px;
  background: rgba(255, 59, 48, 0.1);
  font-size: 12.5px;
  font-weight: 650;
  line-height: 1.25;
  color: #c22f27;
}

.hero-status.online {
  background: rgba(52, 199, 89, 0.13);
  color: #1f8f3d;
}

.pulse-dot {
  flex: 0 0 auto;
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: var(--ios-red);
  box-shadow: 0 0 0 4px rgba(255, 59, 48, 0.14);
}

.hero-status.online .pulse-dot {
  background: var(--ios-green);
  box-shadow: 0 0 0 4px rgba(52, 199, 89, 0.16);
  animation: ios-pulse 2.4s ease-out infinite;
}

.hero-mini {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto minmax(0, 1fr) auto minmax(0, 1fr);
  align-items: center;
  gap: 8px;
  margin-top: 2px;
  padding: 12px 10px;
  border: 1px solid rgba(255, 255, 255, 0.72);
  border-radius: 16px;
  background: rgba(255, 255, 255, 0.55);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.85);
}

.hero-mini div {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 1px;
  min-width: 0;
}

.hero-mini strong {
  font-size: 20px;
  font-weight: 750;
  line-height: 1.2;
  letter-spacing: -0.02em;
  font-variant-numeric: tabular-nums;
}

.hero-mini span {
  font-size: 11px;
  letter-spacing: 0.05em;
  color: var(--c-text-2);
  white-space: nowrap;
}

.hero-mini i {
  width: 1px;
  height: 26px;
  background: rgba(60, 60, 67, 0.12);
}

/* ---------- 统计卡 / 网格 ---------- */
.stats-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
  margin-bottom: 18px;
}

.stats-grid > * {
  min-width: 0;
}

.dashboard-grid {
  display: grid;
  grid-template-columns: minmax(0, 0.92fr) minmax(0, 1.08fr);
  gap: 18px;
  align-items: start;
}

.chart-panel,
.dept-panel,
.recent-panel {
  min-width: 0;
  padding: 22px 24px 20px;
  transition: transform var(--dur-3) var(--ease-ios);
}

@media (hover: hover) and (pointer: fine) {
  .chart-panel:hover,
  .dept-panel:hover,
  .recent-panel:hover {
    transform: translateY(-2px);
  }
}

.recent-panel {
  grid-column: 1 / -1;
}

.panel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  padding: 12px 16px;
  border: 1px solid rgba(255, 255, 255, 0.7);
  border-radius: var(--radius-lg);
  background: linear-gradient(160deg, rgba(255, 255, 255, 0.5), rgba(255, 255, 255, 0.28));
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.86);
}

.panel-head > div {
  min-width: 0;
}

.panel-head h2 {
  font-size: 17px;
  font-weight: 700;
  letter-spacing: -0.02em;
  line-height: 1.3;
  color: var(--c-ink);
}

.panel-head p {
  margin-top: 4px;
  font-size: 12.5px;
  color: var(--c-text-2);
}

.panel-extra {
  flex: 0 0 auto;
  padding: 5px 12px;
  border: 1px solid rgba(255, 255, 255, 0.8);
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.6);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.9);
  font-size: 12px;
  font-weight: 600;
  color: var(--c-text-2);
  white-space: nowrap;
  font-variant-numeric: tabular-nums;
}

.link-icon {
  margin-left: 2px;
}

/* ---------- 环形图 ---------- */
.chart-body {
  display: flex;
  align-items: center;
  gap: 26px;
  min-width: 0;
  padding: 22px 2px 8px;
}

.donut {
  position: relative;
  flex: 0 0 auto;
  width: 168px;
  height: 168px;
  border-radius: 50%;
  box-shadow: 0 18px 36px -22px rgba(0, 122, 255, 0.4);
}

.donut::after {
  content: '';
  position: absolute;
  inset: 0;
  border-radius: 50%;
  box-shadow: inset 0 0 0 1px rgba(255, 255, 255, 0.38);
  pointer-events: none;
}

.donut-hole {
  position: absolute;
  inset: 20px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 2px;
  border-radius: 50%;
  background: radial-gradient(120% 120% at 30% 20%, rgba(255, 255, 255, 0.98), rgba(255, 255, 255, 0.86));
  box-shadow:
    inset 0 0 0 1px rgba(255, 255, 255, 0.8),
    0 10px 24px -16px rgba(15, 23, 42, 0.35);
}

.donut-hole strong {
  font-size: 27px;
  font-weight: 750;
  line-height: 1.1;
  letter-spacing: -0.035em;
  color: var(--c-ink);
  font-variant-numeric: tabular-nums;
}

.donut-hole span {
  font-size: 11.5px;
  color: var(--c-text-2);
}

.legend {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 0;
  min-width: 0;
  margin: 0;
  padding: 0;
  list-style: none;
}

.legend-item {
  display: flex;
  align-items: center;
  gap: 8px;
  min-height: 28px;
  padding: 3px 6px;
  border-radius: 10px;
  font-size: 13px;
  transition: background-color var(--dur-2) var(--ease-out);
}

.legend-item:hover {
  background: rgba(0, 122, 255, 0.055);
}

.legend-dot {
  flex: 0 0 auto;
  width: 9px;
  height: 9px;
  border-radius: 50%;
  box-shadow:
    0 0 0 2px rgba(255, 255, 255, 0.85),
    0 2px 5px -1px rgba(15, 23, 42, 0.2);
}

.legend-name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: #3a3a3c;
}

.legend-count {
  min-width: 22px;
  font-weight: 700;
  text-align: right;
  color: var(--c-ink);
  font-variant-numeric: tabular-nums;
}

.legend-percent {
  width: 50px;
  font-size: 12px;
  text-align: right;
  color: var(--c-text-3);
  font-variant-numeric: tabular-nums;
}

/* ---------- 部门分布 ---------- */
.dept-list {
  display: flex;
  flex-direction: column;
  padding-top: 10px;
}

.dept-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 8px;
  border-radius: 13px;
  transition: background-color var(--dur-2) var(--ease-out);
}

.dept-row:hover {
  background: rgba(0, 122, 255, 0.055);
}

.dept-name {
  flex: 0 0 auto;
  width: 86px;
  overflow: hidden;
  font-size: 13px;
  font-weight: 600;
  color: var(--c-text);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.bar-track {
  flex: 1;
  min-width: 30px;
  height: 8px;
  overflow: hidden;
  border-radius: 999px;
  background: rgba(120, 120, 128, 0.14);
  box-shadow: inset 0 1px 1px rgba(15, 23, 42, 0.04);
}

.bar-fill {
  width: 100%;
  height: 100%;
  border-radius: inherit;
  background: linear-gradient(90deg, #57a8ff 0%, var(--ios-blue) 55%, #0062cc 100%);
  transform-origin: left center;
  transform: scaleX(var(--bar-scale, 0));
  animation: dept-bar-grow 0.7s var(--ease-ios) both;
}

@keyframes dept-bar-grow {
  from {
    transform: scaleX(0);
  }
  to {
    transform: scaleX(var(--bar-scale, 0));
  }
}

.dept-count {
  flex: 0 0 auto;
  width: 96px;
  font-size: 12.5px;
  font-weight: 600;
  text-align: right;
  color: var(--c-text);
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.dept-count em {
  margin-left: 5px;
  font-style: normal;
  font-size: 12px;
  font-weight: 500;
  color: var(--c-text-3);
}

.dept-more {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-top: 8px;
  padding: 12px 8px 2px;
  border-top: 1px solid rgba(60, 60, 67, 0.08);
  font-size: 12px;
  color: var(--c-text-3);
}

.dept-more :deep(.el-button.is-link) {
  color: var(--ios-blue);
  font-weight: 650;
}

/* ---------- 最近更新 ---------- */
.recent-list {
  display: flex;
  flex-direction: column;
  gap: 2px;
  margin-top: 12px;
  padding: 4px;
  border: 1px solid rgba(255, 255, 255, 0.65);
  border-radius: 18px;
  background: rgba(255, 255, 255, 0.4);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.75);
}

.recent-row {
  position: relative;
  display: flex;
  align-items: center;
  gap: 12px;
  width: 100%;
  padding: 9px 10px;
  border: none;
  border-radius: 14px;
  background: transparent;
  color: inherit;
  font: inherit;
  text-align: left;
  cursor: pointer;
  transition:
    background-color var(--dur-2) var(--ease-out),
    transform var(--dur-1) var(--ease-out);
}

.recent-row:hover {
  background: rgba(0, 122, 255, 0.06);
}

.recent-row:active {
  transform: scale(0.992);
}

.recent-row:not(:last-child)::after {
  content: '';
  position: absolute;
  right: 10px;
  bottom: 0;
  left: 62px;
  height: 1px;
  background: rgba(60, 60, 67, 0.08);
  pointer-events: none;
}

.recent-main {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 1px;
  min-width: 0;
  line-height: 1.4;
}

.recent-name {
  overflow: hidden;
  font-size: 14px;
  font-weight: 600;
  color: var(--c-ink);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.recent-name em {
  margin-left: 6px;
  font-style: normal;
  font-size: 12px;
  font-weight: 500;
  color: var(--c-text-3);
}

.recent-sub {
  margin-top: 2px;
  overflow: hidden;
  font-size: 12px;
  color: var(--c-text-2);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.recent-tag {
  flex: 0 0 auto;
}

.recent-time {
  flex: 0 0 auto;
  width: 72px;
  font-size: 12px;
  text-align: right;
  color: var(--c-text-3);
  white-space: nowrap;
  font-variant-numeric: tabular-nums;
}

.recent-arrow {
  flex: 0 0 auto;
  color: var(--c-text-3);
  transition:
    transform var(--dur-2) var(--ease-out),
    color var(--dur-2) var(--ease-out);
}

.recent-row:hover .recent-arrow {
  color: var(--ios-blue);
  transform: translateX(2px);
}

.error-wrap {
  padding: 10px;
}

/* ---------- 响应式 ---------- */
@media (max-width: 1279px) {
  .hero {
    grid-template-columns: minmax(0, 1fr) 260px;
    grid-template-areas: 'copy side';
  }

  .hero-art {
    display: none;
  }
}

@media (max-width: 1180px) {
  .stats-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .dashboard-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}

@media (max-width: 900px) {
  .hero {
    grid-template-columns: minmax(0, 1fr);
    grid-template-areas:
      'copy'
      'side';
    align-items: stretch;
    gap: 18px;
    padding: 28px 24px;
  }

  .hero-copy {
    max-width: none;
  }

  .hero-side {
    width: 100%;
  }
}

@media (max-width: 640px) {
  .hero {
    gap: 16px;
    margin-bottom: 16px;
    padding: 22px 18px;
    border-radius: 26px;
  }

  .hero-copy h1 {
    margin-top: 12px;
    font-size: 32px;
  }

  .hero-desc {
    margin-top: 10px;
    font-size: 13.5px;
    line-height: 1.62;
  }

  .hero-actions {
    gap: 8px;
    margin-top: 18px;
  }

  .hero-actions :deep(.el-button) {
    height: 44px;
    min-height: 44px;
    padding: 0 16px;
    font-size: 14px;
  }

  .hero-side {
    gap: 10px;
    padding: 14px;
    border-radius: 20px;
  }

  .hero-mini {
    gap: 6px;
    padding: 10px 8px;
  }

  .hero-mini strong {
    font-size: 18px;
  }

  .stats-grid {
    gap: 12px;
    margin-bottom: 16px;
  }

  .dashboard-grid {
    gap: 16px;
  }

  .chart-panel,
  .dept-panel,
  .recent-panel {
    padding: 18px 16px;
  }

  .panel-head h2 {
    font-size: 16px;
  }

  .panel-head {
    padding: 10px 12px;
    border-radius: 18px;
  }

  .chart-body {
    flex-direction: column;
    gap: 18px;
    padding: 18px 0 4px;
  }

  .donut {
    width: 152px;
    height: 152px;
  }

  .donut-hole {
    inset: 18px;
  }

  .donut-hole strong {
    font-size: 25px;
  }

  .legend {
    width: 100%;
  }

  .dept-name {
    width: 72px;
  }

  .dept-count {
    width: 86px;
  }

  .recent-tag {
    display: none;
  }

  .recent-time {
    width: auto;
  }

  .recent-list {
    padding: 3px;
    border-radius: 16px;
  }

  .recent-row {
    gap: 10px;
    padding: 9px 8px;
  }

  .recent-row:not(:last-child)::after {
    left: 58px;
  }
}

@media (max-width: 420px) {
  .stats-grid {
    gap: 10px;
  }

  .hero {
    padding: 20px 16px;
  }
}
</style>
