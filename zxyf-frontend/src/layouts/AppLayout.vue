<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowDown, SwitchButton } from '@element-plus/icons-vue'
import { fetchHealth } from '@/api/health'
import { authState, clearAuth } from '@/utils/auth'
import { formatToday } from '@/utils/format'
import { iosConfirm } from '@/utils/confirm'

const route = useRoute()
const router = useRouter()

/* ---------- 底部 Dock 导航（图标 + 短文字） ---------- */
const navItems = [
  {
    key: 'dashboard',
    to: '/',
    label: '概览',
    icon: 'DataAnalysis',
    exact: true,
    tint: 'linear-gradient(145deg,#4da3ff,#007aff)'
  },
  {
    key: 'employees',
    to: '/employees',
    label: '员工管理',
    icon: 'User',
    tint: 'linear-gradient(145deg,#5fe08a,#34c759)'
  },
  {
    key: 'departments',
    to: '/departments',
    label: '部门管理',
    icon: 'OfficeBuilding',
    tint: 'linear-gradient(145deg,#ffb44d,#ff9500)'
  },
  {
    key: 'classes',
    to: '/classes',
    label: '班级管理',
    icon: 'School',
    tint: 'linear-gradient(145deg,#8b89f0,#5856d6)'
  },
  {
    key: 'students',
    to: '/students',
    label: '学员管理',
    icon: 'UserFilled',
    tint: 'linear-gradient(145deg,#cf8ef0,#af52de)'
  },
  {
    key: 'reports',
    to: '/reports',
    label: '数据统计',
    icon: 'PieChart',
    tint: 'linear-gradient(145deg,#62c9dd,#30b0c7)',
    // 点击后向上弹出 Popover：两个统计分类（对应 /reports?tab=employee|student）
    children: [
      {
        tab: 'employee',
        label: '员工信息统计',
        desc: '按部门、职位查看员工结构',
        icon: 'User'
      },
      {
        tab: 'student',
        label: '学员信息统计',
        desc: '按班级、性别查看学员分布',
        icon: 'UserFilled'
      }
    ]
  },
  {
    key: 'logs',
    to: '/logs',
    label: '操作日志',
    icon: 'Document',
    tint: 'linear-gradient(145deg,#b6b6bd,#8e8e93)'
  }
]

/* ---------- 后端连接状态（收纳进 Dock 旁的状态胶囊 + 状态面板） ---------- */
const health = ref(null)
const healthChecked = ref(false)
let healthTimer = null

async function checkHealth() {
  try {
    health.value = await fetchHealth({ silent: true })
  } catch {
    health.value = null
  } finally {
    healthChecked.value = true
  }
}

const online = computed(() => health.value?.status === 'UP')
const serviceText = computed(() => {
  if (!healthChecked.value) return '正在检测服务...'
  return online.value ? '服务运行中' : '服务未连接'
})
const serviceDetail = computed(() => {
  if (!healthChecked.value) return '正在连接后端'
  return online.value ? '服务运行正常，可正常读写数据。' : '请检查后端 8080 端口是否已启动。'
})
const mysqlText = computed(() => (online.value ? '已连接' : '未连接'))

const stats = computed(() => [
  { key: 'empCount', label: '员工', value: health.value?.empCount ?? 0 },
  { key: 'departmentCount', label: '部门', value: health.value?.departmentCount ?? 0 },
  { key: 'clazzCount', label: '班级', value: health.value?.clazzCount ?? 0 },
  { key: 'studentCount', label: '学员', value: health.value?.studentCount ?? 0 }
])

/* ---------- 数据统计 Popover / 状态面板 ---------- */
const reportsOpen = ref(false)
const statusOpen = ref(false)
const statusBtnRef = ref(null)

function closePanels() {
  reportsOpen.value = false
  statusOpen.value = false
}

function toggleReports() {
  reportsOpen.value = !reportsOpen.value
  statusOpen.value = false
}

function toggleStatus() {
  statusOpen.value = !statusOpen.value
  reportsOpen.value = false
}

function goReport(tab) {
  reportsOpen.value = false
  router.push({ path: '/reports', query: { tab } })
}

function onDocumentClick(event) {
  if (!reportsOpen.value && !statusOpen.value) return
  const target = event.target instanceof Element ? event.target : null
  if (target && (target.closest('.dock-slot') || target.closest('.dock-status'))) return
  closePanels()
}

function onKeydown(event) {
  if (event.key !== 'Escape') return
  if (reportsOpen.value) {
    reportsOpen.value = false
    document.querySelector('.dock-item--reports')?.focus?.()
  }
  if (statusOpen.value) {
    statusOpen.value = false
    statusBtnRef.value?.focus?.()
  }
}

