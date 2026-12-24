<script setup>
/**
 * iOS 风格确认弹窗（统一确认入口，基于 IosModal 居中窗口）
 * 通过 `@/utils/confirm` 的 iosConfirm() 命令式调用，也可直接作为组件使用。
 */
import { ref } from 'vue'
import { InfoFilled, WarningFilled } from '@element-plus/icons-vue'
import IosModal from './IosModal.vue'

defineProps({
  title: { type: String, default: '确认操作' },
  message: { type: String, default: '' },
  confirmText: { type: String, default: '确定' },
  cancelText: { type: String, default: '取消' },
  /** danger：确认删除等破坏性操作（红色）；primary：普通确认（蓝色） */
  tone: { type: String, default: 'danger' },
  icon: { type: String, default: 'warning' }
})

const emit = defineEmits(['confirm', 'cancel', 'closed'])

const visible = ref(true)
let action = 'cancel'

function handleConfirm() {
  action = 'confirm'
  visible.value = false
}

function handleCancel() {
  action = 'cancel'
  visible.value = false
}

function onClosed() {
  emit(action === 'confirm' ? 'confirm' : 'cancel')
  emit('closed')
}
</script>

<template>
  <IosModal
    v-model="visible"
    :title="title"
    :width="420"
    :close-on-click-modal="true"
    :close-on-press-escape="true"
    @closed="onClosed"
  >
    <div class="ios-confirm-body">
      <span class="ios-confirm-icon" :class="[`is-${tone}`, `is-icon-${icon}`]">
        <el-icon :size="22">
          <WarningFilled v-if="icon === 'warning'" />
          <InfoFilled v-else />
        </el-icon>
      </span>
      <p class="ios-confirm-message">{{ message }}</p>
    </div>
    <template #footer>
      <div class="ios-modal-actions ios-confirm-actions">
        <el-button @click="handleCancel">{{ cancelText }}</el-button>
        <el-button :type="tone === 'danger' ? 'danger' : 'primary'" @click="handleConfirm">
          {{ confirmText }}
        </el-button>
      </div>
    </template>
  </IosModal>
</template>

<style scoped>
.ios-confirm-body {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 13px;
  padding: 6px 6px 8px;
  text-align: center;
}

.ios-confirm-icon {
  display: grid;
  place-items: center;
  width: 52px;
  height: 52px;
  border-radius: 50%;
}

.ios-confirm-icon.is-danger {
  color: var(--ios-red);
  background: rgba(255, 59, 48, 0.12);
  box-shadow: inset 0 0 0 1px rgba(255, 59, 48, 0.12);
}

.ios-confirm-icon.is-primary {
  color: var(--ios-blue);
  background: rgba(0, 122, 255, 0.11);
  box-shadow: inset 0 0 0 1px rgba(0, 122, 255, 0.1);
}

.ios-confirm-icon.is-icon-warning.is-primary {
  color: var(--ios-orange);
  background: rgba(255, 149, 0, 0.12);
  box-shadow: inset 0 0 0 1px rgba(255, 149, 0, 0.14);
}

.ios-confirm-message {
  margin: 0;
  max-width: 330px;
  font-size: 14px;
  line-height: 1.65;
  color: var(--c-text-2);
  overflow-wrap: anywhere;
}

.ios-confirm-actions {
  justify-content: center;
  gap: 10px;
}

.ios-confirm-actions :deep(.el-button) {
  flex: 1;
  min-width: 0;
  height: 44px;
  padding: 0 16px;
}

.ios-confirm-actions :deep(.el-button--danger) {
  min-width: 0;
}
</style>
