<script setup>
/**
 * iOS 风格居中模态窗口（系统统一弹窗容器）
 *
 * 结构：固定 Header（标题 + 圆形关闭按钮）/ 可滚动 Body / 固定 Footer。
 * 桌面端居中卡片（默认宽 720px、最大高度 85vh、圆角 24px、毛玻璃质感）；
 * ≤640px 自动变为底部 Sheet（全宽、顶部圆角、自下滑入）。
 *
 * 用法：
 *   <IosModal v-model="visible" title="编辑学员" :width="720" :close-on-click-modal="false">
 *     ...body...
 *     <template #footer>
 *       <div class="ios-modal-actions">
 *         <el-button @click="visible = false">取消</el-button>
 *         <el-button type="primary" @click="submit">保存修改</el-button>
 *       </div>
 *     </template>
 *   </IosModal>
 */
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { Close } from '@element-plus/icons-vue'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  title: { type: String, default: '' },
  description: { type: String, default: '' },
  /** 桌面端宽度：数字（px）或 CSS 长度；默认 720px */
  width: { type: [Number, String], default: 720 },
  closeOnClickModal: { type: Boolean, default: true },
  closeOnPressEscape: { type: Boolean, default: true },
  bodyClass: { type: [String, Array, Object], default: '' },
  hideFooter: { type: Boolean, default: false },
  zIndex: { type: Number, default: 2000 }
})

const emit = defineEmits(['update:modelValue', 'close', 'closed', 'opened'])

const panelRef = ref(null)
const visible = computed(() => props.modelValue)
const widthCss = computed(() =>
  typeof props.width === 'number' ? `${props.width}px` : String(props.width)
)
const panelStyle = computed(() => ({
  '--ios-modal-width': widthCss.value,
  zIndex: props.zIndex
}))

/* ---------- body 滚动锁定（组件间共享计数，避免嵌套/快速切换时提前恢复） ---------- */
let locked = false
let previousOverflow = ''
let previousPaddingRight = ''

function lockScroll() {
  if (locked) return
  locked = true
  previousOverflow = document.body.style.overflow
  previousPaddingRight = document.body.style.paddingRight
  const scrollbarWidth = window.innerWidth - document.documentElement.clientWidth
  document.body.style.overflow = 'hidden'
  if (scrollbarWidth > 0) document.body.style.paddingRight = `${scrollbarWidth}px`
}

function unlockScroll() {
  if (!locked) return
  locked = false
  document.body.style.overflow = previousOverflow
  document.body.style.paddingRight = previousPaddingRight
}

/* ---------- 焦点管理 ---------- */
let lastFocused = null

function focusPanel() {
  nextTick(() => {
    panelRef.value?.focus?.({ preventScroll: true })
  })
}

function restoreFocus() {
  const target = lastFocused
  lastFocused = null
  if (target && typeof target.focus === 'function' && document.contains(target)) {
    target.focus({ preventScroll: true })
  }
}

/* ---------- 关闭 ---------- */
function requestClose() {
  if (!visible.value) return
  emit('close')
  emit('update:modelValue', false)
}

function onBackdropClick() {
  if (props.closeOnClickModal) requestClose()
}

/* ---------- 键盘：Esc 关闭 + Tab 焦点圈定在窗口内 ---------- */
function focusableElements() {
  if (!panelRef.value) return []
  return Array.from(
    panelRef.value.querySelectorAll(
      'a[href], button:not([disabled]), input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])'
    )
  ).filter((el) => el.offsetParent !== null || el === document.activeElement)
}

function onKeydown(event) {
  if (!visible.value) return
  if (event.key === 'Escape') {
    if (!props.closeOnPressEscape) {
      event.stopPropagation()
      return
    }
    event.stopPropagation()
    requestClose()
    return
  }
  if (event.key !== 'Tab') return
  const items = focusableElements()
  if (!items.length) {
    event.preventDefault()
    panelRef.value?.focus?.()
    return
  }
  const first = items[0]
  const last = items[items.length - 1]
  const active = document.activeElement
  if (event.shiftKey && (active === first || active === panelRef.value || !panelRef.value?.contains(active))) {
    event.preventDefault()
    last.focus()
  } else if (!event.shiftKey && (active === last || !panelRef.value?.contains(active))) {
    event.preventDefault()
    first.focus()
  }
}

function bindGlobalListeners() {
  window.addEventListener('keydown', onKeydown, true)
}

function unbindGlobalListeners() {
  window.removeEventListener('keydown', onKeydown, true)
}

/* ---------- 打开 / 关闭生命周期 ---------- */
watch(
  () => props.modelValue,
  (open) => {
    if (open) {
      if (typeof document !== 'undefined') {
        lastFocused = document.activeElement
        lockScroll()
        bindGlobalListeners()
        focusPanel()
      }
    } else {
      unbindGlobalListeners()
      unlockScroll()
    }
  },
  { immediate: true }
)

