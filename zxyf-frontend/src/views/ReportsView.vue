<script setup>
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Refresh } from '@element-plus/icons-vue'

import {
  fetchEmpGenderData,
  fetchEmpJobData,
  fetchStudentCountData,
  fetchStudentDegreeData
} from '@/api/report'
import { formatNumber } from '@/utils/format'

import PageHeader from '@/components/PageHeader.vue'
import BarChart from '@/components/BarChart.vue'
import EmptyState from '@/components/EmptyState.vue'
import ErrorState from '@/components/ErrorState.vue'

/*
 * 数据统计：按「员工信息统计」「学员信息统计」两类口径展示。
 * - 员工信息统计：分类概览（员工总数 / 男性员工 / 女性员工 / 有数据职位类别）+ 员工性别分布（环形）+ 员工职位分布（条形）；
 * - 学员信息统计：分类概览（学员总数 / 班级数量 / 有学员的班级 / 班级总人数）+ 学员学历分布 + 班级人数分布；
 * - Tab 与 URL query `?tab=employee|student` 双向同步（缺省为 employee），切换时只渲染当前分类内容，
 *   支持深链、浏览器前进后退与键盘左右方向键；
 * - 四块数据仍分别请求、分别展示加载 / 错误重试 / 空态，单块失败不影响其它图表；刷新按钮重新拉取全部四块；
 * - 不引入任何第三方图表库：性别用 CSS conic-gradient 环形图，职位用 CSS 条形图，
 *   学历与班级人数用纯 SVG 柱状图（组件 BarChart）。
 */
const route = useRoute()
const router = useRouter()

const TABS = [
  { key: 'employee', label: '员工信息统计', hint: '性别分布 · 职位分布', icon: 'UserFilled' },
  { key: 'student', label: '学员信息统计', hint: '学历分布 · 班级人数', icon: 'Reading' }
]

/** 当前分类：只识别 `?tab=student`，缺省或非法值一律回落到员工信息统计 */
const activeTab = computed(() => (route.query.tab === 'student' ? 'student' : 'employee'))

function switchTab(key) {
  if (key === activeTab.value) return
  router.push({ path: '/reports', query: { ...route.query, tab: key } })
}

/** 左右方向键在「员工信息统计 / 学员信息统计」之间切换并保持焦点（WAI-ARIA tabs 交互） */
function onTabKeydown(event) {
  if (event.key !== 'ArrowLeft' && event.key !== 'ArrowRight') return
  event.preventDefault()
  const currentIndex = TABS.findIndex((tab) => tab.key === activeTab.value)
  const step = event.key === 'ArrowRight' ? 1 : TABS.length - 1
  const next = TABS[(currentIndex + step) % TABS.length]
  switchTab(next.key)
  nextTick(() => {
    document.querySelector(`[data-tab="${next.key}"]`)?.focus()
  })
}

const loading = reactive({ gender: true, job: true, degree: true, clazz: true })
const errors = reactive({ gender: '', job: '', degree: '', clazz: '' })

const genderData = ref([])
const jobData = ref({ jobList: [], dataList: [] })
const degreeData = ref([])
const clazzData = ref({ clazzList: [], dataList: [] })

const refreshing = ref(false)

async function loadGender() {
  loading.gender = true
  errors.gender = ''
  try {
    const data = await fetchEmpGenderData({ silent: true })
    genderData.value = Array.isArray(data) ? data : []
  } catch (error) {
    genderData.value = []
    errors.gender = error?.message || '员工性别数据加载失败'
  } finally {
    loading.gender = false
  }
}

async function loadJob() {
  loading.job = true
  errors.job = ''
  try {
    const data = await fetchEmpJobData({ silent: true })
    jobData.value = {
      jobList: Array.isArray(data?.jobList) ? data.jobList : [],
      dataList: Array.isArray(data?.dataList) ? data.dataList : []
    }
  } catch (error) {
    jobData.value = { jobList: [], dataList: [] }
    errors.job = error?.message || '员工职位数据加载失败'
  } finally {
    loading.job = false
  }
}

async function loadDegree() {
  loading.degree = true
  errors.degree = ''
  try {
    const data = await fetchStudentDegreeData({ silent: true })
    degreeData.value = Array.isArray(data) ? data : []
  } catch (error) {
    degreeData.value = []
    errors.degree = error?.message || '学员学历数据加载失败'
  } finally {
    loading.degree = false
  }
}

async function loadClazz() {
  loading.clazz = true
  errors.clazz = ''
  try {
    const data = await fetchStudentCountData({ silent: true })
    clazzData.value = {
      clazzList: Array.isArray(data?.clazzList) ? data.clazzList : [],
      dataList: Array.isArray(data?.dataList) ? data.dataList : []
    }
  } catch (error) {
    clazzData.value = { clazzList: [], dataList: [] }
    errors.clazz = error?.message || '班级人数数据加载失败'
  } finally {
    loading.clazz = false
  }
}

