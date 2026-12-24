<script setup>
import { Refresh } from '@element-plus/icons-vue'

defineProps({
  title: { type: String, default: '数据加载失败' },
  description: { type: String, default: '请确认后端服务已启动后重试' }
})

defineEmits(['retry'])
</script>

<template>
  <div class="error-state">
    <div class="error-icon">
      <el-icon :size="26"><WarningFilled /></el-icon>
    </div>
    <h3>{{ title }}</h3>
    <p>{{ description }}</p>
    <el-button class="retry-btn" type="primary" round :icon="Refresh" @click="$emit('retry')">重新加载</el-button>
  </div>
</template>

<style scoped>
.error-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 44px 20px;
  text-align: center;
}

.error-icon {
  display: grid;
  place-items: center;
  width: 62px;
  height: 62px;
  margin-bottom: 15px;
  border-radius: 20px;
  color: var(--ios-orange);
  background: linear-gradient(160deg, rgba(255, 149, 0, 0.2), rgba(255, 149, 0, 0.08));
  border: 1px solid rgba(255, 255, 255, 0.7);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.8);
}

.error-state h3 {
  font-size: 15.5px;
  font-weight: 700;
  color: var(--c-ink);
}

.error-state p {
  max-width: 380px;
  margin-top: 6px;
  font-size: 13px;
  line-height: 1.6;
  color: var(--c-text-2);
}

.retry-btn {
  margin-top: 18px;
  height: 40px;
  padding: 0 20px;
}
</style>
