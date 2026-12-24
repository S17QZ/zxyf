<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'

import { fetchLogs } from '@/api/log'
import { formatDateTimeSeconds, formatNumber } from '@/utils/format'

import PageHeader from '@/components/PageHeader.vue'
import EmployeeAvatar from '@/components/EmployeeAvatar.vue'
import EmptyState from '@/components/EmptyState.vue'
import ErrorState from '@/components/ErrorState.vue'
import IosModal from '@/components/IosModal.vue'

const filters = reactive({
  page: 1,
  pageSize: 10
})

/* ---------- 列表状态 ---------- */
const loading = ref(false)
const loadError = ref('')
const rows = ref([])
const total = ref(0)
const refreshing = ref(false)

const narrow = ref(false)
const paginationLayout = computed(() =>
  narrow.value ? 'prev, pager, next' : 'total, sizes, prev, pager, next, jumper'
)
const pageSizes = [10, 20, 50]

function syncViewport() {
  narrow.value = window.innerWidth <= 720
}

function buildParams() {
  return { page: filters.page, pageSize: filters.pageSize }
}

async function load(silent = false) {
  loading.value = true
  loadError.value = ''
  try {
    let data = await fetchLogs(buildParams(), { silent: true })
    const nextTotal = Number(data?.total) || 0
    const maxPage = Math.max(1, Math.ceil(nextTotal / filters.pageSize))
    if (filters.page > maxPage) {
      filters.page = maxPage
      data = await fetchLogs(buildParams(), { silent: true })
    }
    rows.value = data?.rows || []
    total.value = Number(data?.total) || 0
  } catch (error) {
    rows.value = []
    total.value = 0
    loadError.value = error?.message || '操作日志加载失败'
    if (!silent) {
      ElMessage.error(loadError.value)
    }
  } finally {
    loading.value = false
  }
}

async function refresh() {
  if (refreshing.value) return
  refreshing.value = true
  await load(true)
  refreshing.value = false
}

function handleSizeChange() {
  filters.page = 1
  load()
}

function handleCurrentChange() {
  load()
}

/* ---------- 展示辅助 ---------- */
function shortClassName(className) {
  const text = String(className || '')
  if (!text) return '—'
  const parts = text.split('.')
  return parts[parts.length - 1] || text
}

function fullMethod(row) {
  return `${row?.className || '—'}.${row?.methodName || '—'}`
}

function truncateText(value, max = 66) {
  const text = value === null || value === undefined ? '' : String(value)
  if (!text) return ''
  return text.length > max ? `${text.slice(0, max)}…` : text
}

function costText(costTime) {
  const value = Number(costTime)
  return `${Number.isFinite(value) ? value : 0} ms`
}

function costTone(costTime) {
  const ms = Number(costTime) || 0
  if (ms < 50) return 'emerald'
  if (ms < 200) return 'sky'
  if (ms < 1000) return 'amber'
  return 'pink'
}

function operatorName(row) {
  if (row?.operateEmpName) return row.operateEmpName
  if (row?.operateEmpId) return `员工 #${row.operateEmpId}`
  return '未知操作人'
}

/* ---------- 详情弹窗（展开查看完整参数与返回值） ---------- */
const detailVisible = ref(false)
const detailRow = ref(null)

function openDetail(row) {
  detailRow.value = row
  detailVisible.value = true
}

onMounted(() => {
  syncViewport()
  window.addEventListener('resize', syncViewport)
  load()
})

onBeforeUnmount(() => window.removeEventListener('resize', syncViewport))
</script>