async function loadAll() {
  await Promise.all([loadGender(), loadJob(), loadDegree(), loadClazz()])
}

async function refresh() {
  if (refreshing.value) return
  refreshing.value = true
  await loadAll()
  refreshing.value = false
}

onMounted(loadAll)

/* ---------- 员工性别（CSS 环形图） ---------- */
const GENDER_COLORS = { 男性员工: '#007aff', 女性员工: '#ff2d55' }
const GENDER_FALLBACK = ['#007aff', '#ff2d55', '#30b0c7', '#ff9500', '#af52de', '#5856d6']

const genderItems = computed(() => {
  const list = (genderData.value || []).map((item, index) => ({
    label: item?.name || '未知',
    value: Math.max(0, Number(item?.value) || 0),
    color: GENDER_COLORS[item?.name] || GENDER_FALLBACK[index % GENDER_FALLBACK.length]
  }))
  const total = list.reduce((sum, item) => sum + item.value, 0)
  return list.map((item) => ({
    ...item,
    percent: total ? (item.value / total) * 100 : 0
  }))
})

const genderTotal = computed(() => genderItems.value.reduce((sum, item) => sum + item.value, 0))
const genderEmpty = computed(() => genderTotal.value === 0)

const genderRingStyle = computed(() => {
  const total = genderTotal.value
  if (!total) return { background: 'rgba(120, 120, 128, 0.12)' }
  let passed = 0
  const segments = genderItems.value
    .filter((item) => item.value > 0)
    .map((item) => {
      const start = (passed / total) * 360
      passed += item.value
      const end = (passed / total) * 360
      return `${item.color} ${start}deg ${end}deg`
    })
  return { background: `conic-gradient(${segments.join(', ')})` }
})

/* ---------- 员工职位（CSS 横向条形图） ---------- */
const JOB_BAR_COLORS = {
  班主任: '#007aff',
  讲师: '#af52de',
  学工主管: '#ff9500',
  教研主管: '#34c759',
  咨询师: '#30b0c7',
  其他: '#8e8e93'
}
const JOB_FALLBACK = ['#007aff', '#af52de', '#ff9500', '#34c759', '#30b0c7', '#5856d6', '#ff2d55', '#ffcc00']

const jobItems = computed(() => {
  const jobList = jobData.value?.jobList || []
  const dataList = jobData.value?.dataList || []
  const rows = jobList.map((label, index) => ({
    label: label || '其他',
    value: Math.max(0, Number(dataList[index]) || 0),
    color: JOB_BAR_COLORS[label] || JOB_FALLBACK[index % JOB_FALLBACK.length]
  }))
  const total = rows.reduce((sum, item) => sum + item.value, 0)
  const max = Math.max(1, ...rows.map((item) => item.value))
  return rows.map((item) => ({
    ...item,
    percent: total ? (item.value / total) * 100 : 0,
    width: item.value ? Math.max((item.value / max) * 100, 6) : 0
  }))
})

const jobTotal = computed(() => jobItems.value.reduce((sum, item) => sum + item.value, 0))
const jobEmpty = computed(() => jobItems.value.length === 0 || jobTotal.value === 0)

/* ---------- 学员学历（SVG 柱状图） ---------- */
const DEGREE_BAR_COLORS = {
  初中: '#8e8e93',
  高中: '#30b0c7',
  大专: '#5856d6',
  本科: '#007aff',
  硕士: '#af52de',
  博士: '#ff9500',
  其他: '#c7c7cc'
}
const DEGREE_FALLBACK = ['#007aff', '#af52de', '#ff9500', '#34c759', '#30b0c7', '#5856d6', '#ff2d55', '#ffcc00']

const degreeItems = computed(() =>
  (degreeData.value || []).map((item, index) => ({
    label: item?.name || '其他',
    value: Math.max(0, Number(item?.value) || 0),
    color: DEGREE_BAR_COLORS[item?.name] || DEGREE_FALLBACK[index % DEGREE_FALLBACK.length]
  }))
)

const degreeTotal = computed(() => degreeItems.value.reduce((sum, item) => sum + item.value, 0))
const degreeEmpty = computed(() => degreeTotal.value === 0)

/* ---------- 班级人数（SVG 柱状图） ---------- */
const CLASS_BAR_COLORS = [
  '#007aff',
  '#af52de',
  '#ff9500',
  '#34c759',
  '#30b0c7',
  '#5856d6',
  '#ff2d55',
  '#ffcc00'
]

const classItems = computed(() => {
  const clazzList = clazzData.value?.clazzList || []
  const dataList = clazzData.value?.dataList || []
  return clazzList.map((name, index) => ({
    label: name || '未命名班级',
    value: Math.max(0, Number(dataList[index]) || 0),
    color: CLASS_BAR_COLORS[index % CLASS_BAR_COLORS.length]
  }))
})