onMounted(() => {
  document.addEventListener('click', onDocumentClick)
  window.addEventListener('keydown', onKeydown)
  checkHealth()
  healthTimer = window.setInterval(checkHealth, 30000)
})

onBeforeUnmount(() => {
  document.removeEventListener('click', onDocumentClick)
  window.removeEventListener('keydown', onKeydown)
  if (healthTimer) window.clearInterval(healthTimer)
})

watch(
  () => route.fullPath,
  () => {
    closePanels()
  }
)

/* ---------- 路由高亮 ---------- */
const pageTitle = computed(() => route.meta?.title || '')

function isActive(item) {
  return item.exact ? route.path === item.to : route.path.startsWith(item.to)
}

/** 子入口高亮：与 /reports 页面当前 Tab（缺省为员工信息统计）保持一致 */
function isChildActive(item, child) {
  if (!isActive(item)) return false
  const currentTab = route.query.tab === 'student' ? 'student' : 'employee'
  return currentTab === child.tab
}

/* ---------- 当前登录员工 ---------- */
const currentUser = computed(() => authState.user || {})
const displayName = computed(() => currentUser.value.name || currentUser.value.username || '管理员')
const userInitial = computed(() => (displayName.value || '管').trim().slice(0, 1))
const currentUsername = computed(() => currentUser.value.username || '')

const todayFull = computed(() => formatToday())
const todayShort = computed(() => {
  const now = new Date()
  const weekdays = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']
  return `${now.getMonth() + 1} 月 ${now.getDate()} 日 · ${weekdays[now.getDay()]}`
})

async function handleLogout() {
  try {
    await iosConfirm({
      title: '退出登录',
      message: '退出后需要重新输入账号和密码登录，确定退出吗？',
      confirmText: '退出登录',
      cancelText: '取消',
      tone: 'primary',
      icon: 'info'
    })
  } catch {
    return
  }
  clearAuth()
  ElMessage.success('已退出登录')
  router.replace('/login')
}

function handleUserCommand(command) {
  if (command === 'logout') {
    handleLogout()
  }
}
</script>