onBeforeUnmount(() => {
  unbindGlobalListeners()
  unlockScroll()
})

function onAfterEnter() {
  emit('opened')
}

function onAfterLeave() {
  restoreFocus()
  emit('closed')
}
</script>

<template>
  <Teleport to="body">
    <Transition name="ios-modal" @after-enter="onAfterEnter" @after-leave="onAfterLeave">
      <div v-if="visible" class="ios-modal-root" role="presentation">
        <div class="ios-modal-backdrop" data-ios-modal-backdrop @click="onBackdropClick" />
        <div class="ios-modal-viewport">
          <section
            ref="panelRef"
            class="ios-modal-panel"
            role="dialog"
            aria-modal="true"
            :aria-label="title || '对话框'"
            :style="panelStyle"
            tabindex="-1"
            data-ios-modal
          >
            <header class="ios-modal-header" data-ios-modal-header>
              <div class="ios-modal-heading">
                <h2 class="ios-modal-title">{{ title }}</h2>
                <p v-if="description" class="ios-modal-description">{{ description }}</p>
              </div>
              <button type="button" class="ios-modal-close" aria-label="关闭窗口" @click="requestClose">
                <el-icon :size="17"><Close /></el-icon>
              </button>
            </header>

            <div class="ios-modal-body" :class="bodyClass" data-ios-modal-body>
              <slot />
            </div>

            <footer v-if="!hideFooter" class="ios-modal-footer" data-ios-modal-footer>
              <slot name="footer" />
            </footer>
          </section>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>

<style>
/* 非 scoped：类名均带 ios-modal- 前缀，供 Teleport 到 body 的窗口与全局验收脚本使用 */
.ios-modal-root {
  position: fixed;
  inset: 0;
  z-index: 2000;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 24px;
}

.ios-modal-backdrop {
  position: absolute;
  inset: 0;
  background: rgba(15, 20, 32, 0.38);
  backdrop-filter: blur(16px) saturate(140%);
  -webkit-backdrop-filter: blur(16px) saturate(140%);
}

.ios-modal-viewport {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  max-height: 100%;
  pointer-events: none;
}