<template>
  <div class="logs-page">
    <PageHeader
      title="操作日志"
      description="记录员工、部门、班级与学员的新增 / 修改 / 删除等写操作，可按页查看操作人、参数、返回值与耗时。"
    >
      <template #actions>
        <el-button :icon="Refresh" :loading="refreshing" @click="refresh">刷新</el-button>
      </template>
    </PageHeader>

    <!-- 列表区 -->
    <section class="panel table-panel">
      <div class="table-toolbar">
        <div class="toolbar-title">
          <span class="toolbar-glyph" aria-hidden="true">
            <el-icon :size="15"><Document /></el-icon>
          </span>
          <h2>日志列表</h2>
          <span class="count-badge">共 {{ formatNumber(total) }} 条</span>
        </div>
        <div class="toolbar-note">
          <el-icon><InfoFilled /></el-icon>
          <span>按操作时间倒序，最新操作在前</span>
        </div>
      </div>

      <ErrorState
        v-if="loadError && !loading"
        class="table-state"
        title="操作日志加载失败"
        :description="loadError"
        @retry="load()"
      />

      <template v-else>
        <p v-if="rows.length" class="table-scroll-hint">左右滑动查看完整表格</p>
        <el-table v-loading="loading" :data="rows" row-key="id" class="log-table">
          <el-table-column label="操作人" min-width="116">
            <template #default="{ row }">
              <div class="operator-cell">
                <EmployeeAvatar :name="row.operateEmpName || '未知'" :size="30" />
                <div class="operator-text">
                  <span class="operator-name" :class="{ 'operator-name--muted': !row.operateEmpName }">
                    {{ operatorName(row) }}
                  </span>
                  <span v-if="row.operateEmpName && row.operateEmpId" class="operator-id">
                    ID · {{ row.operateEmpId }}
                  </span>
                </div>
              </div>
            </template>
          </el-table-column>

          <el-table-column label="操作时间" min-width="168">
            <template #default="{ row }">
              <span class="log-time">{{ formatDateTimeSeconds(row.operateTime) }}</span>
            </template>
          </el-table-column>

          <el-table-column label="类名.方法名" min-width="210">
            <template #default="{ row }">
              <div class="method-cell">
                <div class="method-line" :title="fullMethod(row)">
                  <span class="method-class">{{ shortClassName(row.className) }}</span>
                  <span class="method-dot">.</span>
                  <span class="method-fn">{{ row.methodName || '—' }}</span>
                </div>
                <el-tooltip
                  :content="fullMethod(row)"
                  placement="top"
                  :show-after="300"
                  popper-class="log-tooltip"
                >
                  <span class="method-full">{{ fullMethod(row) }}</span>
                </el-tooltip>
              </div>
            </template>
          </el-table-column>

          <el-table-column label="参数" min-width="190">
            <template #default="{ row }">
              <div class="log-text-cell">
                <el-tooltip
                  v-if="row.methodParams"
                  :content="String(row.methodParams)"
                  placement="top"
                  :show-after="300"
                  popper-class="log-tooltip"
                >
                  <span class="log-text">{{ truncateText(row.methodParams) }}</span>
                </el-tooltip>
                <span v-else class="muted-text">—</span>
              </div>
            </template>
          </el-table-column>

          <el-table-column label="返回值" min-width="190">
            <template #default="{ row }">
              <div class="log-text-cell">
                <el-tooltip
                  v-if="row.returnValue"
                  :content="String(row.returnValue)"
                  placement="top"
                  :show-after="300"
                  popper-class="log-tooltip"
                >
                  <span class="log-text" :class="{ 'log-text--error': String(row.returnValue).startsWith('异常') }">
                    {{ truncateText(row.returnValue) }}
                  </span>
                </el-tooltip>
                <span v-else class="muted-text">—</span>
              </div>
            </template>
          </el-table-column>

          <el-table-column label="耗时" width="96" align="right">
            <template #default="{ row }">
              <span class="soft-tag cost-tag" :data-tone="costTone(row.costTime)">{{ costText(row.costTime) }}</span>
            </template>
          </el-table-column>

          <el-table-column label="操作" width="82" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" class="detail-link" @click="openDetail(row)">详情</el-button>
            </template>
          </el-table-column>

          <template #empty>
            <EmptyState
              v-if="!loading"
              icon="Document"
              title="还没有操作日志"
              description="新增、修改、删除员工 / 部门 / 班级 / 学员后，操作记录会出现在这里。"
            >
              <el-button :icon="Refresh" @click="load()">刷新试试</el-button>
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

    <!-- 日志详情（展开查看完整参数与返回值） -->
    <IosModal
      v-model="detailVisible"
      title="操作日志详情"
      :width="760"
      :close-on-click-modal="false"
    >
      <div v-if="detailRow" class="log-detail">
        <div class="detail-grid">
          <div class="detail-item">
            <span class="detail-label">操作人</span>
            <strong class="detail-value">
              {{ operatorName(detailRow) }}
              <em v-if="detailRow.operateEmpId">（ID {{ detailRow.operateEmpId }}）</em>
            </strong>
          </div>
          <div class="detail-item">
            <span class="detail-label">操作时间</span>
            <strong class="detail-value">{{ formatDateTimeSeconds(detailRow.operateTime) }}</strong>
          </div>
          <div class="detail-item">
            <span class="detail-label">耗时</span>
            <strong class="detail-value">{{ costText(detailRow.costTime) }}</strong>
          </div>
          <div class="detail-item">
            <span class="detail-label">日志 ID</span>
            <strong class="detail-value">#{{ detailRow.id }}</strong>
          </div>
          <div class="detail-item detail-item--wide">
            <span class="detail-label">类名.方法名</span>
            <strong class="detail-value detail-value--mono">{{ fullMethod(detailRow) }}</strong>
          </div>
          <div class="detail-item detail-item--wide detail-item--code">
            <span class="detail-label">操作参数</span>
            <pre class="detail-pre">{{ detailRow.methodParams || '—' }}</pre>
          </div>
          <div class="detail-item detail-item--wide detail-item--code">
            <span class="detail-label">返回值</span>
            <pre class="detail-pre">{{ detailRow.returnValue || '—' }}</pre>
          </div>
        </div>
      </div>
      <template #footer>
        <div class="ios-modal-actions">
          <el-button type="primary" @click="detailVisible = false">关闭</el-button>
        </div>
      </template>
    </IosModal>
  </div>