<template>
  <div class="app-shell">
    <!-- iOS 风环境光斑（装饰） -->
    <div class="ambient" aria-hidden="true">
      <span class="ambient-blob ambient-blob--blue" />
      <span class="ambient-blob ambient-blob--violet" />
      <span class="ambient-blob ambient-blob--pink" />
      <span class="ambient-blob ambient-blob--mint" />
    </div>

    <div class="app-main">
      <!-- 顶部栏：品牌 Logo + 面包屑 / 日期 + 用户头像下拉 -->
      <header class="topbar">
        <div class="brand-lockup" aria-label="ZXYF 人事管理平台">
          <div class="brand-logo" aria-hidden="true">Z</div>
          <div class="brand-text">
            <span class="brand-name">ZXYF</span>
            <span class="brand-sub">人事管理平台</span>
          </div>
        </div>

        <span class="topbar-divider" aria-hidden="true" />

        <nav class="crumb" aria-label="面包屑">
          <el-icon :size="15" class="crumb-icon"><HomeFilled /></el-icon>
          <span class="crumb-root">工作台</span>
          <span class="crumb-sep">/</span>
          <span class="crumb-current">{{ pageTitle }}</span>
        </nav>

        <div class="topbar-right">
          <span class="today" :title="todayFull">
            <el-icon :size="14" class="today-icon"><Calendar /></el-icon>
            <span class="today-full">{{ todayFull }}</span>
            <span class="today-short">{{ todayShort }}</span>
          </span>
          <el-dropdown trigger="click" placement="bottom-end" @command="handleUserCommand">
            <button class="user-chip" type="button" aria-label="账号菜单">
              <span class="user-avatar">{{ userInitial }}</span>
              <span class="user-name">{{ displayName }}</span>
              <el-icon class="user-caret" :size="12"><ArrowDown /></el-icon>
            </button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item disabled>
                  <div class="user-menu-info">
                    <strong>{{ displayName }}</strong>
                    <span v-if="currentUsername">@{{ currentUsername }}</span>
                  </div>
                </el-dropdown-item>
                <el-dropdown-item divided command="logout" :icon="SwitchButton">
                  退出登录
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>

      <main class="page-wrap">
        <router-view v-slot="{ Component }">
          <transition name="page" mode="out-in">
            <component :is="Component" />
          </transition>
        </router-view>
      </main>
    </div>

    <!-- 底部居中悬浮 Dock -->
    <div class="dock-layer" :class="{ 'is-popover-open': reportsOpen }">
      <nav class="dock" aria-label="主导航">
        <template v-for="item in navItems" :key="item.key">
          <!-- 普通菜单项 -->
          <router-link
            v-if="!item.children"
            :to="item.to"
            class="dock-item"
            :class="{ 'is-active': isActive(item) }"
            :data-nav="item.key"
            :data-tooltip="item.label"
            :aria-label="item.label"
            :aria-current="isActive(item) ? 'page' : undefined"
          >
            <span class="dock-icon" :style="{ '--tint': item.tint }">
              <el-icon :size="19"><component :is="item.icon" /></el-icon>
            </span>
            <span class="dock-text">{{ item.label }}</span>
          </router-link>

          <!-- 数据统计：点击向上弹出 Popover 气泡菜单 -->
          <div v-else class="dock-slot">
            <button
              type="button"
              class="dock-item dock-item--reports"
              :class="{ 'is-active': isActive(item), 'is-open': reportsOpen }"
              :data-nav="item.key"
              :data-tooltip="item.label"
              :aria-label="item.label"
              aria-haspopup="menu"
              :aria-expanded="reportsOpen"
              @click.stop="toggleReports"
            >
              <span class="dock-icon" :style="{ '--tint': item.tint }">
                <el-icon :size="19"><component :is="item.icon" /></el-icon>
              </span>
              <span class="dock-text">{{ item.label }}</span>
              <span v-if="isActive(item)" class="dock-active-dot" aria-hidden="true" />
            </button>

            <Transition name="dock-pop">
              <div
                v-if="reportsOpen"
                class="dock-popover"
                role="menu"
                aria-label="数据统计分类"
                data-reports-popover
              >
                <p class="dock-popover__title">数据统计</p>
                <button
                  v-for="child in item.children"
                  :key="child.tab"
                  type="button"
                  role="menuitem"
                  class="dock-popover-item"
                  :class="{ 'is-active': isChildActive(item, child) }"
                  :data-tab="child.tab"
                  @click="goReport(child.tab)"
                >
                  <span class="popover-item-icon">
                    <el-icon :size="17"><component :is="child.icon" /></el-icon>
                  </span>
                  <span class="popover-item-text">
                    <strong>{{ child.label }}</strong>
                    <small>{{ child.desc }}</small>
                  </span>
                  <el-icon v-if="isChildActive(item, child)" class="popover-item-check" :size="15">
                    <Check />
                  </el-icon>
                </button>
              </div>
            </Transition>
          </div>
        </template>
      </nav>

      <!-- 紧凑状态胶囊（收纳服务状态 / MySQL / 统计数据），点击展开状态面板 -->
      <div class="dock-status">
        <button
          ref="statusBtnRef"
          type="button"
          class="status-pill"
          :class="{ online }"
          data-status-pill
          aria-label="服务状态"
          aria-haspopup="dialog"
          :aria-expanded="statusOpen"
          @click.stop="toggleStatus"
        >
          <span class="status-dot" :class="{ online }" data-status-dot />
          <span class="status-pill-text">{{ serviceText }}</span>
          <el-icon class="status-pill-caret" :size="11"><ArrowDown /></el-icon>
        </button>

        <Transition name="dock-pop">
          <section
            v-if="statusOpen"
            class="status-panel"
            role="dialog"
            aria-label="服务状态"
            data-status-panel
          >
            <header class="status-panel__head">
              <div class="status-panel__title">
                <span class="status-dot" :class="{ online }" />
                <strong>{{ serviceText }}</strong>
              </div>
              <span class="status-badge" :class="{ online }">{{ online ? '运行正常' : '未连接' }}</span>
            </header>
            <p class="status-panel__detail">{{ serviceDetail }}</p>

            <div v-if="online" class="status-panel__stats">
              <div v-for="stat in stats" :key="stat.key" class="status-stat" :data-stat="stat.key">
                <strong>{{ stat.value }}</strong>
                <span>{{ stat.label }}</span>
              </div>
            </div>

            <p class="status-panel__foot">
              <span>MySQL · {{ mysqlText }}</span>
              <span>每 30 秒自动检测</span>
            </p>
          </section>
        </Transition>
      </div>
    </div>
  </div>
</template>

<style scoped>
.app-shell {
  position: relative;
  z-index: 1;
  min-height: 100vh;
}

/* ---------- 环境光斑 ---------- */
.ambient {
  position: fixed;
  inset: 0;
  z-index: 0;
  overflow: hidden;
  pointer-events: none;
}

.ambient-blob {
  position: absolute;
  width: 46vw;
  height: 46vw;
  min-width: 380px;
  min-height: 380px;
  border-radius: 50%;
  filter: blur(90px);
  opacity: 0.34;
  will-change: transform;
  animation: ambient-float 24s ease-in-out infinite alternate;
}