.ios-modal-panel {
  display: flex;
  flex-direction: column;
  width: min(var(--ios-modal-width, 720px), calc(100vw - 48px));
  max-height: 85vh;
  max-height: 85dvh;
  overflow: hidden;
  color: var(--c-ink, #1c1c1e);
  background: rgba(247, 247, 250, 0.94);
  border: 1px solid rgba(255, 255, 255, 0.82);
  border-radius: 24px;
  box-shadow:
    0 40px 100px -30px rgba(15, 23, 42, 0.55),
    0 12px 32px -16px rgba(15, 23, 42, 0.28),
    inset 0 1px 0 rgba(255, 255, 255, 0.95);
  backdrop-filter: blur(32px) saturate(180%);
  -webkit-backdrop-filter: blur(32px) saturate(180%);
  pointer-events: auto;
  outline: none;
  will-change: transform, opacity;
}

/* 窗口打开时程序化聚焦面板，不需要全局键盘焦点描边 */
.ios-modal-panel:focus,
.ios-modal-panel:focus-visible {
  outline: none;
}

/* ---------- 固定 Header ---------- */
.ios-modal-header {
  display: flex;
  flex: 0 0 auto;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  padding: 22px 24px 14px;
  border-bottom: 1px solid rgba(60, 60, 67, 0.07);
  background: linear-gradient(180deg, rgba(255, 255, 255, 0.72), rgba(255, 255, 255, 0.36));
}

.ios-modal-heading {
  min-width: 0;
}

.ios-modal-title {
  margin: 0;
  font-size: 21px;
  font-weight: 750;
  line-height: 1.3;
  letter-spacing: -0.022em;
  color: var(--c-ink, #1c1c1e);
}

.ios-modal-description {
  margin: 5px 0 0;
  font-size: 12.5px;
  line-height: 1.55;
  color: var(--c-text-2, rgba(60, 60, 67, 0.62));
}

.ios-modal-close {
  display: inline-flex;
  flex: 0 0 auto;
  align-items: center;
  justify-content: center;
  width: 34px;
  height: 34px;
  margin-top: -2px;
  border: 1px solid rgba(60, 60, 67, 0.06);
  border-radius: 50%;
  background: rgba(120, 120, 128, 0.12);
  color: rgba(60, 60, 67, 0.72);
  cursor: pointer;
  transition:
    background-color 0.2s cubic-bezier(0.22, 0.61, 0.36, 1),
    color 0.2s cubic-bezier(0.22, 0.61, 0.36, 1),
    transform 0.14s cubic-bezier(0.22, 0.61, 0.36, 1);
}

.ios-modal-close:hover {
  background: rgba(120, 120, 128, 0.22);
  color: #1c1c1e;
}

.ios-modal-close:active {
  transform: scale(0.9);
}

.ios-modal-close:focus-visible {
  outline: 2px solid #007aff;
  outline-offset: 2px;
}

/* ---------- 可滚动 Body ---------- */
.ios-modal-body {
  position: relative;
  flex: 1 1 auto;
  min-height: 0;
  padding: 16px 24px 22px;
  overflow-x: hidden;
  overflow-y: auto;
  overscroll-behavior: contain;
  -webkit-overflow-scrolling: touch;
  scrollbar-width: thin;
  scrollbar-color: rgba(120, 120, 128, 0.32) transparent;
}

.ios-modal-body::-webkit-scrollbar {
  width: 8px;
}

.ios-modal-body::-webkit-scrollbar-thumb {
  border: 2px solid transparent;
  border-radius: 999px;
  background: rgba(120, 120, 128, 0.32);
  background-clip: padding-box;
}

/* ---------- 固定 Footer ---------- */
.ios-modal-footer {
  display: flex;
  flex: 0 0 auto;
  align-items: center;
  justify-content: flex-end;
  gap: 10px;
  padding: 14px 24px 18px;
  border-top: 1px solid rgba(60, 60, 67, 0.08);
  background: linear-gradient(180deg, rgba(255, 255, 255, 0.55), rgba(255, 255, 255, 0.88));
}

/* ---------- 动效：卡片缩放上浮 + 遮罩淡入 ---------- */
.ios-modal-enter-active,
.ios-modal-leave-active {
  transition: opacity 0.28s cubic-bezier(0.22, 0.61, 0.36, 1);
}

.ios-modal-enter-active .ios-modal-panel,
.ios-modal-leave-active .ios-modal-panel {
  transition:
    transform 0.44s cubic-bezier(0.32, 0.72, 0, 1),
    opacity 0.3s cubic-bezier(0.22, 0.61, 0.36, 1);
}

.ios-modal-enter-active .ios-modal-backdrop,
.ios-modal-leave-active .ios-modal-backdrop {
  transition: opacity 0.3s cubic-bezier(0.22, 0.61, 0.36, 1);
}

.ios-modal-enter-from,
.ios-modal-leave-to {
  opacity: 0;
}

.ios-modal-enter-from .ios-modal-backdrop,
.ios-modal-leave-to .ios-modal-backdrop {
  opacity: 0;
}

.ios-modal-enter-from .ios-modal-panel {
  opacity: 0;
  transform: translateY(22px) scale(0.96);
}

.ios-modal-leave-to .ios-modal-panel {
  opacity: 0;
  transform: translateY(12px) scale(0.98);
}

/* ---------- 窄屏：底部 Sheet / 全宽卡片 ---------- */
@media (max-width: 640px) {
  .ios-modal-root {
    align-items: flex-end;
    padding: 0;
  }

  .ios-modal-viewport {
    align-items: flex-end;
  }

  .ios-modal-panel {
    width: 100%;
    max-width: 100%;
    max-height: 92vh;
    max-height: 92dvh;
    border: none;
    border-radius: 24px 24px 0 0;
    box-shadow:
      0 -30px 80px -30px rgba(15, 23, 42, 0.5),
      inset 0 1px 0 rgba(255, 255, 255, 0.95);
    animation: ios-sheet-in 0.46s cubic-bezier(0.32, 0.72, 0, 1) both;
  }

  .ios-modal-enter-from .ios-modal-panel,
  .ios-modal-leave-to .ios-modal-panel {
    opacity: 1;
    transform: translateY(100%);
  }

  .ios-modal-header {
    padding: 18px 18px 12px;
  }

  .ios-modal-title {
    font-size: 19px;
  }

  .ios-modal-body {
    padding: 14px 16px 18px;
  }

  .ios-modal-footer {
    padding: 12px 16px calc(14px + env(safe-area-inset-bottom, 0px));
  }
}

@keyframes ios-sheet-in {
  from {
    transform: translateY(100%);
  }
  to {
    transform: translateY(0);
  }
}

@media (prefers-reduced-motion: reduce) {
  .ios-modal-enter-active,
  .ios-modal-leave-active,
  .ios-modal-enter-active .ios-modal-panel,
  .ios-modal-leave-active .ios-modal-panel,
  .ios-modal-enter-active .ios-modal-backdrop,
  .ios-modal-leave-active .ios-modal-backdrop {
    transition-duration: 0.01ms !important;
  }

  .ios-modal-panel {
    animation: none !important;
  }
}

/* 不支持 backdrop-filter 时的回退：白色实体卡片 */
@supports not ((backdrop-filter: blur(1px)) or (-webkit-backdrop-filter: blur(1px))) {
  .ios-modal-panel {
    background: #ffffff;
  }

  .ios-modal-backdrop {
    background: rgba(15, 20, 32, 0.48);
  }
}
</style>