</template>

<style scoped>
.logs-page {
  min-width: 0;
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

.toolbar-glyph {
  display: grid;
  place-items: center;
  flex: 0 0 auto;
  width: 30px;
  height: 30px;
  border-radius: 10px;
  color: #fff;
  background: linear-gradient(145deg, #b6b6bd, #8e8e93);
  box-shadow:
    0 8px 16px -10px rgba(60, 60, 67, 0.7),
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

/* 说明胶囊：iOS 轻量分组脚注 */
.toolbar-note {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 30px;
  padding: 0 12px;
  border: 1px solid var(--glass-border);
  border-radius: var(--radius-pill);
  background: rgba(255, 255, 255, 0.42);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.7);
  font-size: 12px;
  font-weight: 550;
  color: var(--c-text-2);
  white-space: nowrap;
}

.toolbar-note .el-icon {
  color: var(--ios-blue);
  font-size: 14px;
}

.table-state {
  border-top: 1px solid var(--c-border);
}

.log-table {
  width: 100%;
}

.log-table :deep(.el-table__header th.el-table__cell) {
  padding: 11px 0;
}

.log-table :deep(.el-table__body td.el-table__cell) {
  padding: 13px 0;
}

.log-table :deep(.detail-link) {
  height: 30px;
  min-height: 30px;
  padding: 0 10px;
  border-radius: 9px;
}

/* ---------- 操作人 ---------- */
.operator-cell {
  display: flex;
  align-items: center;
  gap: 9px;
  min-width: 0;
}

.operator-text {
  display: flex;
  flex-direction: column;
  min-width: 0;
  line-height: 1.35;
}

.operator-name {
  font-weight: 650;
  color: var(--c-ink);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.operator-name--muted {
  color: var(--c-text-3);
  font-weight: 500;
}

.operator-id {
  margin-top: 2px;
  font-family: var(--font-mono);
  font-size: 11px;
  color: var(--c-text-3);
  white-space: nowrap;
}

/* ---------- 时间 / 方法 ---------- */
.log-time {
  color: var(--c-text-2);
  font-size: 13px;
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.method-cell {
  display: flex;
  flex-direction: column;
  min-width: 0;
  line-height: 1.35;
}

.method-line {
  display: flex;
  align-items: baseline;
  min-width: 0;
  font-size: 13px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.method-class {
  min-width: 0;
  font-weight: 650;
  color: var(--c-text);
  overflow: hidden;
  text-overflow: ellipsis;
}

.method-dot {
  color: var(--c-text-3);
}

.method-fn {
  min-width: 0;
  font-family: var(--font-mono);
  font-size: 12.5px;
  font-weight: 600;
  color: var(--ios-blue-active);
  overflow: hidden;
  text-overflow: ellipsis;
}

.method-full {
  margin-top: 2px;
  font-family: var(--font-mono);
  font-size: 10.5px;
  color: var(--c-text-3);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  cursor: default;
}

/* ---------- 参数 / 返回值 ---------- */
.log-text-cell {
  min-width: 0;
}

.log-text {
  display: block;
  font-family: var(--font-mono);
  font-size: 11.5px;
  color: var(--c-text-2);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  cursor: default;
}

.log-text--error {
  color: var(--ios-red);
}

.muted-text {
  color: var(--c-text-3);
}

/* ---------- 耗时：iOS 语义色（绿 / 青 / 橙 / 红） ---------- */
.cost-tag {
  height: 24px;
  padding: 0 9px;
  border-radius: var(--radius-pill);
  font-family: var(--font-mono);
  font-size: 11.5px;
  font-variant-numeric: tabular-nums;
  letter-spacing: -0.01em;
}

.cost-tag[data-tone='emerald'] {
  background: rgba(52, 199, 89, 0.14);
  color: #1f8f3d;
}

.cost-tag[data-tone='sky'] {
  background: rgba(48, 176, 199, 0.14);
  color: #1b7f92;
}

.cost-tag[data-tone='amber'] {
  background: rgba(255, 149, 0, 0.15);
  color: #b26a00;
}

.cost-tag[data-tone='pink'] {
  background: rgba(255, 59, 48, 0.13);
  color: #c82e25;
}

/* ---------- 分页 ---------- */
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

/* ---------- 详情弹窗：白色网格卡片 + 深色代码块 ---------- */
.log-detail {
  min-width: 0;
}

.detail-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.detail-item {
  display: flex;
  flex-direction: column;
  gap: 5px;
  min-width: 0;
  padding: 13px 15px;
  border: 1px solid rgba(60, 60, 67, 0.08);
  border-radius: 18px;
  background: #ffffff;
  box-shadow:
    0 1px 2px rgba(15, 23, 42, 0.03),
    0 12px 28px -26px rgba(15, 23, 42, 0.36);
}

.detail-item--wide {
  grid-column: 1 / -1;
}

.detail-item--code {
  gap: 8px;
}

.detail-label {
  font-size: 11.5px;
  font-weight: 650;
  letter-spacing: 0.02em;
  color: var(--c-text-3);
}

.detail-value {
  font-size: 14px;
  font-weight: 650;
  color: var(--c-ink);
  word-break: break-all;
}

.detail-value em {
  font-style: normal;
  font-weight: 500;
  font-size: 12px;
  color: var(--c-text-3);
}

.detail-value--mono {
  font-family: var(--font-mono);
  font-size: 12.5px;
  font-weight: 550;
  line-height: 1.55;
  letter-spacing: -0.01em;
  color: var(--ios-blue-active);
}

.detail-pre {
  max-width: 100%;
  max-height: 220px;
  margin: 0;
  padding: 12px 14px;
  border: 1px solid rgba(255, 255, 255, 0.06);
  border-radius: 12px;
  background: #1c1c1e;
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.06);
  font-family: var(--font-mono);
  font-size: 12px;
  line-height: 1.65;
  color: #f5f5f7;
  tab-size: 2;
  white-space: pre;
  overflow-x: auto;
  overflow-y: auto;
  overscroll-behavior: contain;
  -webkit-overflow-scrolling: touch;
  scrollbar-width: thin;
  scrollbar-color: rgba(255, 255, 255, 0.3) transparent;
}

.detail-pre::-webkit-scrollbar {
  width: 8px;
  height: 8px;
}

.detail-pre::-webkit-scrollbar-thumb {
  border: 2px solid transparent;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.3);
  background-clip: padding-box;
}

.detail-pre::-webkit-scrollbar-corner {
  background: transparent;
}

/* 长文本 tooltip（teleport 到 body，需用 :global 穿透 scoped） */
:global(.log-tooltip.el-popper) {
  max-width: min(460px, calc(100vw - 32px));
  max-height: 320px;
  overflow: auto;
  white-space: pre-wrap;
  word-break: break-all;
  line-height: 1.65;
  font-size: 12.5px;
  font-family: var(--font-mono);
}

@media (max-width: 720px) {
  .table-toolbar {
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

  .toolbar-note {
    height: 28px;
    padding: 0 10px;
    font-size: 11.5px;
  }

  .log-table :deep(.el-table__header th.el-table__cell) {
    padding: 10px 0;
  }

  .log-table :deep(.el-table__body td.el-table__cell) {
    padding: 11px 0;
  }

  .log-table :deep(.cell) {
    padding: 0 10px;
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

  .detail-grid {
    grid-template-columns: minmax(0, 1fr);
  }

  .detail-pre {
    max-height: 180px;
    font-size: 11.5px;
  }
}
</style>