.ambient-blob--blue {
  top: -14%;
  left: 8%;
  background: radial-gradient(circle, rgba(0, 122, 255, 0.55), transparent 68%);
}

.ambient-blob--violet {
  top: -16%;
  right: -6%;
  background: radial-gradient(circle, rgba(175, 82, 222, 0.46), transparent 68%);
  animation-duration: 28s;
  animation-delay: -8s;
}

.ambient-blob--pink {
  bottom: -24%;
  right: 14%;
  background: radial-gradient(circle, rgba(255, 45, 85, 0.34), transparent 68%);
  animation-duration: 32s;
  animation-delay: -14s;
}

.ambient-blob--mint {
  bottom: -26%;
  left: 2%;
  background: radial-gradient(circle, rgba(48, 176, 199, 0.4), transparent 68%);
  animation-duration: 30s;
  animation-delay: -4s;
}

/* ---------- 主区域：全宽居中（最大宽度 1440px，左右留白） ---------- */
.app-main {
  display: flex;
  flex-direction: column;
  min-width: 0;
  min-height: 100vh;
}

.topbar {
  position: sticky;
  top: 12px;
  z-index: 30;
  display: flex;
  align-items: center;
  gap: 12px;
  width: calc(100% - 56px);
  max-width: 1384px;
  height: 58px;
  margin: 16px auto 0;
  padding: 0 10px 0 14px;
  background: rgba(255, 255, 255, 0.6);
  border: 1px solid rgba(255, 255, 255, 0.76);
  border-radius: 999px;
  box-shadow:
    0 16px 40px -26px rgba(15, 23, 42, 0.42),
    inset 0 1px 0 rgba(255, 255, 255, 0.88);
  backdrop-filter: blur(28px) saturate(180%);
  -webkit-backdrop-filter: blur(28px) saturate(180%);
}

.brand-lockup {
  display: flex;
  align-items: center;
  flex: 0 0 auto;
  gap: 10px;
  min-width: 0;
}

.brand-logo {
  display: grid;
  place-items: center;
  width: 36px;
  height: 36px;
  border-radius: 11px;
  color: #fff;
  font-size: 19px;
  font-weight: 800;
  letter-spacing: -0.02em;
  background: linear-gradient(150deg, #4da3ff 0%, #007aff 52%, #0062cc 100%);
  box-shadow:
    0 10px 20px -10px rgba(0, 122, 255, 0.75),
    inset 0 1px 0 rgba(255, 255, 255, 0.45);
}

.brand-text {
  display: flex;
  flex-direction: column;
  line-height: 1.25;
  white-space: nowrap;
}

.brand-name {
  font-size: 15.5px;
  font-weight: 750;
  letter-spacing: 0.06em;
  color: var(--c-ink);
}

.brand-sub {
  margin-top: 2px;
  font-size: 10.5px;
  color: var(--c-text-2);
  letter-spacing: 0.03em;
}

.topbar-divider {
  flex: 0 0 auto;
  width: 1px;
  height: 22px;
  background: rgba(60, 60, 67, 0.14);
}

.crumb {
  display: flex;
  align-items: center;
  gap: 7px;
  min-width: 0;
  font-size: 13px;
  color: var(--c-text-2);
}

.crumb-icon {
  flex: 0 0 auto;
  color: var(--ios-blue);
}

.crumb-root,
.crumb-current {
  white-space: nowrap;
}

.crumb-sep {
  color: var(--c-text-3);
}

.crumb-current {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  color: var(--c-ink);
  font-weight: 650;
}

.topbar-right {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-left: auto;
}

.today {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12.5px;
  color: var(--c-text-2);
  white-space: nowrap;
  font-variant-numeric: tabular-nums;
}

.today-icon {
  color: var(--c-text-3);
}

.today-short {
  display: none;
}

.user-chip {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 3px 11px 3px 3px;
  border: 1px solid rgba(255, 255, 255, 0.62);
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.62);
  color: var(--c-ink);
  font: inherit;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  transition:
    background-color var(--dur-2) var(--ease-out),
    transform var(--dur-1) var(--ease-out),
    box-shadow var(--dur-2) var(--ease-out);
}

.user-chip:hover {
  background: rgba(255, 255, 255, 0.94);
  box-shadow: 0 10px 22px -18px rgba(15, 23, 42, 0.5);
}

.user-chip:active {
  transform: scale(0.96);
}

.user-caret {
  color: var(--c-text-2);
}