const classTotal = computed(() => classItems.value.reduce((sum, item) => sum + item.value, 0))
const classEmpty = computed(() => classItems.value.length === 0)

/* ---------- 分类概览条（由对应分类的接口数据推导；对应数据块加载中/失败时显示 —） ---------- */
const employeeSummary = computed(() => {
  const genderReady = !loading.gender && !errors.gender
  const jobReady = !loading.job && !errors.job
  const genderCount = (name) => genderItems.value.find((item) => item.label === name)?.value ?? 0
  return [
    {
      label: '员工总数',
      value: genderReady ? genderTotal.value : null,
      hint: '性别统计合计',
      icon: 'UserFilled',
      tone: 'blue'
    },
    { label: '男性员工', value: genderReady ? genderCount('男性员工') : null, hint: '性别为男', icon: 'Male', tone: 'teal' },
    { label: '女性员工', value: genderReady ? genderCount('女性员工') : null, hint: '性别为女', icon: 'Female', tone: 'pink' },
    {
      label: '有数据职位类别',
      value: jobReady ? jobItems.value.filter((item) => item.value > 0).length : null,
      hint: '职位人数 > 0',
      icon: 'Briefcase',
      tone: 'purple'
    }
  ]
})

const studentSummary = computed(() => {
  const degreeReady = !loading.degree && !errors.degree
  const clazzReady = !loading.clazz && !errors.clazz
  return [
    { label: '学员总数', value: degreeReady ? degreeTotal.value : null, hint: '学历统计合计', icon: 'Reading', tone: 'blue' },
    { label: '班级数量', value: clazzReady ? classItems.value.length : null, hint: '含 0 人班级', icon: 'School', tone: 'indigo' },
    {
      label: '有学员的班级',
      value: clazzReady ? classItems.value.filter((item) => item.value > 0).length : null,
      hint: '班级人数 > 0',
      icon: 'Collection',
      tone: 'green'
    },
    {
      label: '班级总人数',
      value: clazzReady ? classTotal.value : null,
      hint: '各班级人数合计',
      icon: 'UserFilled',
      tone: 'orange'
    }
  ]
})
</script>