.user-menu-info {
  display: flex;
  flex-direction: column;
  padding: 4px 2px;
  line-height: 1.35;
}

.user-menu-info strong {
  font-size: 13px;
  color: var(--c-ink);
}

.user-menu-info span {
  font-size: 12px;
  color: var(--c-text-2);
}

.user-avatar {
  display: grid;
  place-items: center;
  width: 30px;
  height: 30px;
  border-radius: 50%;
  font-size: 12.5px;
  font-weight: 700;
  color: #fff;
  background: linear-gradient(150deg, #4da3ff, #007aff 60%, #0062cc);
  box-shadow: 0 6px 12px -6px rgba(0, 122, 255, 0.65);
}

.page-wrap {
  flex: 1;
  width: 100%;
  max-width: 1440px;
  min-width: 0;
  margin: 0 auto;
  padding: 22px 28px 150px;
}

/* =========================================================
   底部居中悬浮 Dock
   ========================================================= */
.dock-layer {
  position: fixed;
  bottom: 24px;
  left: 50%;
  z-index: 120;
  transform: translateX(-50%);
  max-width: calc(100vw - 20px);
  pointer-events: none;
}

.dock-layer > * {
  pointer-events: auto;
}

.dock {
  position: relative;
  display: flex;
  align-items: center;
  gap: 2px;
  padding: 8px 10px;
  background: rgba(255, 255, 255, 0.68);
  border: 1px solid rgba(255, 255, 255, 0.84);
  border-radius: 999px;
  box-shadow:
    0 26px 64px -20px rgba(15, 23, 42, 0.46),
    0 4px 14px rgba(15, 23, 42, 0.08),
    inset 0 1px 0 rgba(255, 255, 255, 0.92);
  backdrop-filter: blur(32px) saturate(185%);
  -webkit-backdrop-filter: blur(32px) saturate(185%);
}

.dock-item {
  position: relative;
  display: flex;
  flex: 0 0 auto;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 3px;
  min-width: 68px;
  height: 54px;
  padding: 6px 8px 5px;
  border: none;
  border-radius: 999px;
  background: transparent;
  color: rgba(60, 60, 67, 0.66);
  font: inherit;
  font-size: 11.5px;
  font-weight: 600;
  letter-spacing: -0.01em;
  line-height: 1.15;
  text-decoration: none;
  cursor: pointer;
  -webkit-tap-highlight-color: transparent;
  transition:
    transform var(--dur-2) var(--ease-spring),
    background-color var(--dur-2) var(--ease-out),
    color var(--dur-2) var(--ease-out),
    box-shadow var(--dur-2) var(--ease-out);
}

.dock-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 24px;
  height: 22px;
  color: rgba(60, 60, 67, 0.62);
  transition:
    color var(--dur-2) var(--ease-out),
    transform var(--dur-2) var(--ease-spring);
}