<template>
  <div class="reports-page">
    <PageHeader
      title="数据统计"
      description="按「员工信息统计」与「学员信息统计」两类口径分别汇总；图表均由纯 SVG / CSS 绘制，不依赖第三方图表库。"
    >
      <template #actions>
        <el-button :icon="Refresh" :loading="refreshing" @click="refresh">刷新数据</el-button>
      </template>
    </PageHeader>

    <!-- 分类切换：iOS Segmented Control，与 URL ?tab=employee|student 同步 -->
    <div
      class="report-tabs"
      role="tablist"
      aria-label="数据统计分类"
      :style="{ '--tab-index': activeTab === 'student' ? 1 : 0 }"
      @keydown="onTabKeydown"
    >
      <button
        v-for="tab in TABS"
        :id="`report-tab-${tab.key}`"
        :key="tab.key"
        type="button"
        class="report-tab"
        :class="{ active: activeTab === tab.key }"
        role="tab"
        :data-tab="tab.key"
        :aria-selected="activeTab === tab.key"
        :aria-controls="`report-panel-${tab.key}`"
        :tabindex="activeTab === tab.key ? 0 : -1"
        @click="switchTab(tab.key)"
      >
        <span class="report-tab-icon" aria-hidden="true">
          <el-icon :size="18"><component :is="tab.icon" /></el-icon>
        </span>
        <span class="report-tab-text">
          <strong>{{ tab.label }}</strong>
          <small>{{ tab.hint }}</small>
        </span>
      </button>
    </div>

    <!-- 员工信息统计 -->
    <div
      v-if="activeTab === 'employee'"
      id="report-panel-employee"
      class="report-tab-panel"
      role="tabpanel"
      aria-labelledby="report-tab-employee"
      data-tab-panel="employee"
    >
      <section class="report-summary" data-summary="employee" aria-label="员工信息统计概览">
        <div
          v-for="item in employeeSummary"
          :key="item.label"
          class="summary-item"
          :class="`summary-item--${item.tone}`"
        >
          <span class="summary-icon" aria-hidden="true">
            <el-icon :size="18"><component :is="item.icon" /></el-icon>
          </span>
          <div class="summary-value" :class="{ 'is-pending': item.value === null }">
            {{ formatNumber(item.value) }}
          </div>
          <div class="summary-text">
            <span class="summary-label">{{ item.label }}</span>
            <span class="summary-hint">{{ item.hint }}</span>
          </div>
        </div>
      </section>

      <div class="report-grid">
        <!-- 员工性别 -->
        <section class="panel report-panel" data-panel="gender">
          <div class="panel-head">
            <div class="panel-title">
              <span class="panel-icon panel-icon--indigo">
                <el-icon :size="18"><UserFilled /></el-icon>
              </span>
              <div>
                <h2>员工性别分布</h2>
                <p>按员工档案中的性别统计</p>
              </div>
            </div>
            <span v-if="!loading.gender && !errors.gender" class="panel-extra">
              共 {{ formatNumber(genderTotal) }} 人
            </span>
          </div>

          <div v-if="loading.gender" class="report-skeleton skeleton-block" />
          <ErrorState
            v-else-if="errors.gender"
            title="员工性别数据加载失败"
            :description="errors.gender"
            @retry="loadGender"
          />
          <EmptyState
            v-else-if="genderEmpty"
            icon="UserFilled"
            title="暂无员工性别数据"
            description="添加员工并填写性别后，这里会展示男女员工分布。"
          />
          <div v-else class="gender-body">
            <div class="gender-donut" :style="genderRingStyle" role="img" aria-label="员工性别环形图">
              <div class="gender-donut-hole">
                <strong>{{ formatNumber(genderTotal) }}</strong>
                <span>员工总数</span>
              </div>
            </div>
            <ul class="gender-legend">
              <li v-for="item in genderItems" :key="item.label" class="gender-legend-item">
                <span class="legend-dot" :style="{ background: item.color }" />
                <span class="legend-name">{{ item.label }}</span>
                <span class="legend-value">{{ formatNumber(item.value) }} 人</span>
                <span class="legend-percent">{{ item.percent.toFixed(1) }}%</span>
              </li>
            </ul>
          </div>
        </section>

        <!-- 员工职位 -->
        <section class="panel report-panel" data-panel="job">
          <div class="panel-head">
            <div class="panel-title">
              <span class="panel-icon panel-icon--sky">
                <el-icon :size="18"><Briefcase /></el-icon>
              </span>
              <div>
                <h2>员工职位分布</h2>
                <p>固定 6 类职位，非标准职位归入「其他」</p>
              </div>
            </div>
            <span v-if="!loading.job && !errors.job" class="panel-extra">
              共 {{ formatNumber(jobTotal) }} 人
            </span>
          </div>

          <div v-if="loading.job" class="report-skeleton skeleton-block" />
          <ErrorState
            v-else-if="errors.job"
            title="员工职位数据加载失败"
            :description="errors.job"
            @retry="loadJob"
          />
          <EmptyState
            v-else-if="jobEmpty"
            icon="Briefcase"
            title="暂无员工职位数据"
            description="添加员工并设置职位后，这里会展示各职位人数。"
          />
          <ul v-else class="job-bars">
            <li v-for="(item, index) in jobItems" :key="item.label" class="job-row">
              <span class="job-label" :title="item.label">{{ item.label }}</span>
              <div class="job-track">
                <div
                  class="job-fill"
                  :style="{
                    width: `${item.width}%`,
                    background: item.color,
                    animationDelay: `${index * 55}ms`
                  }"
                />
              </div>
              <span class="job-count">
                {{ formatNumber(item.value) }} 人<em>{{ item.percent.toFixed(0) }}%</em>
              </span>
            </li>
          </ul>
        </section>
      </div>
    </div>

    <!-- 学员信息统计 -->
    <div
      v-else
      id="report-panel-student"
      class="report-tab-panel"
      role="tabpanel"
      aria-labelledby="report-tab-student"
      data-tab-panel="student"
    >
      <section class="report-summary" data-summary="student" aria-label="学员信息统计概览">
        <div
          v-for="item in studentSummary"
          :key="item.label"
          class="summary-item"
          :class="`summary-item--${item.tone}`"
        >
          <span class="summary-icon" aria-hidden="true">
            <el-icon :size="18"><component :is="item.icon" /></el-icon>
          </span>
          <div class="summary-value" :class="{ 'is-pending': item.value === null }">
            {{ formatNumber(item.value) }}
          </div>
          <div class="summary-text">
            <span class="summary-label">{{ item.label }}</span>
            <span class="summary-hint">{{ item.hint }}</span>
          </div>
        </div>
      </section>

      <div class="report-grid">
        <!-- 学员学历 -->
        <section class="panel report-panel" data-panel="degree">
          <div class="panel-head">
            <div class="panel-title">
              <span class="panel-icon panel-icon--amber">
                <el-icon :size="18"><Reading /></el-icon>
              </span>
              <div>
                <h2>学员学历分布</h2>
                <p>按学员档案中的学历统计，未知归入「其他」</p>
              </div>
            </div>
            <span v-if="!loading.degree && !errors.degree" class="panel-extra">
              共 {{ formatNumber(degreeTotal) }} 人
            </span>
          </div>

          <div v-if="loading.degree" class="report-skeleton skeleton-block" />
          <ErrorState
            v-else-if="errors.degree"
            title="学员学历数据加载失败"
            :description="errors.degree"
            @retry="loadDegree"
          />
          <EmptyState
            v-else-if="degreeEmpty"
            icon="Reading"
            title="暂无学员学历数据"
            description="添加学员并填写学历后，这里会展示学历分布。"
          />
          <div v-else class="chart-wrap">
            <BarChart
              :items="degreeItems"
              :height="236"
              :min-width="320"
              :slot-width="48"
              unit=" 人"
              aria-label="学员学历分布柱状图"
            />
          </div>
        </section>

        <!-- 班级人数 -->
        <section class="panel report-panel" data-panel="clazz">
          <div class="panel-head">
            <div class="panel-title">
              <span class="panel-icon panel-icon--emerald">
                <el-icon :size="18"><School /></el-icon>
              </span>
              <div>
                <h2>班级人数分布</h2>
                <p>按班级 ID 升序展示全部班级（含 0 人班级）</p>
              </div>
            </div>
            <span v-if="!loading.clazz && !errors.clazz" class="panel-extra">
              {{ formatNumber(classItems.length) }} 个班级 · {{ formatNumber(classTotal) }} 人
            </span>
          </div>

          <div v-if="loading.clazz" class="report-skeleton skeleton-block" />
          <ErrorState
            v-else-if="errors.clazz"
            title="班级人数数据加载失败"
            :description="errors.clazz"
            @retry="loadClazz"
          />
          <EmptyState
            v-else-if="classEmpty"
            icon="School"
            title="暂无班级数据"
            description="创建班级后，这里会展示每个班级的学员人数。"
          />
          <div v-else class="chart-wrap">
            <p v-if="classTotal === 0" class="chart-note">当前所有班级均无学员，柱状图显示为 0。</p>
            <BarChart
              :items="classItems"
              :height="236"
              :min-width="320"
              :slot-width="64"
              unit=" 人"
              aria-label="班级人数分布柱状图"
            />
          </div>
        </section>
      </div>
    </div>

    <p class="reports-foot">
      数据说明：员工信息统计包含性别（男 / 女，未填写性别不计入）与职位（固定 6 类，非标准职位归入「其他」）；学员信息统计包含学历（未知归入「其他」）与班级人数（全部班级，含 0 人班级，按班级 ID 升序）。员工总数取性别统计合计，学员总数取学历统计合计，班级总人数为各班级人数之和；所有统计均实时读取员工、学员与班级档案。
    </p>
  </div>