.dock-text {
  display: block;
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* 选中项：蓝色渐变胶囊高亮 */
.dock-item.is-active {
  color: #fff;
  background: linear-gradient(160deg, #4da3ff 0%, #007aff 54%, #0062cc 100%);
  box-shadow:
    0 12px 24px -10px rgba(0, 122, 255, 0.72),
    inset 0 1px 0 rgba(255, 255, 255, 0.35);
}

.dock-item.is-active .dock-icon {
  color: #fff;
}

.dock-active-dot {
  position: absolute;
  bottom: 4px;
  left: 50%;
  width: 4px;
  height: 4px;
  margin-left: -2px;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.92);
  box-shadow: 0 0 6px rgba(255, 255, 255, 0.9);
}

.dock-item.is-open {
  background: rgba(255, 255, 255, 0.86);
  color: var(--ios-blue);
}

/* 悬停：轻微上浮 / 放大 */
@media (hover: hover) {
  .dock-item:not(.is-active):hover {
    color: var(--c-ink);
    background: rgba(255, 255, 255, 0.72);
    box-shadow: 0 12px 24px -16px rgba(15, 23, 42, 0.42);
    transform: translateY(-3px) scale(1.045);
  }

  .dock-item:not(.is-active):hover .dock-icon {
    color: #007aff;
    transform: translateY(-1px) scale(1.06);
  }

  .dock-item.is-active:hover {
    transform: translateY(-3px) scale(1.04);
    box-shadow:
      0 18px 30px -12px rgba(0, 122, 255, 0.8),
      inset 0 1px 0 rgba(255, 255, 255, 0.38);
  }
}

.dock-item:active {
  transform: scale(0.95) !important;
}

.dock-item:focus-visible {
  outline: 2px solid var(--ios-blue);
  outline-offset: 2px;
}

/* Tooltip（悬停 / 键盘聚焦显示） */
.dock-item::after {
  content: attr(data-tooltip);
  position: absolute;
  bottom: calc(100% + 12px);
  left: 50%;
  z-index: 6;
  padding: 6px 11px;
  border: 1px solid rgba(255, 255, 255, 0.16);
  border-radius: 10px;
  background: rgba(28, 28, 30, 0.92);
  color: #fff;
  font-size: 11.5px;
  font-weight: 600;
  line-height: 1.3;
  white-space: nowrap;
  pointer-events: none;
  opacity: 0;
  transform: translateX(-50%) translateY(4px);
  box-shadow: 0 12px 28px -12px rgba(0, 0, 0, 0.55);
  backdrop-filter: blur(18px) saturate(160%);
  -webkit-backdrop-filter: blur(18px) saturate(160%);
  transition:
    opacity 0.18s var(--ease-out),
    transform 0.24s var(--ease-out);
}

.dock-item:hover::after,
.dock-item:focus-visible::after {
  opacity: 1;
  transform: translateX(-50%) translateY(0);
}

/* 弹出气泡时隐藏 Tooltip，避免与 Popover 叠在一起 */
.dock-item[aria-haspopup='menu'][aria-expanded='true']::after {
  opacity: 0;
}

/* ---------- 数据统计 Popover 气泡菜单 ---------- */
.dock-slot {
  position: relative;
  display: flex;
}

.dock-popover {
  position: absolute;
  bottom: calc(100% + 16px);
  left: 50%;
  z-index: 10;
  width: 270px;
  margin-left: -135px;
  padding: 10px;
  border: 1px solid rgba(255, 255, 255, 0.84);
  border-radius: 22px;
  background: rgba(255, 255, 255, 0.9);
  box-shadow:
    0 34px 80px -24px rgba(15, 23, 42, 0.48),
    0 6px 18px -10px rgba(15, 23, 42, 0.22),
    inset 0 1px 0 rgba(255, 255, 255, 0.95);
  backdrop-filter: blur(32px) saturate(185%);
  -webkit-backdrop-filter: blur(32px) saturate(185%);
  transform-origin: bottom center;
}

.dock-popover::after {
  content: '';
  position: absolute;
  bottom: -6px;
  left: 50%;
  width: 12px;
  height: 12px;
  margin-left: -6px;
  border-right: 1px solid rgba(255, 255, 255, 0.84);
  border-bottom: 1px solid rgba(255, 255, 255, 0.84);
  background: rgba(255, 255, 255, 0.92);
  transform: rotate(45deg);
  box-shadow: 4px 4px 8px -6px rgba(15, 23, 42, 0.3);
}

.dock-popover__title {
  margin: 2px 8px 8px;
  font-size: 11.5px;
  font-weight: 700;
  letter-spacing: 0.06em;
  color: var(--c-text-3);
  text-transform: uppercase;
}

.dock-popover-item {
  display: flex;
  align-items: center;
  gap: 11px;
  width: 100%;
  padding: 9px 10px;
  border: none;
  border-radius: 15px;
  background: transparent;
  color: var(--c-ink);
  font: inherit;
  text-align: left;
  cursor: pointer;
  transition:
    background-color var(--dur-2) var(--ease-out),
    transform var(--dur-1) var(--ease-out);
}

.dock-popover-item:hover {
  background: rgba(0, 122, 255, 0.08);
}

.dock-popover-item:active {
  transform: scale(0.975);
}

.dock-popover-item.is-active {
  background: rgba(0, 122, 255, 0.1);
}

.popover-item-icon {
  display: grid;
  place-items: center;
  flex: 0 0 auto;
  width: 34px;
  height: 34px;
  border-radius: 11px;
  color: #fff;
  background: linear-gradient(150deg, #62c9dd, #30b0c7);
  box-shadow: 0 8px 16px -10px rgba(48, 176, 199, 0.8);
}

.dock-popover-item:nth-of-type(2) .popover-item-icon {
  background: linear-gradient(150deg, #cf8ef0, #af52de);
  box-shadow: 0 8px 16px -10px rgba(175, 82, 222, 0.8);
}

.dock-popover-item[data-tab='employee'] .popover-item-icon {
  background: linear-gradient(150deg, #62c9dd, #30b0c7);
  box-shadow: 0 8px 16px -10px rgba(48, 176, 199, 0.8);
}

.dock-popover-item[data-tab='student'] .popover-item-icon {
  background: linear-gradient(150deg, #cf8ef0, #af52de);
  box-shadow: 0 8px 16px -10px rgba(175, 82, 222, 0.8);
}

.popover-item-text {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 1px;
  min-width: 0;
  line-height: 1.35;
}

.popover-item-text strong {
  font-size: 13.5px;
  font-weight: 650;
  color: var(--c-ink);
}

.popover-item-text small {
  font-size: 11.5px;
  color: var(--c-text-2);
}

.dock-popover-item.is-active .popover-item-text strong {
  color: var(--ios-blue-active);
}

.popover-item-check {
  flex: 0 0 auto;
  color: var(--ios-blue);
}

/* ---------- 状态胶囊 + 状态面板（Dock 右侧） ---------- */
.dock-status {
  position: absolute;
  top: 50%;
  left: calc(100% + 12px);
  transform: translateY(-50%);
  transition:
    opacity 0.2s var(--ease-out),
    transform 0.24s var(--ease-out),
    visibility 0.2s var(--ease-out);
}

.status-pill {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  height: 38px;
  padding: 0 13px;
  border: 1px solid rgba(255, 255, 255, 0.84);
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.68);
  color: var(--c-text);
  font: inherit;
  font-size: 12px;
  font-weight: 650;
  white-space: nowrap;
  cursor: pointer;
  box-shadow:
    0 16px 36px -20px rgba(15, 23, 42, 0.42),
    inset 0 1px 0 rgba(255, 255, 255, 0.9);
  backdrop-filter: blur(28px) saturate(180%);
  -webkit-backdrop-filter: blur(28px) saturate(180%);
  transition:
    transform var(--dur-2) var(--ease-spring),
    background-color var(--dur-2) var(--ease-out),
    box-shadow var(--dur-2) var(--ease-out);
}

.status-pill:hover {
  background: rgba(255, 255, 255, 0.9);
  transform: translateY(-2px);
}

.status-pill:active {
  transform: scale(0.96);
}

.status-pill:focus-visible {
  outline: 2px solid var(--ios-blue);
  outline-offset: 2px;
}

.status-pill-caret {
  color: var(--c-text-3);
  transition: transform var(--dur-2) var(--ease-out);
}

.status-pill[aria-expanded='true'] .status-pill-caret {
  transform: rotate(180deg);
}

.status-dot {
  flex: 0 0 auto;
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #8e8e93;
  transition: background-color var(--dur-3) var(--ease-out);
}

.status-dot.online {
  background: var(--ios-green);
  box-shadow: 0 0 0 3px rgba(52, 199, 89, 0.16);
  animation: ios-pulse 2.4s ease-out infinite;
}

.status-pill:not(.online) .status-pill-text {
  color: var(--c-text-2);
}

.status-panel {
  position: absolute;
  right: 0;
  /* 24px = 12px 视觉间距 + 胶囊垂直居中带来的偏移，保证面板整体在 Dock 上方 */
  bottom: calc(100% + 24px);
  z-index: 20;
  width: 264px;
  padding: 14px;
  border: 1px solid rgba(255, 255, 255, 0.84);
  border-radius: 22px;
  background: rgba(255, 255, 255, 0.92);
  box-shadow:
    0 34px 80px -24px rgba(15, 23, 42, 0.48),
    0 6px 18px -10px rgba(15, 23, 42, 0.22),
    inset 0 1px 0 rgba(255, 255, 255, 0.95);
  backdrop-filter: blur(32px) saturate(185%);
  -webkit-backdrop-filter: blur(32px) saturate(185%);
  transform-origin: bottom right;
}

.status-panel__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.status-panel__title {
  display: flex;
  align-items: center;
  gap: 7px;
  min-width: 0;
}

.status-panel__title strong {
  font-size: 13.5px;
  font-weight: 700;
  color: var(--c-ink);
  white-space: nowrap;
}

.status-badge {
  flex: 0 0 auto;
  padding: 3px 9px;
  border-radius: 999px;
  background: rgba(120, 120, 128, 0.12);
  color: var(--c-text-2);
  font-size: 10.5px;
  font-weight: 700;
  letter-spacing: 0.02em;
}

.status-badge.online {
  background: rgba(52, 199, 89, 0.14);
  color: #248a3d;
}

.status-panel__detail {
  margin: 7px 0 0;
  font-size: 11.5px;
  color: var(--c-text-2);
}

.status-panel__stats {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 6px;
  margin-top: 11px;
  padding-top: 11px;
  border-top: 1px solid rgba(60, 60, 67, 0.08);
}

.status-stat {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 1px;
  padding: 7px 2px;
  border-radius: 12px;
  background: rgba(120, 120, 128, 0.07);
}

.status-stat strong {
  font-size: 15px;
  font-weight: 750;
  line-height: 1.2;
  color: var(--c-ink);
  font-variant-numeric: tabular-nums;
}

.status-stat span {
  font-size: 10.5px;
  color: var(--c-text-2);
}

.status-panel__foot {
  display: flex;
  justify-content: space-between;
  gap: 8px;
  margin: 10px 0 0;
  font-size: 10.5px;
  color: var(--c-text-3);
}

/* ---------- 弹出动效 ---------- */
.dock-pop-enter-active,
.dock-pop-leave-active {
  transition:
    opacity 0.22s var(--ease-out),
    transform 0.34s var(--ease-spring);
}

.dock-pop-enter-from,
.dock-pop-leave-to {
  opacity: 0;
  transform: translateY(10px) scale(0.94);
}

/* =========================================================
   响应式
   ========================================================= */
@media (max-width: 1080px) {
  .today-full {
    display: none;
  }

  .today-short {
    display: inline;
  }
}

@media (max-width: 900px) {
  .dock-layer {
    bottom: calc(14px + env(safe-area-inset-bottom, 0px));
    width: calc(100vw - 20px);
  }

  .dock {
    width: 100%;
    justify-content: space-between;
    gap: 0;
    padding: 6px;
  }

  .dock-item {
    flex: 1 1 0;
    min-width: 0;
    height: 50px;
    padding: 5px 2px 4px;
    font-size: 10.5px;
    gap: 2px;
  }

  .dock-icon {
    height: 20px;
  }

  .dock-text {
    font-size: 10.5px;
  }

  /* 窄屏：状态胶囊收纳到 Dock 右上方，不撑宽底栏 */
  .dock-status {
    top: auto;
    right: 2px;
    bottom: calc(100% + 10px);
    left: auto;
    transform: none;
  }

  .status-pill {
    height: 34px;
    padding: 0 11px;
    font-size: 11.5px;
  }

  /* 移动端 Popover 展开时临时收起状态胶囊，避免气泡与胶囊在窄屏上叠在一起 */
  .dock-layer.is-popover-open .dock-status {
    visibility: hidden;
    opacity: 0;
    transform: translateY(6px);
    pointer-events: none;
  }

  .status-panel {
    right: 0;
    bottom: calc(100% + 10px);
    width: 252px;
  }

  .dock-popover {
    right: -6px;
    left: auto;
    width: 252px;
    margin-left: 0;
  }

  .dock-popover::after {
    right: 30px;
    left: auto;
    margin-left: 0;
  }

  .topbar {
    position: sticky;
    top: 8px;
    width: calc(100% - 28px);
    height: 54px;
    margin-top: 10px;
    padding: 0 8px 0 10px;
  }

  .page-wrap {
    padding: 18px 14px 148px;
  }

  .brand-logo {
    width: 32px;
    height: 32px;
    border-radius: 10px;
    font-size: 17px;
  }

  .brand-sub {
    font-size: 9.5px;
  }

  .topbar-divider {
    height: 20px;
  }
}

@media (max-width: 640px) {
  .topbar {
    gap: 8px;
    height: 52px;
    padding: 0 6px 0 9px;
  }

  .brand-text {
    line-height: 1.2;
  }

  .brand-sub,
  .crumb-root,
  .crumb-sep,
  .crumb-icon,
  .user-name,
  .user-caret {
    display: none;
  }

  .crumb {
    flex: 1;
    min-width: 0;
    font-size: 12.5px;
  }

  .topbar-right {
    gap: 8px;
  }

  .today {
    font-size: 11px;
    gap: 3px;
  }

  .today-icon {
    display: none;
  }

  .user-chip {
    gap: 0;
    padding: 2px;
    border-color: transparent;
    background: transparent;
  }

  .user-chip:hover {
    background: transparent;
    box-shadow: none;
  }

  .user-avatar {
    width: 30px;
    height: 30px;
  }

  .page-wrap {
    padding: 14px 12px 146px;
  }
}

@media (max-width: 380px) {
  .dock-item {
    font-size: 9.5px;
  }

  .dock-text {
    font-size: 9.5px;
  }

  .dock-icon :deep(.el-icon),
  .dock-icon .el-icon {
    font-size: 17px !important;
  }
}

/* 不支持 backdrop-filter 时的回退 */
@supports not ((backdrop-filter: blur(1px)) or (-webkit-backdrop-filter: blur(1px))) {
  .topbar,
  .dock,
  .dock-popover,
  .status-pill,
  .status-panel {
    background: rgba(255, 255, 255, 0.97);
  }
}

@media (prefers-reduced-motion: reduce) {
  .dock-item,
  .dock-icon,
  .status-pill,
  .dock-popover,
  .status-panel {
    transition-duration: 0.01ms !important;
  }
}
</style>