</template>

<style scoped>
.reports-page {
  min-width: 0;
}

/* ---------- 分类切换：iOS Segmented Control ---------- */
.report-tabs {
  position: relative;
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  width: min(100%, 560px);
  margin-bottom: 18px;
  padding: 4px;
  border: 1px solid var(--glass-border);
  border-radius: var(--radius-pill);
  background: var(--glass-bg-soft);
  box-shadow: 0 1px 1px rgba(15, 23, 42, 0.03), 0 14px 36px -26px rgba(15, 23, 42, 0.42),
    var(--glass-highlight);
  backdrop-filter: var(--glass-blur);
  -webkit-backdrop-filter: var(--glass-blur);
  isolation: isolate;
}

/* 滑动选中胶囊：纯 CSS 伪元素，不进入可访问性树 / 不影响测试查询 */
.report-tabs::before {
  content: '';
  position: absolute;
  z-index: 0;
  top: 4px;
  bottom: 4px;
  left: 4px;
  width: calc((100% - 8px) / 2);
  border-radius: var(--radius-pill);
  background: linear-gradient(180deg, rgba(255, 255, 255, 0.2) 0%, rgba(255, 255, 255, 0) 56%),
    var(--ios-blue);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.3), 0 8px 18px -8px rgba(0, 122, 255, 0.72);
  transform: translateX(calc(var(--tab-index, 0) * 100%));
  transition: transform var(--dur-3) var(--ease-ios), box-shadow var(--dur-2) var(--ease-out);
  pointer-events: none;
}

.report-tab {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 9px;
  min-width: 0;
  padding: 8px 12px;
  border: none;
  border-radius: var(--radius-pill);
  background: transparent;
  color: var(--c-text-2);
  font-family: inherit;
  text-align: left;
  cursor: pointer;
  -webkit-tap-highlight-color: transparent;
  transition: color var(--dur-2) var(--ease-out), background-color var(--dur-2) var(--ease-out),
    transform var(--dur-1) var(--ease-out);
}

.report-tab:hover {
  color: var(--c-ink);
  background: rgba(120, 120, 128, 0.08);
}

.report-tab:active {
  transform: scale(0.97);
}

.report-tab:focus-visible {
  outline: none;
  box-shadow: 0 0 0 3px rgba(0, 122, 255, 0.38);
}

.report-tab.active {
  color: #fff;
  background: transparent;
}

.report-tab.active:hover {
  background: transparent;
}

.report-tab-icon {
  display: grid;
  place-items: center;
  flex: 0 0 auto;
  width: 30px;
  height: 30px;
  border-radius: 10px;
  background: rgba(120, 120, 128, 0.12);
  color: var(--c-text-2);
  transition: color var(--dur-2) var(--ease-out), background-color var(--dur-2) var(--ease-out),
    transform var(--dur-2) var(--ease-spring);
}

.report-tab[data-tab='employee'] .report-tab-icon {
  color: var(--ios-blue);
  background: rgba(0, 122, 255, 0.12);
}

.report-tab[data-tab='student'] .report-tab-icon {
  color: var(--ios-indigo);
  background: rgba(88, 86, 214, 0.12);
}

.report-tab:hover .report-tab-icon {
  transform: scale(1.05);
}

.report-tab.active .report-tab-icon {
  color: #fff;
  background: rgba(255, 255, 255, 0.22);
}

.report-tab-text {
  display: flex;
  flex-direction: column;
  gap: 1px;
  min-width: 0;
  line-height: 1.3;
}

.report-tab-text strong {
  font-size: 14px;
  font-weight: 700;
  letter-spacing: -0.01em;
  color: inherit;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.report-tab-text small {
  font-size: 11px;
  color: var(--c-text-2);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  transition: color var(--dur-2) var(--ease-out);
}

.report-tab.active .report-tab-text small {
  color: rgba(255, 255, 255, 0.82);
}

.report-tab-panel {
  min-width: 0;
  animation: ios-rise-in 0.38s var(--ease-ios) both;
}

/* ---------- 概览条：iOS 玻璃小组件 ---------- */
.report-summary {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
  margin-bottom: 18px;
}

.summary-item {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
  padding: 15px 16px 14px;
  border: 1px solid var(--glass-border);
  border-radius: var(--radius-lg);
  background: var(--glass-bg);
  box-shadow: var(--glass-shadow), var(--glass-highlight);
  backdrop-filter: var(--glass-blur);
  -webkit-backdrop-filter: var(--glass-blur);
  overflow: hidden;
  transition: transform var(--dur-2) var(--ease-ios), box-shadow var(--dur-2) var(--ease-out);
}

.summary-item:hover {
  transform: translateY(-2px);
  box-shadow: 0 1px 1px rgba(15, 23, 42, 0.03), 0 22px 46px -28px rgba(15, 23, 42, 0.44),
    var(--glass-highlight);
}

.summary-item:active {
  transform: translateY(-2px) scale(0.985);
}

/* 卡片右上角的环境色光斑 */
.summary-item::after {
  content: '';
  position: absolute;
  top: -54px;
  right: -40px;
  width: 132px;
  height: 132px;
  border-radius: 50%;
  background: radial-gradient(circle, var(--tone-soft), transparent 68%);
  pointer-events: none;
}

.summary-item--blue {
  --tone: var(--ios-blue);
  --tone-soft: rgba(0, 122, 255, 0.16);
}

.summary-item--teal {
  --tone: var(--ios-teal);
  --tone-soft: rgba(48, 176, 199, 0.18);
}

.summary-item--pink {
  --tone: var(--ios-pink);
  --tone-soft: rgba(255, 45, 85, 0.15);
}

.summary-item--purple {
  --tone: var(--ios-purple);
  --tone-soft: rgba(175, 82, 222, 0.15);
}

.summary-item--indigo {
  --tone: var(--ios-indigo);
  --tone-soft: rgba(88, 86, 214, 0.15);
}

.summary-item--green {
  --tone: var(--ios-green);
  --tone-soft: rgba(52, 199, 89, 0.18);
}

.summary-item--orange {
  --tone: var(--ios-orange);
  --tone-soft: rgba(255, 149, 0, 0.18);
}

.summary-icon {
  position: relative;
  z-index: 1;
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  margin-bottom: 10px;
  border-radius: 11px;
  color: var(--tone);
  background: var(--tone-soft);
  transition: transform var(--dur-2) var(--ease-spring);
}

.summary-item:hover .summary-icon {
  transform: scale(1.06);
}

.summary-value {
  position: relative;
  z-index: 1;
  font-size: 28px;
  font-weight: 750;
  line-height: 1.08;
  letter-spacing: -0.03em;
  color: var(--c-ink);
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.summary-value.is-pending {
  color: rgba(60, 60, 67, 0.28);
}

.summary-text {
  position: relative;
  z-index: 1;
  display: flex;
  flex-direction: column;
  gap: 1px;
  min-width: 0;
  margin-top: 6px;
  line-height: 1.35;
}

.summary-label {
  font-size: 12.5px;
  font-weight: 650;
  color: var(--c-ink);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.summary-hint {
  font-size: 11px;
  color: var(--c-text-2);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* ---------- 图表网格：沿用 .panel 玻璃卡，仅补充布局 ---------- */
.report-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 18px;
  align-items: start;
}

.report-panel {
  min-width: 0;
  padding: 22px 24px 20px;
}

.panel-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 6px;
}

.panel-title {
  display: flex;
  align-items: center;
  gap: 11px;
  min-width: 0;
}

.panel-title > div {
  min-width: 0;
}

.panel-icon {
  display: grid;
  place-items: center;
  flex: 0 0 auto;
  width: 38px;
  height: 38px;
  border-radius: 12px;
  color: #fff;
  transition: transform var(--dur-2) var(--ease-spring);
}

.report-panel:hover .panel-icon {
  transform: scale(1.05);
}

.panel-icon--indigo {
  background: linear-gradient(145deg, rgba(255, 255, 255, 0.34), rgba(255, 255, 255, 0) 55%),
    var(--ios-blue);
  box-shadow: 0 10px 20px -12px rgba(0, 122, 255, 0.8);
}

.panel-icon--sky {
  background: linear-gradient(145deg, rgba(255, 255, 255, 0.34), rgba(255, 255, 255, 0) 55%),
    var(--ios-indigo);
  box-shadow: 0 10px 20px -12px rgba(88, 86, 214, 0.78);
}

.panel-icon--amber {
  background: linear-gradient(145deg, rgba(255, 255, 255, 0.34), rgba(255, 255, 255, 0) 55%),
    var(--ios-orange);
  box-shadow: 0 10px 20px -12px rgba(255, 149, 0, 0.78);
}

.panel-icon--emerald {
  background: linear-gradient(145deg, rgba(255, 255, 255, 0.34), rgba(255, 255, 255, 0) 55%),
    var(--ios-green);
  box-shadow: 0 10px 20px -12px rgba(52, 199, 89, 0.78);
}

.panel-title h2 {
  font-size: 16px;
  font-weight: 700;
  letter-spacing: -0.015em;
  color: var(--c-ink);
  line-height: 1.3;
}

.panel-title p {
  margin-top: 3px;
  font-size: 12px;
  line-height: 1.45;
  color: var(--c-text-2);
}

.panel-extra {
  flex: 0 0 auto;
  padding: 5px 12px;
  border: 1px solid rgba(255, 255, 255, 0.6);
  border-radius: var(--radius-pill);
  background: rgba(120, 120, 128, 0.1);
  font-size: 12px;
  font-weight: 600;
  color: var(--c-text-2);
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.report-skeleton {
  height: 236px;
  margin-top: 16px;
  border-radius: var(--radius-lg);
}

.report-panel :deep(.empty-state),
.report-panel :deep(.error-state) {
  padding: 34px 14px 26px;
}

/* ---------- 性别环形图 ---------- */
.gender-body {
  display: flex;
  align-items: center;
  gap: 28px;
  padding: 26px 2px 10px;
  animation: ios-rise-in 0.4s var(--ease-ios) both;
}

.gender-donut {
  position: relative;
  flex: 0 0 auto;
  width: 160px;
  height: 160px;
  border-radius: 50%;
  box-shadow: 0 18px 36px -24px rgba(0, 122, 255, 0.55), inset 0 0 0 1px rgba(255, 255, 255, 0.55);
  transition: transform var(--dur-3) var(--ease-ios);
}

.gender-donut:hover {
  transform: scale(1.02);
}

.gender-donut-hole {
  position: absolute;
  inset: 20px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 2px;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.9);
  box-shadow: inset 0 0 0 1px rgba(255, 255, 255, 0.8), 0 12px 26px -20px rgba(15, 23, 42, 0.5);
  backdrop-filter: blur(10px);
  -webkit-backdrop-filter: blur(10px);
}

.gender-donut-hole strong {
  font-size: 26px;
  font-weight: 750;
  line-height: 1.1;
  letter-spacing: -0.02em;
  color: var(--c-ink);
  font-variant-numeric: tabular-nums;
}

.gender-donut-hole span {
  font-size: 11.5px;
  color: var(--c-text-2);
}

.gender-legend {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 10px;
  min-width: 0;
  margin: 0;
  padding: 0;
  list-style: none;
}

.gender-legend-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 10px;
  border-radius: var(--radius-sm);
  background: rgba(120, 120, 128, 0.07);
  font-size: 13px;
  transition: background-color var(--dur-2) var(--ease-out), transform var(--dur-2) var(--ease-ios);
}

.gender-legend-item:hover {
  background: rgba(120, 120, 128, 0.12);
  transform: translateX(2px);
}

.legend-dot {
  flex: 0 0 auto;
  width: 10px;
  height: 10px;
  border-radius: 50%;
  box-shadow: 0 0 0 2px rgba(255, 255, 255, 0.65);
}

.legend-name {
  flex: 1;
  min-width: 0;
  color: var(--c-text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.legend-value {
  font-weight: 700;
  color: var(--c-ink);
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.legend-percent {
  width: 48px;
  font-size: 12px;
  color: var(--c-text-2);
  text-align: right;
  font-variant-numeric: tabular-nums;
}

/* ---------- 职位条形图 ---------- */
.job-bars {
  display: flex;
  flex-direction: column;
  gap: 2px;
  margin: 0;
  padding: 16px 0 6px;
  list-style: none;
}

.job-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 9px 8px;
  border-radius: var(--radius-sm);
  transition: background-color var(--dur-2) var(--ease-out);
}

.job-row:hover {
  background: rgba(120, 120, 128, 0.06);
}

.job-label {
  flex: 0 0 auto;
  width: 72px;
  font-size: 13px;
  font-weight: 600;
  color: var(--c-text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.job-track {
  flex: 1;
  min-width: 36px;
  height: 10px;
  border-radius: var(--radius-pill);
  background: rgba(120, 120, 128, 0.1);
  box-shadow: inset 0 1px 2px rgba(15, 23, 42, 0.05);
  overflow: hidden;
}

.job-fill {
  height: 100%;
  border-radius: inherit;
  transform-origin: left center;
  animation: job-grow 0.72s var(--ease-ios) both;
  transition: width var(--dur-4) var(--ease-ios), filter var(--dur-2) var(--ease-out);
}

.job-row:hover .job-fill {
  filter: saturate(1.14) brightness(1.03);
}

.job-count {
  flex: 0 0 auto;
  width: 100px;
  font-size: 12.5px;
  font-weight: 600;
  color: var(--c-text);
  text-align: right;
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.job-count em {
  margin-left: 5px;
  font-style: normal;
  font-weight: 500;
  font-size: 12px;
  color: var(--c-text-2);
}

@keyframes job-grow {
  from {
    opacity: 0.4;
    transform: scaleX(0);
  }
  to {
    opacity: 1;
    transform: scaleX(1);
  }
}

/* ---------- SVG 柱状图容器 ---------- */
.chart-wrap {
  min-width: 0;
  padding-top: 16px;
  animation: ios-rise-in 0.4s var(--ease-ios) both;
}

.chart-note {
  margin-bottom: 8px;
  padding: 8px 12px;
  border-radius: var(--radius-sm);
  background: rgba(255, 149, 0, 0.1);
  font-size: 12px;
  line-height: 1.5;
  color: var(--c-text-2);
}

.reports-foot {
  margin: 18px 2px 0;
  padding: 14px 16px;
  border: 1px solid rgba(255, 255, 255, 0.55);
  border-radius: var(--radius-md);
  background: rgba(255, 255, 255, 0.42);
  font-size: 12px;
  line-height: 1.7;
  color: var(--c-text-2);
}

/* ---------- 响应式 ---------- */
@media (max-width: 1100px) {
  .report-grid {
    grid-template-columns: minmax(0, 1fr);
  }

  .report-summary {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 12px 14px;
  }
}

@media (max-width: 640px) {
  .report-tabs {
    width: 100%;
    margin-bottom: 14px;
    padding: 3px;
  }

  .report-tabs::before {
    top: 3px;
    bottom: 3px;
    left: 3px;
    width: calc((100% - 6px) / 2);
  }

  .report-tab {
    gap: 7px;
    padding: 7px 8px;
  }

  .report-tab-icon {
    width: 28px;
    height: 28px;
    border-radius: 9px;
  }

  .report-tab-text strong {
    font-size: 13px;
  }

  .report-tab-text small {
    font-size: 10.5px;
  }

  .report-summary {
    gap: 12px;
    margin-bottom: 14px;
  }

  .summary-item {
    padding: 13px 14px 12px;
    border-radius: var(--radius-md);
  }

  .summary-icon {
    width: 30px;
    height: 30px;
    margin-bottom: 8px;
    border-radius: 10px;
  }

  .summary-value {
    font-size: 24px;
  }

  .summary-label {
    font-size: 12px;
  }

  .summary-hint {
    font-size: 10.5px;
  }

  .report-panel {
    padding: 18px 16px 16px;
  }

  .panel-head {
    flex-wrap: wrap;
  }

  .panel-icon {
    width: 34px;
    height: 34px;
    border-radius: 11px;
  }

  .panel-title h2 {
    font-size: 15px;
  }

  .gender-body {
    flex-direction: column;
    gap: 20px;
    padding: 20px 0 6px;
  }

  .gender-donut {
    width: 156px;
    height: 156px;
  }

  .gender-legend {
    width: 100%;
  }

  .job-label {
    width: 64px;
    font-size: 12.5px;
  }

  .job-count {
    width: 94px;
  }

  .reports-foot {
    margin-top: 14px;
    padding: 12px 14px;
    font-size: 11.5px;
    line-height: 1.65;
  }
}

@media (prefers-reduced-motion: reduce) {
  .report-tab-panel,
  .gender-body,
  .chart-wrap,
  .job-fill {
    animation: none;
  }
}
</style>
